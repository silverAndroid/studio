import { mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import type { JobId, PlanId, RunId } from "@forge/contracts";
import {
  type DispatchedJobStatus,
  type OrchestrationEffects,
  type OrchestrationPersistence,
  type PersistedOrchestrationRun,
  RunCoordinator,
  type RunDispatch,
  type RunTransitionRecord,
} from "@forge/orchestrator/coordinator";
import {
  GeneratorRegistry,
  Scaffolder,
  tanstackStartGenerator,
} from "@forge/scaffolder";
import { describe, expect, it } from "vitest";

const runId = "10000000-0000-4000-8000-000000000001" as RunId;
const planId = "20000000-0000-4000-8000-000000000001" as PlanId;

class MemoryPersistence implements OrchestrationPersistence {
  transitions: RunTransitionRecord[] = [];

  constructor(
    public run: PersistedOrchestrationRun = {
      id: runId,
      state: "queued",
      attempt: 1,
      revision: 0,
      retryAt: null,
      retryFromState: null,
      waitReason: null,
      planId: null,
      dispatch: null,
      failureCode: null,
      updatedAt: "2026-07-10T00:00:00.000Z",
    },
  ) {}

  async loadRun(id: RunId): Promise<PersistedOrchestrationRun | null> {
    return id === this.run.id ? structuredClone(this.run) : null;
  }

  async listNonTerminalRuns(): Promise<PersistedOrchestrationRun[]> {
    return [structuredClone(this.run)];
  }

  async commitRun(
    run: PersistedOrchestrationRun,
    expectedRevision: number,
    transition?: RunTransitionRecord,
  ): Promise<PersistedOrchestrationRun | null> {
    if (this.run.revision !== expectedRevision) return null;
    this.run = structuredClone(run);
    if (transition) this.transitions.push(transition);
    return structuredClone(this.run);
  }
}

class FakeEffects implements OrchestrationEffects {
  readonly statuses = new Map<JobId, DispatchedJobStatus>();
  scaffoldManifest: string | null = null;

  constructor(private readonly outputDirectory: string) {}

  async dispatch(job: RunDispatch): Promise<void> {
    this.statuses.set(job.jobId, "running");
    if (job.state !== "preparing") return;
    const registry = new GeneratorRegistry().register(tanstackStartGenerator);
    const result = await new Scaffolder(registry).generate({
      generatorIds: ["tanstack-start"],
      stack: "tanstack_start",
      outputDirectory: this.outputDirectory,
      capabilities: [{ name: "node", version: "24" }],
      generatedAt: "2026-07-10T00:00:00.000Z",
      dryRun: true,
    });
    this.scaffoldManifest = result.manifest.sha256;
  }

  async cancel(job: RunDispatch): Promise<void> {
    this.statuses.set(job.jobId, "cancelled");
  }

  async inspect(job: RunDispatch): Promise<DispatchedJobStatus> {
    return this.statuses.get(job.jobId) ?? "pending";
  }
}

describe("fake-backed Forge vertical slice", () => {
  it("persists decisions and completes deterministic generation", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-e2e-"));
    try {
      const persistence = new MemoryPersistence();
      const effects = new FakeEffects(join(root, "app"));
      let sequence = 1;
      const coordinator = new RunCoordinator(
        persistence,
        effects,
        {
          maxAttempts: 3,
          initialDelayMs: 100,
          maxDelayMs: 1_000,
          multiplier: 2,
        },
        {
          now: () => new Date("2026-07-10T00:00:00.000Z"),
          createId: () =>
            `30000000-0000-4000-8000-${String(sequence++).padStart(12, "0")}`,
        },
      );

      const preparing = await coordinator.dispatch(runId, {
        state: "preparing",
        nextState: "brainstorming",
        requiredCapabilities: ["node"],
        payload: { stack: "tanstack_start" },
      });
      expect(effects.scaffoldManifest).toMatch(/^[a-f0-9]{64}$/);
      await coordinator.completeJob(
        runId,
        preparing.dispatch?.jobId as JobId,
        "succeeded",
      );
      await coordinator.waitForInput(runId, "Confirm product brief");
      await coordinator.resumeAfterInput(runId, "brainstorming");
      await coordinator.transition(runId, "planning");
      await coordinator.waitForPlanApproval(runId, planId);
      expect(
        (await coordinator.decidePlan(runId, planId, "approve")).state,
      ).toBe("executing");

      const executing = await coordinator.dispatch(runId, {
        state: "executing",
        nextState: "verifying",
        payload: { planId },
      });
      await coordinator.completeJob(
        runId,
        executing.dispatch?.jobId as JobId,
        "succeeded",
      );
      const verifying = await coordinator.dispatch(runId, {
        state: "verifying",
        nextState: "succeeded",
        payload: { checks: ["typecheck", "test", "build"] },
      });
      const completed = await coordinator.completeJob(
        runId,
        verifying.dispatch?.jobId as JobId,
        "succeeded",
      );

      expect(completed.state).toBe("succeeded");
      expect(persistence.transitions.map(({ to }) => to)).toEqual([
        "preparing",
        "brainstorming",
        "awaiting_input",
        "brainstorming",
        "planning",
        "awaiting_plan_approval",
        "executing",
        "verifying",
        "succeeded",
      ]);
    } finally {
      await rm(root, { recursive: true, force: true });
    }
  });
});
