import {
  CommandApprovalDecisionSchema,
  type EventEnvelope,
  EventEnvelopeSchema,
  PlanDecisionRequestSchema,
  PromptAnswerSchema,
  RunControlRequestSchema,
  RunControlResponseSchema,
  WorkflowDocumentSchema,
} from "@forge/contracts";
import { type Context, Hono } from "hono";
import { streamSSE } from "hono/streaming";
import type { LoadedWorkflow, WorkflowManager } from "./workflow.js";

export type ApiEvent = EventEnvelope;

export interface OrchestratorApiRepository {
  listIssues(
    cursor?: string,
  ): Promise<{ items: unknown[]; nextCursor: string | null }>;
  listRuns(
    cursor?: string,
  ): Promise<{ items: unknown[]; nextCursor: string | null }>;
  getRun(id: string): Promise<unknown | null>;
  replayEvents(runId: string, afterSequence: number): Promise<ApiEvent[]>;
}

export interface OrchestratorApiControls {
  controlRun(runId: string, request: unknown): Promise<unknown>;
  answerPrompt(promptId: string, request: unknown): Promise<unknown>;
  decidePlan(planId: string, request: unknown): Promise<unknown>;
  decideCommandApproval(approvalId: string, request: unknown): Promise<unknown>;
}

export interface RunnerSocket {
  readonly id: string;
  send(message: string | Uint8Array): void;
  close(code: number, reason: string): void;
}

export class RunnerSocketHub {
  private readonly sockets = new Map<string, RunnerSocket>();

  connect(socket: RunnerSocket): void {
    const previous = this.sockets.get(socket.id);
    previous?.close(4001, "Replaced by newer connection");
    this.sockets.set(socket.id, socket);
  }

  disconnect(socket: RunnerSocket): void {
    if (this.sockets.get(socket.id) === socket) this.sockets.delete(socket.id);
  }

  send(id: string, message: string | Uint8Array): boolean {
    const socket = this.sockets.get(id);
    if (!socket) return false;
    socket.send(message);
    return true;
  }
}

const emptyRepository: OrchestratorApiRepository = {
  async listIssues() {
    return { items: [], nextCursor: null };
  },
  async listRuns() {
    return { items: [], nextCursor: null };
  },
  async getRun() {
    return null;
  },
  async replayEvents() {
    return [];
  },
};

const cursor = (value: string | undefined): string | undefined => {
  if (value === undefined) return undefined;
  if (!/^[A-Za-z0-9_-]{1,512}$/.test(value)) throw new Error("Invalid cursor");
  return value;
};

const eventSequence = (value: string | undefined): number => {
  if (value === undefined || value === "") return 0;
  if (!/^\d+$/.test(value)) throw new Error("Invalid Last-Event-ID");
  const result = Number(value);
  if (!Number.isSafeInteger(result)) throw new Error("Invalid Last-Event-ID");
  return result;
};

const controlsNotConfigured = (context: Context) =>
  context.json(
    {
      error: {
        code: "NOT_CONFIGURED",
        message: "Run controls are not configured",
      },
    },
    503,
  );

