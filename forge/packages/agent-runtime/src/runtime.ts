import { type ChildProcess, fork } from "node:child_process";
import { randomUUID } from "node:crypto";
import { EventEmitter } from "node:events";
import { isJsonValue, parseChildIpc, parseParentIpc } from "./ipc.js";
import { BudgetExceededError, BudgetTracker } from "./routing.js";
import type { ChildToParentIpc, JsonValue, RuntimeBudgets } from "./types.js";

export interface ChildHandle {
  connected: boolean;
  killed: boolean;
  send(message: unknown, callback?: (error: Error | null) => void): boolean;
  kill(signal?: NodeJS.Signals | number): boolean;
  once(
    event: "exit",
    listener: (code: number | null, signal: NodeJS.Signals | null) => void,
  ): this;
  on(event: "message", listener: (message: unknown) => void): this;
  on(event: "error", listener: (error: Error) => void): this;
  removeAllListeners(event?: string): this;
}

export type ChildFactory = (
  entrypoint: string,
  options: { env: NodeJS.ProcessEnv },
) => ChildHandle;

export type ToolHandler = (
  input: JsonValue,
  context: { runId: string; requestId: string; signal: AbortSignal },
) => Promise<JsonValue>;

export interface StartSessionOptions {
  runId: string;
  sessionId: string;
  systemPrompt: string;
  input: string;
  resume: boolean;
  budgets: RuntimeBudgets;
  tools?: Readonly<Record<string, ToolHandler>>;
}

export interface AgentRuntimeOptions {
  childEntrypoint: string;
  childFactory?: ChildFactory;
  childEnv?: Readonly<Record<string, string>>;
  inheritedEnvKeys?: readonly string[];
  cancellationGraceMs?: number;
  hardKillAfterMs?: number;
  now?: () => number;
}

export interface SessionCompletion {
  outcome: "completed" | "cancelled" | "failed";
  error?: string;
}

const defaultChildFactory: ChildFactory = (entrypoint, options) =>
  fork(entrypoint, [], {
    env: options.env,
    stdio: ["ignore", "ignore", "ignore", "ipc"],
    serialization: "json",
  }) as ChildProcess as ChildHandle;

export class AgentSession extends EventEmitter {
  readonly completion: Promise<SessionCompletion>;
  private resolveCompletion!: (completion: SessionCompletion) => void;
  private settled = false;
  private cancelling = false;
  private cancellationTimer: NodeJS.Timeout | undefined;
  private hardKillTimer: NodeJS.Timeout | undefined;
  private durationTimer: NodeJS.Timeout | undefined;
  private readonly abortController = new AbortController();

  constructor(
    readonly runId: string,
    readonly sessionId: string,
    private readonly child: ChildHandle,
    private readonly budget: BudgetTracker,
    private readonly tools: Readonly<Record<string, ToolHandler>>,
    private readonly cancellationGraceMs: number,
    private readonly hardKillAfterMs: number,
  ) {
    super();
    this.completion = new Promise((resolve) => {
      this.resolveCompletion = resolve;
    });
    child.on("message", (message) => void this.receive(message));
    child.on("error", (error) => this.fail(error.message));
    child.once("exit", (code, signal) => {
      if (!this.settled)
        this.finish({
          outcome: this.cancelling ? "cancelled" : "failed",
          ...(this.cancelling
            ? {}
            : {
                error: `Agent child exited (${String(code ?? signal ?? "unknown")})`,
              }),
        });
    });
    this.durationTimer = setTimeout(
      () => void this.cancel("Runtime duration budget exceeded"),
      budget.limits.maxDurationMs,
    );
    this.durationTimer.unref();
  }

  start(systemPrompt: string, input: string, resume: boolean): void {
    this.send({
      ...this.base(),
      type: "session.start",
      sessionId: this.sessionId,
      systemPrompt,
      input,
      resume,
    });
  }

  answer(promptId: string, optionIds: string[], text?: string): void {
    this.send({
      ...this.base(),
      type: "session.answer",
      promptId,
      optionIds,
      ...(text === undefined ? {} : { text }),
    });
  }

  async cancel(reason: string): Promise<SessionCompletion> {
    if (this.settled) return this.completion;
    if (!this.cancelling) {
      this.cancelling = true;
      this.abortController.abort(reason);
      if (this.child.connected)
        this.send({ ...this.base(), type: "session.cancel", reason });
      this.cancellationTimer = setTimeout(() => {
        if (!this.settled) this.child.kill("SIGTERM");
      }, this.cancellationGraceMs);
      this.hardKillTimer = setTimeout(() => {
        if (!this.settled) this.child.kill("SIGKILL");
      }, this.cancellationGraceMs + this.hardKillAfterMs);
      this.cancellationTimer.unref();
      this.hardKillTimer.unref();
    }
    return this.completion;
  }

  shutdown(): void {
    if (!this.settled && this.child.connected)
      this.send({ ...this.base(), type: "session.shutdown" });
  }

