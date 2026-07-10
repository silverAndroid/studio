import { randomUUID } from "node:crypto";
import {
  assertRunTransition,
  isTerminalRunState,
  type JobId,
  type PlanId,
  type RunId,
  type RunState,
} from "@forge/contracts";

export type DispatchableRunState = Extract<
  RunState,
  "preparing" | "brainstorming" | "planning" | "executing" | "verifying"
>;

export interface RunDispatch {
  jobId: JobId;
  runId: RunId;
  state: DispatchableRunState;
  nextState: RunState;
  requiredCapabilities: string[];
  payload: unknown;
}

export interface PersistedOrchestrationRun {
  id: RunId;
  state: RunState;
  attempt: number;
  revision: number;
  retryAt: string | null;
  retryFromState: DispatchableRunState | null;
  waitReason: string | null;
  planId: PlanId | null;
  dispatch: RunDispatch | null;
  failureCode: string | null;
  updatedAt: string;
}

export interface RunTransitionRecord {
  from: RunState;
  to: RunState;
  reason?: string;
}

export interface OrchestrationPersistence {
  loadRun(runId: RunId): Promise<PersistedOrchestrationRun | null>;
  listNonTerminalRuns(): Promise<PersistedOrchestrationRun[]>;
  commitRun(
    run: PersistedOrchestrationRun,
    expectedRevision: number,
    transition?: RunTransitionRecord,
  ): Promise<PersistedOrchestrationRun | null>;
}

export type DispatchedJobStatus =
  | "pending"
  | "running"
  | "succeeded"
  | "failed"
  | "cancelled"
  | "lost";

export interface OrchestrationEffects {
  dispatch(job: RunDispatch): Promise<void>;
  cancel(job: RunDispatch, reason: string): Promise<void>;
  inspect(job: RunDispatch): Promise<DispatchedJobStatus>;
}

export interface RetryPolicy {
  maxAttempts: number;
  initialDelayMs: number;
  maxDelayMs: number;
  multiplier: number;
}

export interface DispatchRequest {
  state: DispatchableRunState;
  nextState: RunState;
  requiredCapabilities?: string[];
  payload: unknown;
}

export type PlanDecision = "approve" | "reject" | "revise" | "cancel";

export class RunNotFoundError extends Error {
  constructor(runId: RunId) {
    super(`Run ${runId} was not found`);
  }
}

const activeStates = new Set<RunState>([
  "preparing",
  "brainstorming",
  "planning",
  "executing",
  "verifying",
]);

export class RunCoordinator {
  private readonly queues = new Map<string, Promise<unknown>>();
  private readonly now: () => Date;
  private readonly createId: () => string;

  constructor(
    private readonly persistence: OrchestrationPersistence,
    private readonly effects: OrchestrationEffects,
    private readonly retries: RetryPolicy,
    options: { now?: () => Date; createId?: () => string } = {},
  ) {
    if (!Number.isInteger(retries.maxAttempts) || retries.maxAttempts < 1)
      throw new Error("maxAttempts must be a positive integer");
    if (
      retries.initialDelayMs < 0 ||
      retries.maxDelayMs < retries.initialDelayMs ||
      retries.multiplier < 1
    )
      throw new Error("Invalid retry policy");
    this.now = options.now ?? (() => new Date());
    this.createId = options.createId ?? randomUUID;
  }

  dispatch(
    runId: RunId,
    request: DispatchRequest,
  ): Promise<PersistedOrchestrationRun> {
    return this.serial(runId, async () => {
      let run = await this.required(runId);
      if (run.state !== request.state) {
        run = await this.move(run, request.state, "Dispatched");
      }
      if (!activeStates.has(run.state))
        throw new Error(`Cannot dispatch a job while run is ${run.state}`);
      const dispatch: RunDispatch = {
        jobId: this.createId() as JobId,
        runId,
        state: request.state,
        nextState: request.nextState,
        requiredCapabilities: [...(request.requiredCapabilities ?? [])],
        payload: request.payload,
      };
      run = await this.save({ ...run, dispatch });
      try {
        await this.effects.dispatch(dispatch);
        return run;
      } catch (cause) {
        return this.scheduleRetry(
          run,
          this.errorMessage(cause),
          "DISPATCH_FAILED",
        );
      }
    });
  }

  transition(
    runId: RunId,
    to: RunState,
    reason?: string,
  ): Promise<PersistedOrchestrationRun> {
    return this.serial(runId, async () =>
      this.move(await this.required(runId), to, reason),
    );
  }

