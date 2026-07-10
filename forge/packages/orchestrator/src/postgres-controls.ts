import {
  ApprovalIdSchema,
  canTransitionRun,
  type EventEnvelope,
  PlanIdSchema,
  PromptIdSchema,
  RunControlRequestSchema,
  RunIdSchema,
} from "@forge/contracts";
import {
  type ForgeTransaction,
  type PostgresDecisionRepository,
  type PostgresForgeRepository,
  redactedJson,
  type StoredRun,
} from "@forge/db";
import type { OrchestratorApiControls } from "./app.js";
import { runResponse } from "./postgres-api.js";

type RunControlRequest = ReturnType<typeof RunControlRequestSchema.parse>;

type ControlResult = {
  run: ReturnType<typeof runResponse>;
  accepted: boolean;
};

const changedEvent = (
  run: StoredRun,
  from: StoredRun["state"],
): Omit<EventEnvelope, "id" | "sequence" | "occurredAt"> => ({
  runId: run.id,
  type: "run.state_changed",
  producer: "orchestrator.controls",
  schemaVersion: 1,
  payload: { from, to: run.state },
});

export class PostgresApiControls implements OrchestratorApiControls {
  constructor(
    private readonly repository: PostgresForgeRepository,
    private readonly decisions: PostgresDecisionRepository,
    private readonly actor = "forge-user",
  ) {}

  async controlRun(
    runIdValue: string,
    requestValue: unknown,
  ): Promise<ControlResult> {
    const runId = RunIdSchema.parse(runIdValue);
    const request = RunControlRequestSchema.parse(requestValue);
    return this.repository.transaction(async (transaction) => {
      const operation = await transaction.beginProviderOperation({
        runId,
        provider: "forge",
        operation: "run_control",
        idempotencyKey: request.idempotencyKey,
        request: redactedJson(request),
      });
      if (!operation.created) {
        const response = operation.operation.response;
        const responseRunId =
          response !== null &&
          typeof response === "object" &&
          "runId" in response &&
          typeof response.runId === "string"
            ? RunIdSchema.parse(response.runId)
            : runId;
        const existing = await transaction.getRun(responseRunId);
        if (!existing) throw new Error(`Run ${responseRunId} does not exist`);
        return { run: runResponse(existing), accepted: false };
      }
      const current = await transaction.getRun(runId);
      if (!current) throw new Error(`Run ${runId} does not exist`);
      if (request.expectedState && request.expectedState !== current.state)
        throw new Error(`Run state changed from ${request.expectedState}`);
      const result = await this.applyControl(transaction, current, request);
      await transaction.completeProviderOperation(
        operation.operation.id,
        `run-control:${request.idempotencyKey}`,
        redactedJson({ runId: result.run.id, accepted: result.accepted }),
      );
      return result;
    });
  }

  async answerPrompt(promptIdValue: string, requestValue: unknown) {
    const promptId = PromptIdSchema.parse(promptIdValue);
    const request = requestValue as {
      optionIds: string[];
      text?: string;
      idempotencyKey: string;
    };
    return this.repository.answerPrompt({
      promptId,
      idempotencyKey: request.idempotencyKey,
      actor: this.actor,
      source: "forge",
      optionIds: request.optionIds,
      ...(request.text === undefined ? {} : { text: request.text }),
    });
  }

  decidePlan(planIdValue: string, requestValue: unknown) {
    const planId = PlanIdSchema.parse(planIdValue);
    const request = requestValue as {
      decision: "approve" | "reject" | "revise" | "cancel";
      reason?: string;
      expectedVersion: number;
      idempotencyKey: string;
    };
    return this.decisions.decidePlan({
      planId,
      decision: request.decision,
      actor: this.actor,
      expectedVersion: request.expectedVersion,
      idempotencyKey: request.idempotencyKey,
      ...(request.reason === undefined ? {} : { reason: request.reason }),
    });
  }

  decideCommandApproval(approvalIdValue: string, requestValue: unknown) {
    const approvalId = ApprovalIdSchema.parse(approvalIdValue);
    const request = requestValue as {
      decision: "approve" | "reject";
      reason?: string;
      idempotencyKey: string;
    };
    return this.decisions.decideCommandApproval({
      approvalId,
      decision: request.decision,
      actor: this.actor,
      idempotencyKey: request.idempotencyKey,
      ...(request.reason === undefined ? {} : { reason: request.reason }),
    });
  }

  private async applyControl(
    transaction: ForgeTransaction,
    current: StoredRun,
    request: RunControlRequest,
  ): Promise<ControlResult> {
    if (request.action === "delete_workspace")
      throw new Error("Workspace deletion is not implemented");
    if (request.action === "retry") {
      if (!(["failed", "stopped"] as const).includes(current.state as never))
        throw new Error(`Run ${current.id} cannot retry from ${current.state}`);
      const retried = await transaction.createRun({
        issueId: current.issueId,
        workspaceId: current.workspaceId,
        selectedStack: current.selectedStack,
        recoveryState: current.recoveryState,
      });
      return { run: runResponse(retried), accepted: true };
    }
    const target = request.action === "start" ? "preparing" : "stopping";
    if (request.action === "start" && current.state !== "queued")
      return { run: runResponse(current), accepted: false };
    if (
      request.action === "stop" &&
      ["succeeded", "failed", "stopped"].includes(current.state)
    )
      return { run: runResponse(current), accepted: false };
    if (!canTransitionRun(current.state, target))
      throw new Error(`Cannot transition ${current.state} to ${target}`);
    const updated = await transaction.updateRunState({
      id: current.id,
      expectedState: current.state,
      state: target,
    });
    if (!updated) throw new Error(`Concurrent update for run ${current.id}`);
    const event = changedEvent(updated, current.state);
    await transaction.appendEvent({
      runId: event.runId,
      type: event.type,
      producer: event.producer,
      schemaVersion: event.schemaVersion,
      payload: event.payload,
    });
    return { run: runResponse(updated), accepted: true };
  }
}
