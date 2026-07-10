import type { JobId, PlanId, RunId } from "@forge/contracts";
import { describe, expect, it } from "vitest";
import {
  type OrchestrationEffects,
  type OrchestrationPersistence,
  type PersistedOrchestrationRun,
  RunCoordinator,
  type RunDispatch,
  type RunTransitionRecord,
} from "./coordinator.js";

const runId = "00000000-0000-4000-8000-000000000001" as RunId;
const planId = "00000000-0000-4000-8000-000000000002" as PlanId;

const initialRun = (): PersistedOrchestrationRun => ({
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
  updatedAt: "2026-01-01T00:00:00.000Z",
});

class MemoryPersistence implements OrchestrationPersistence {
  readonly transitions: RunTransitionRecord[] = [];
  run = initialRun();

  async loadRun(id: RunId) {
    return id === this.run.id ? structuredClone(this.run) : null;
  }

  async listNonTerminalRuns() {
    return [structuredClone(this.run)];
  }

  async commitRun(
    run: PersistedOrchestrationRun,
    expectedRevision: number,
    transition?: RunTransitionRecord,
  ) {
    if (this.run.revision !== expectedRevision) return null;
    this.run = structuredClone(run);
    if (transition) this.transitions.push(transition);
    return structuredClone(this.run);
  }
}

class MemoryEffects implements OrchestrationEffects {
  readonly dispatched: RunDispatch[] = [];
  readonly cancelled: RunDispatch[] = [];
  status:
    | "pending"
    | "running"
    | "succeeded"
    | "failed"
    | "cancelled"
    | "lost" = "running";
  dispatchError: Error | null = null;

  async dispatch(job: RunDispatch) {
    if (this.dispatchError) throw this.dispatchError;
    this.dispatched.push(job);
  }

  async cancel(job: RunDispatch) {
    this.cancelled.push(job);
  }

  async inspect() {
    return this.status;
  }
}

const setup = (maxAttempts = 3) => {
  const persistence = new MemoryPersistence();
  const effects = new MemoryEffects();
  let now = new Date("2026-01-01T00:00:00.000Z");
  let sequence = 10;
  const coordinator = new RunCoordinator(
    persistence,
    effects,
    { maxAttempts, initialDelayMs: 100, maxDelayMs: 1000, multiplier: 2 },
    {
      now: () => now,
      createId: () =>
        `00000000-0000-4000-8000-${String(sequence++).padStart(12, "0")}`,
    },
  );
  return {
    coordinator,
    effects,
    persistence,
    setNow(value: string) {
      now = new Date(value);
    },
  };
};

describe("RunCoordinator", () => {
  it("persists state before dispatch and advances successful jobs", async () => {
    const { coordinator, effects, persistence } = setup();
    const dispatched = await coordinator.dispatch(runId, {
      state: "preparing",
      nextState: "planning",
      payload: { issue: "FORGE-1" },
    });
    expect(dispatched.state).toBe("preparing");
    expect(effects.dispatched).toHaveLength(1);
    expect(persistence.transitions[0]).toMatchObject({
      from: "queued",
      to: "preparing",
    });
    const completed = await coordinator.completeJob(
      runId,
      dispatched.dispatch?.jobId as JobId,
      "succeeded",
    );
    expect(completed.state).toBe("planning");
    expect(completed.dispatch).toBeNull();
  });

  it("backs off failed jobs and resumes them during reconciliation", async () => {
    const { coordinator, effects, persistence, setNow } = setup();
    const dispatched = await coordinator.dispatch(runId, {
      state: "preparing",
      nextState: "planning",
      payload: {},
    });
    const waiting = await coordinator.completeJob(
      runId,
      dispatched.dispatch?.jobId as JobId,
      "failed",
      "runner crashed",
    );
    expect(waiting).toMatchObject({
      state: "retry_wait",
      attempt: 1,
      retryFromState: "preparing",
      retryAt: "2026-01-01T00:00:00.100Z",
    });
    setNow("2026-01-01T00:00:00.100Z");
    const [retried] = await coordinator.reconcile();
    expect(retried).toMatchObject({
      state: "preparing",
      attempt: 2,
      retryAt: null,
    });
    expect(effects.dispatched).toHaveLength(2);
    expect(persistence.run.dispatch?.jobId).not.toBe(
      dispatched.dispatch?.jobId,
    );
  });

  it("fails permanently after the configured number of attempts", async () => {
    const { coordinator } = setup(1);
    const dispatched = await coordinator.dispatch(runId, {
      state: "preparing",
      nextState: "planning",
      payload: {},
    });
    const failed = await coordinator.completeJob(
      runId,
      dispatched.dispatch?.jobId as JobId,
      "lost",
    );
    expect(failed).toMatchObject({ state: "failed", failureCode: "JOB_LOST" });
  });

  it("coordinates input waits and plan decisions through legal transitions", async () => {
    const { coordinator } = setup();
    await coordinator.transition(runId, "preparing");
    await coordinator.transition(runId, "planning");
    await coordinator.waitForInput(runId, "Choose a stack");
    expect((await coordinator.resumeAfterInput(runId, "planning")).state).toBe(
      "planning",
    );
    expect((await coordinator.waitForPlanApproval(runId, planId)).state).toBe(
      "awaiting_plan_approval",
    );
    expect((await coordinator.decidePlan(runId, planId, "approve")).state).toBe(
      "executing",
    );
  });

  it("persists stopping, cancels active work, and finishes stopped", async () => {
    const { coordinator, effects, persistence } = setup();
    await coordinator.dispatch(runId, {
      state: "preparing",
      nextState: "planning",
      payload: {},
    });
    const stopped = await coordinator.stop(runId);
    expect(stopped.state).toBe("stopped");
    expect(effects.cancelled).toHaveLength(1);
    expect(persistence.transitions.slice(-2)).toEqual([
      expect.objectContaining({ from: "preparing", to: "stopping" }),
      expect.objectContaining({ from: "stopping", to: "stopped" }),
    ]);
  });

  it("reconciles persisted jobs without blindly duplicating active work", async () => {
    const { coordinator, effects, persistence } = setup();
    const dispatched = await coordinator.dispatch(runId, {
      state: "preparing",
      nextState: "planning",
      payload: {},
    });
    effects.status = "succeeded";
    const restarted = new RunCoordinator(persistence, effects, {
      maxAttempts: 3,
      initialDelayMs: 100,
      maxDelayMs: 1000,
      multiplier: 2,
    });
    const recovered = (await restarted.reconcile())[0];
    if (!recovered) throw new Error("Expected a recovered run");
    expect(recovered.state).toBe("planning");
    expect(recovered.dispatch).toBeNull();
    expect(effects.dispatched).toHaveLength(1);
    expect(dispatched.state).toBe("preparing");
  });
});