  completeJob(
    runId: RunId,
    jobId: JobId,
    status: Extract<
      DispatchedJobStatus,
      "succeeded" | "failed" | "cancelled" | "lost"
    >,
    reason?: string,
  ): Promise<PersistedOrchestrationRun> {
    return this.serial(runId, async () => {
      const run = await this.required(runId);
      if (!run.dispatch || run.dispatch.jobId !== jobId) return run;
      if (run.state === "stopping")
        return this.finishStop(run, reason ?? status);
      if (status === "succeeded") {
        const next = run.dispatch.nextState;
        return this.move(
          { ...run, dispatch: null },
          next,
          reason ?? "Job succeeded",
        );
      }
      return this.scheduleRetry(
        run,
        reason ?? `Job ${status}`,
        `JOB_${status.toUpperCase()}`,
      );
    });
  }

  waitForInput(
    runId: RunId,
    reason: string,
  ): Promise<PersistedOrchestrationRun> {
    return this.serial(runId, async () => {
      const run = await this.required(runId);
      return this.move(
        { ...run, dispatch: null, waitReason: reason },
        "awaiting_input",
        reason,
      );
    });
  }

  resumeAfterInput(
    runId: RunId,
    to: Extract<RunState, "brainstorming" | "planning" | "executing">,
  ): Promise<PersistedOrchestrationRun> {
    return this.serial(runId, async () => {
      const run = await this.required(runId);
      if (run.state !== "awaiting_input")
        throw new Error(`Run ${runId} is not awaiting input`);
      return this.move({ ...run, waitReason: null }, to, "Input received");
    });
  }

  waitForPlanApproval(
    runId: RunId,
    planId: PlanId,
  ): Promise<PersistedOrchestrationRun> {
    return this.serial(runId, async () => {
      const run = await this.required(runId);
      return this.move(
        { ...run, dispatch: null, planId, waitReason: "plan_approval" },
        "awaiting_plan_approval",
        "Plan awaiting approval",
      );
    });
  }

  decidePlan(
    runId: RunId,
    planId: PlanId,
    decision: PlanDecision,
  ): Promise<PersistedOrchestrationRun> {
    return this.serial(runId, async () => {
      const run = await this.required(runId);
      if (run.state !== "awaiting_plan_approval" || run.planId !== planId)
        throw new Error(`Plan ${planId} is not awaiting approval`);
      if (decision === "cancel")
        return this.stopInternal(run, "Plan cancelled");
      const target = decision === "approve" ? "executing" : "planning";
      return this.move(
        { ...run, planId: null, waitReason: null },
        target,
        `Plan ${decision}`,
      );
    });
  }

  stop(
    runId: RunId,
    reason = "Stop requested",
  ): Promise<PersistedOrchestrationRun> {
    return this.serial(runId, async () =>
      this.stopInternal(await this.required(runId), reason),
    );
  }

  async reconcile(): Promise<PersistedOrchestrationRun[]> {
    const runs = await this.persistence.listNonTerminalRuns();
    return Promise.all(
      runs.map((run) => this.serial(run.id, () => this.reconcileRun(run.id))),
    );
  }

  private async reconcileRun(runId: RunId): Promise<PersistedOrchestrationRun> {
    let run = await this.required(runId);
    if (run.state === "retry_wait") {
      if (
        run.retryAt &&
        new Date(run.retryAt).getTime() <= this.now().getTime()
      )
        return this.restartRetry(run);
      return run;
    }
    if (run.state === "stopping")
      return this.stopInternal(run, "Recovered stop");
    if (!run.dispatch) return run;
    const status = await this.effects.inspect(run.dispatch);
    if (status === "pending") {
      try {
        await this.effects.dispatch(run.dispatch);
      } catch (cause) {
        run = await this.scheduleRetry(
          run,
          this.errorMessage(cause),
          "DISPATCH_FAILED",
        );
      }
      return run;
    }
    if (status === "running") return run;
    return this.completeJobInternal(run, status);
  }

  private async completeJobInternal(
    run: PersistedOrchestrationRun,
    status: Exclude<DispatchedJobStatus, "pending" | "running">,
  ): Promise<PersistedOrchestrationRun> {
    if (!run.dispatch) return run;
    if (status === "succeeded")
      return this.move(
        { ...run, dispatch: null },
        run.dispatch.nextState,
        "Recovered completed job",
      );
    return this.scheduleRetry(
      run,
      `Recovered ${status} job`,
      `JOB_${status.toUpperCase()}`,
    );
  }