  private async receive(raw: unknown): Promise<void> {
    if (this.settled) return;
    let message: ChildToParentIpc;
    try {
      message = parseChildIpc(raw);
      if (message.runId !== this.runId)
        throw new Error("Child IPC runId does not match session");
      if (message.type === "usage") {
        this.budget.record(message);
        this.emit("event", message);
        return;
      }
      if (message.type === "tool.request") {
        this.emit("event", message);
        await this.handleTool(message);
        return;
      }
      this.emit("event", message);
      if (message.type === "session.completed")
        this.finish({
          outcome: message.outcome,
          ...(message.error === undefined ? {} : { error: message.error }),
        });
    } catch (error) {
      if (error instanceof BudgetExceededError) {
        this.emit("budgetExceeded", error);
        void this.cancel(error.message);
      } else {
        this.fail(error instanceof Error ? error.message : String(error));
      }
    }
  }

  private async handleTool(
    request: Extract<ChildToParentIpc, { type: "tool.request" }>,
  ): Promise<void> {
    const handler = this.tools[request.name];
    if (!handler) {
      this.send({
        ...this.base(),
        type: "tool.result",
        requestId: request.requestId,
        ok: false,
        error: `Tool is not exposed: ${request.name}`,
      });
      return;
    }
    try {
      this.budget.assertAvailable();
      if (!isJsonValue(request.input))
        throw new Error("Tool request input is not JSON");
      const result = await handler(request.input, {
        runId: this.runId,
        requestId: request.requestId,
        signal: this.abortController.signal,
      });
      this.send({
        ...this.base(),
        type: "tool.result",
        requestId: request.requestId,
        ok: true,
        result,
      });
    } catch (error) {
      this.send({
        ...this.base(),
        type: "tool.result",
        requestId: request.requestId,
        ok: false,
        error: error instanceof Error ? error.message : String(error),
      });
    }
  }

  private base(): {
    protocolVersion: 1;
    messageId: string;
    runId: string;
    sentAt: string;
  } {
    return {
      protocolVersion: 1,
      messageId: randomUUID(),
      runId: this.runId,
      sentAt: new Date().toISOString(),
    };
  }

  private send(message: unknown): void {
    const parsed = parseParentIpc(message);
    if (!this.child.connected) {
      this.fail("Agent child IPC channel is disconnected");
      return;
    }
    this.child.send(parsed, (error) => {
      if (error) this.fail(`Agent child IPC send failed: ${error.message}`);
    });
  }

  private fail(error: string): void {
    if (this.settled) return;
    this.emit("protocolError", new Error(error));
    this.child.kill("SIGKILL");
    this.finish({ outcome: "failed", error });
  }

  private finish(completion: SessionCompletion): void {
    if (this.settled) return;
    this.settled = true;
    clearTimeout(this.durationTimer);
    clearTimeout(this.cancellationTimer);
    clearTimeout(this.hardKillTimer);
    this.abortController.abort(completion.error ?? completion.outcome);
    this.resolveCompletion(completion);
    this.emit("completed", completion);
  }
}

export class ChildProcessAgentRuntime {
  private readonly sessions = new Map<string, AgentSession>();
  private readonly factory: ChildFactory;
  private readonly cancellationGraceMs: number;
  private readonly hardKillAfterMs: number;
  private readonly now: () => number;

  constructor(private readonly options: AgentRuntimeOptions) {
    this.factory = options.childFactory ?? defaultChildFactory;
    this.cancellationGraceMs = options.cancellationGraceMs ?? 5_000;
    this.hardKillAfterMs = options.hardKillAfterMs ?? 2_000;
    this.now = options.now ?? Date.now;
    if (this.cancellationGraceMs < 0 || this.hardKillAfterMs < 0)
      throw new Error("Cancellation timeouts cannot be negative");
  }

  start(options: StartSessionOptions): AgentSession {
    if (this.sessions.has(options.runId))
      throw new Error(`Run already has an agent child: ${options.runId}`);
    const inheritedEnvKeys = this.options.inheritedEnvKeys ?? [
      "HOME",
      "LANG",
      "PATH",
      "TMPDIR",
    ];
    const inheritedEnv = Object.fromEntries(
      inheritedEnvKeys.flatMap((key) => {
        const value = process.env[key];
        return value === undefined ? [] : [[key, value]];
      }),
    );
    const child = this.factory(this.options.childEntrypoint, {
      env: { ...inheritedEnv, ...this.options.childEnv },
    });
    const session = new AgentSession(
      options.runId,
      options.sessionId,
      child,
      new BudgetTracker(options.budgets, this.now),
      options.tools ?? {},
      this.cancellationGraceMs,
      this.hardKillAfterMs,
    );
    this.sessions.set(options.runId, session);
    session.completion.finally(() => this.sessions.delete(options.runId));
    session.start(options.systemPrompt, options.input, options.resume);
    return session;
  }

  get(runId: string): AgentSession | undefined {
    return this.sessions.get(runId);
  }

  async cancel(
    runId: string,
    reason: string,
  ): Promise<SessionCompletion | undefined> {
    return this.sessions.get(runId)?.cancel(reason);
  }
}