export const createApp = (
  dependencies: {
    repository?: OrchestratorApiRepository;
    controls?: OrchestratorApiControls;
    workflow?: WorkflowManager;
  } = {},
): Hono => {
  const repository = dependencies.repository ?? emptyRepository;
  const app = new Hono();

  app.onError((error, context) =>
    context.json(
      { error: { code: "BAD_REQUEST", message: error.message } },
      400,
    ),
  );
  app.get("/health", (context) =>
    context.json({ status: "healthy", service: "orchestrator" }),
  );
  app.get("/api/issues", async (context) =>
    context.json(
      await repository.listIssues(cursor(context.req.query("cursor"))),
    ),
  );
  app.get("/api/runs", async (context) =>
    context.json(
      await repository.listRuns(cursor(context.req.query("cursor"))),
    ),
  );
  app.get("/api/runs/:runId", async (context) => {
    const run = await repository.getRun(context.req.param("runId"));
    return run === null
      ? context.json(
          { error: { code: "NOT_FOUND", message: "Run not found" } },
          404,
        )
      : context.json(run);
  });
  app.post("/api/runs/:runId/control", async (context) => {
    if (!dependencies.controls) return controlsNotConfigured(context);
    const request = RunControlRequestSchema.parse(await context.req.json());
    const response = await dependencies.controls.controlRun(
      context.req.param("runId"),
      request,
    );
    return context.json(RunControlResponseSchema.parse(response));
  });
  app.post("/api/prompts/:promptId/answer", async (context) => {
    if (!dependencies.controls) return controlsNotConfigured(context);
    const request = PromptAnswerSchema.parse(await context.req.json());
    return context.json(
      await dependencies.controls.answerPrompt(
        context.req.param("promptId"),
        request,
      ),
    );
  });
  app.post("/api/plans/:planId/decision", async (context) => {
    if (!dependencies.controls) return controlsNotConfigured(context);
    const request = PlanDecisionRequestSchema.parse(await context.req.json());
    return context.json(
      await dependencies.controls.decidePlan(
        context.req.param("planId"),
        request,
      ),
    );
  });
  app.post("/api/approvals/:approvalId/decision", async (context) => {
    if (!dependencies.controls) return controlsNotConfigured(context);
    const request = CommandApprovalDecisionSchema.parse(
      await context.req.json(),
    );
    return context.json(
      await dependencies.controls.decideCommandApproval(
        context.req.param("approvalId"),
        request,
      ),
    );
  });
  app.get("/api/runs/:runId/events", async (context) => {
    const after = eventSequence(
      context.req.header("last-event-id") ?? context.req.query("after"),
    );
    const events = (
      await repository.replayEvents(context.req.param("runId"), after)
    ).map((event) => EventEnvelopeSchema.parse(event));
    return streamSSE(context, async (stream) => {
      for (const event of events.sort(
        (left, right) => left.sequence - right.sequence,
      )) {
        await stream.writeSSE({
          id: String(event.sequence),
          event: event.type,
          data: JSON.stringify(event),
        });
      }
    });
  });
  app.get("/api/workflow", (context) => {
    const current = dependencies.workflow?.current;
    if (!current)
      return context.json(
        { error: { code: "NOT_READY", message: "Workflow is not loaded" } },
        503,
      );
    return context.json(workflowResponse(current));
  });
  app.put("/api/workflow", async (context) => {
    if (!dependencies.workflow)
      return context.json(
        {
          error: {
            code: "NOT_CONFIGURED",
            message: "Workflow manager is not configured",
          },
        },
        503,
      );
    const body = await context.req.json<{
      source?: unknown;
      expectedHash?: unknown;
    }>();
    if (
      typeof body.source !== "string" ||
      body.source.length === 0 ||
      typeof body.expectedHash !== "string" ||
      !/^[a-f0-9]{64}$/.test(body.expectedHash)
    )
      throw new Error("Invalid workflow update");
    return context.json(
      workflowResponse(
        await dependencies.workflow.update(body.source, body.expectedHash),
      ),
    );
  });
  app.get("/api/runner/ws", (context) => {
    if (context.req.header("upgrade")?.toLowerCase() !== "websocket")
      return context.json(
        {
          error: {
            code: "UPGRADE_REQUIRED",
            message: "WebSocket upgrade required",
          },
        },
        426,
        { Upgrade: "websocket" },
      );
    return context.json(
      {
        error: {
          code: "WEBSOCKET_ADAPTER_REQUIRED",
          message: "Attach the Node WebSocket adapter at server startup",
        },
      },
      501,
    );
  });
  return app;
};

const workflowResponse = (workflow: LoadedWorkflow) =>
  WorkflowDocumentSchema.parse({
    id: workflow.id,
    version: workflow.version,
    source: workflow.source,
    hash: workflow.hash,
    valid: workflow.diagnostics.every(({ severity }) => severity !== "error"),
    createdAt: workflow.createdAt,
  });

export const app = createApp();