  private async stopInternal(
    run: PersistedOrchestrationRun,
    reason: string,
  ): Promise<PersistedOrchestrationRun> {
    if (
      run.state === "stopped" ||
      run.state === "succeeded" ||
      run.state === "failed"
    )
      return run;
    if (run.state !== "stopping")
      run = await this.move(run, "stopping", reason);
    if (run.dispatch) {
      try {
        await this.effects.cancel(run.dispatch, reason);
      } catch {
        return run;
      }
    }
    return this.finishStop(run, reason);
  }

  private finishStop(
    run: PersistedOrchestrationRun,
    reason: string,
  ): Promise<PersistedOrchestrationRun> {
    return this.move(
      {
        ...run,
        dispatch: null,
        retryAt: null,
        retryFromState: null,
        waitReason: null,
      },
      "stopped",
      reason,
    );
  }

  private async scheduleRetry(
    run: PersistedOrchestrationRun,
    reason: string,
    failureCode: string,
  ): Promise<PersistedOrchestrationRun> {
    if (run.attempt >= this.retries.maxAttempts) {
      return this.move(
        { ...run, dispatch: null, failureCode },
        "failed",
        reason,
      );
    }
    if (!activeStates.has(run.state))
      throw new Error(`Cannot retry a run while it is ${run.state}`);
    const exponent = Math.max(0, run.attempt - 1);
    const delay = Math.min(
      this.retries.maxDelayMs,
      this.retries.initialDelayMs * this.retries.multiplier ** exponent,
    );
    return this.move(
      {
        ...run,
        retryAt: new Date(this.now().getTime() + delay).toISOString(),
        retryFromState: run.state as DispatchableRunState,
        waitReason: reason,
        failureCode,
      },
      "retry_wait",
      reason,
    );
  }

  private async restartRetry(
    run: PersistedOrchestrationRun,
  ): Promise<PersistedOrchestrationRun> {
    if (run.state !== "retry_wait" || !run.retryFromState || !run.dispatch)
      return this.move(
        { ...run, failureCode: "INVALID_RECOVERY_STATE" },
        "failed",
        "Retry state is incomplete",
      );
    const target = run.retryFromState;
    const dispatch = {
      ...run.dispatch,
      jobId: this.createId() as JobId,
      state: target,
    };
    run = await this.move(
      {
        ...run,
        attempt: run.attempt + 1,
        retryAt: null,
        retryFromState: null,
        waitReason: null,
        dispatch,
      },
      target,
      "Retry started",
    );
    try {
      await this.effects.dispatch(dispatch);
      return run;
    } catch (cause) {
      return this.scheduleRetry(
        run,
        this.errorMessage(cause),
        "DISPATCH_FAILED",
      );
    }
  }

  private async move(
    run: PersistedOrchestrationRun,
    to: RunState,
    reason?: string,
  ): Promise<PersistedOrchestrationRun> {
    if (run.state === to) return run;
    assertRunTransition(run.state, to);
    const from = run.state;
    return this.save(
      {
        ...run,
        state: to,
        ...(isTerminalRunState(to)
          ? { retryAt: null, retryFromState: null }
          : {}),
      },
      { from, to, ...(reason ? { reason } : {}) },
    );
  }

  private async save(
    run: PersistedOrchestrationRun,
    transition?: RunTransitionRecord,
  ): Promise<PersistedOrchestrationRun> {
    const next = {
      ...run,
      revision: run.revision + 1,
      updatedAt: this.now().toISOString(),
    };
    const committed = await this.persistence.commitRun(
      next,
      run.revision,
      transition,
    );
    if (!committed) throw new Error(`Concurrent update for run ${run.id}`);
    return committed;
  }

  private async required(runId: RunId): Promise<PersistedOrchestrationRun> {
    const run = await this.persistence.loadRun(runId);
    if (!run) throw new RunNotFoundError(runId);
    return run;
  }

  private serial<T>(runId: RunId, work: () => Promise<T>): Promise<T> {
    const previous = this.queues.get(runId) ?? Promise.resolve();
    const result = previous.then(work, work);
    this.queues.set(
      runId,
      result.then(
        () => undefined,
        () => undefined,
      ),
    );
    return result;
  }

  private errorMessage(cause: unknown): string {
    return cause instanceof Error ? cause.message : String(cause);
  }
}
