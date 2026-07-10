import { EventEmitter } from "node:events";
import { afterEach, describe, expect, it, vi } from "vitest";
import { type ChildHandle, ChildProcessAgentRuntime } from "./runtime.js";

const RUN_ID = "11111111-1111-4111-8111-111111111111";
const SESSION_ID = "22222222-2222-4222-8222-222222222222";
const REQUEST_ID = "33333333-3333-4333-8333-333333333333";

class FakeChild extends EventEmitter implements ChildHandle {
  connected = true;
  killed = false;
  sent: unknown[] = [];
  signals: Array<NodeJS.Signals | number | undefined> = [];

  send(message: unknown, callback?: (error: Error | null) => void): boolean {
    this.sent.push(message);
    callback?.(null);
    return true;
  }

  kill(signal?: NodeJS.Signals | number): boolean {
    this.killed = true;
    this.signals.push(signal);
    if (signal === "SIGKILL") {
      this.connected = false;
      this.emit("exit", null, signal);
    }
    return true;
  }

  receive(message: unknown): void {
    this.emit("message", message);
  }
}

const base = (type: string) => ({
  protocolVersion: 1,
  messageId: "44444444-4444-4444-8444-444444444444",
  runId: RUN_ID,
  sentAt: "2026-07-10T12:00:00.000Z",
  type,
});

const budgets = {
  maxInputTokens: 100,
  maxOutputTokens: 100,
  maxCostUsd: 1,
  maxDurationMs: 10_000,
};

const makeRuntime = (child: FakeChild, tools = {}) => {
  const runtime = new ChildProcessAgentRuntime({
    childEntrypoint: "/fake/child.js",
    childFactory: () => child,
    cancellationGraceMs: 100,
    hardKillAfterMs: 50,
  });
  const session = runtime.start({
    runId: RUN_ID,
    sessionId: SESSION_ID,
    systemPrompt: "system",
    input: "input",
    resume: true,
    budgets,
    tools,
  });
  return { runtime, session };
};

afterEach(() => vi.useRealTimers());

describe("child process runtime", () => {
  it("spawns one child per run and sends a validated resumable start", () => {
    const child = new FakeChild();
    const { runtime } = makeRuntime(child);
    expect(child.sent[0]).toMatchObject({
      type: "session.start",
      runId: RUN_ID,
      sessionId: SESSION_ID,
      resume: true,
    });
    expect(() =>
      runtime.start({
        runId: RUN_ID,
        sessionId: SESSION_ID,
        systemPrompt: "again",
        input: "again",
        resume: false,
        budgets,
      }),
    ).toThrow("already has an agent child");
  });

  it("rejects malformed child IPC and hard terminates isolation", async () => {
    const child = new FakeChild();
    const { session } = makeRuntime(child);
    const errors: Error[] = [];
    session.on("protocolError", (error) => errors.push(error));
    child.receive({
      ...base("tool.request"),
      requestId: REQUEST_ID,
      name: "read",
    });
    await expect(session.completion).resolves.toMatchObject({
      outcome: "failed",
    });
    expect(errors[0]?.message).toContain("Invalid child IPC message");
    expect(child.signals).toEqual(["SIGKILL"]);
  });

  it("exposes only injected tools and returns typed results", async () => {
    const child = new FakeChild();
    const read = vi.fn(async () => ({ content: "safe" }));
    makeRuntime(child, { read });
    child.receive({
      ...base("tool.request"),
      requestId: REQUEST_ID,
      name: "shell",
      input: {},
    });
    await vi.waitFor(() =>
      expect(child.sent).toContainEqual(
        expect.objectContaining({
          type: "tool.result",
          requestId: REQUEST_ID,
          ok: false,
          error: "Tool is not exposed: shell",
        }),
      ),
    );
    child.receive({
      ...base("tool.request"),
      messageId: "55555555-5555-4555-8555-555555555555",
      requestId: "66666666-6666-4666-8666-666666666666",
      name: "read",
      input: { path: "src/index.ts" },
    });
    await vi.waitFor(() => expect(read).toHaveBeenCalledOnce());
    expect(child.sent).toContainEqual(
      expect.objectContaining({
        type: "tool.result",
        ok: true,
        result: { content: "safe" },
      }),
    );
  });

  it("cancels when cumulative usage exceeds budget", async () => {
    const child = new FakeChild();
    const { session } = makeRuntime(child);
    child.receive({
      ...base("usage"),
      provider: "openrouter",
      model: "model-a",
      inputTokens: 101,
      outputTokens: 1,
      costUsd: 0.1,
    });
    await vi.waitFor(() =>
      expect(child.sent).toContainEqual(
        expect.objectContaining({
          type: "session.cancel",
          reason: expect.stringContaining("maxInputTokens"),
        }),
      ),
    );
    expect(session).toBeDefined();
  });

  it("uses cooperative cancellation before TERM and KILL", async () => {
    vi.useFakeTimers();
    const child = new FakeChild();
    const { session } = makeRuntime(child);
    const completion = session.cancel("stop requested");
    expect(child.sent).toContainEqual(
      expect.objectContaining({
        type: "session.cancel",
        reason: "stop requested",
      }),
    );
    await vi.advanceTimersByTimeAsync(100);
    expect(child.signals).toEqual(["SIGTERM"]);
    await vi.advanceTimersByTimeAsync(50);
    expect(child.signals).toEqual(["SIGTERM", "SIGKILL"]);
    await expect(completion).resolves.toEqual({ outcome: "cancelled" });
  });
});
