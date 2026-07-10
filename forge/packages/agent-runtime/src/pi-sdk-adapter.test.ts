import type { AgentSessionEvent } from "@earendil-works/pi-coding-agent";
import { describe, expect, it, vi } from "vitest";
import { parseParentIpc } from "./ipc.js";
import {
  PiCodingAgentAdapter,
  type PiSdkSessionFactoryInput,
} from "./pi-sdk-adapter.js";
import type { ParentToChildIpc } from "./types.js";

const RUN_ID = "11111111-1111-4111-8111-111111111111";
const SESSION_ID = "22222222-2222-4222-8222-222222222222";

class MessageQueue implements AsyncIterable<ParentToChildIpc> {
  private readonly values: ParentToChildIpc[] = [];
  private readonly waiters: Array<
    (result: IteratorResult<ParentToChildIpc>) => void
  > = [];

  push(message: unknown): void {
    const parsed = parseParentIpc(message);
    const waiter = this.waiters.shift();
    if (waiter) waiter({ value: parsed, done: false });
    else this.values.push(parsed);
  }

  [Symbol.asyncIterator](): AsyncIterator<ParentToChildIpc> {
    return {
      next: () => {
        const value = this.values.shift();
        if (value) return Promise.resolve({ value, done: false });
        return new Promise((resolve) => this.waiters.push(resolve));
      },
    };
  }
}

const base = () => ({
  protocolVersion: 1 as const,
  messageId: crypto.randomUUID(),
  runId: RUN_ID,
  sentAt: "2026-07-10T12:00:00.000Z",
});

const parsedStart = parseParentIpc({
  ...base(),
  type: "session.start",
  sessionId: SESSION_ID,
  systemPrompt: "Forge system prompt",
  input: "Continue the approved plan",
  resume: true,
});
if (parsedStart.type !== "session.start") throw new Error("Invalid test start");
const start = parsedStart;

const deferred = <T>() => {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((complete) => {
    resolve = complete;
  });
  return { promise, resolve };
};

describe("Pi SDK concrete adapter", () => {
  it("supplies model/session config while exposing only Forge bridge tools", async () => {
    const prompt = deferred<void>();
    let listener: ((event: AgentSessionEvent) => void) | undefined;
    let factoryInput: PiSdkSessionFactoryInput | undefined;
    const session = {
      isStreaming: true,
      model: { provider: "openrouter", id: "model-a" },
      subscribe: vi.fn((next: (event: AgentSessionEvent) => void) => {
        listener = next;
        return vi.fn();
      }),
      prompt: vi.fn(() => prompt.promise),
      steer: vi.fn(async () => undefined),
      followUp: vi.fn(async () => undefined),
      abort: vi.fn(async () => undefined),
      dispose: vi.fn(),
    };
    const adapter = new PiCodingAgentAdapter({
      cwd: "/workspace",
      agentDir: "/agent",
      session: { thinkingLevel: "high" },
      tools: [
        {
          name: "workspace.read",
          description: "Read through the Forge orchestrator",
          parameters: {
            type: "object",
            properties: { path: { type: "string" } },
            required: ["path"],
          },
        },
      ],
      createSession: async (input) => {
        factoryInput = input;
        return session;
      },
    });
    const messages = new MessageQueue();
    const emitted: Array<{ type: string; [key: string]: unknown }> = [];
    const controller = new AbortController();
    const running = adapter.run({
      start,
      messages,
      emit: (event) => emitted.push(event),
      signal: controller.signal,
    });
    await vi.waitFor(() => expect(session.prompt).toHaveBeenCalledOnce());
    expect(factoryInput).toMatchObject({
      cwd: "/workspace",
      agentDir: "/agent",
      systemPrompt: "Forge system prompt",
      sessionOptions: { thinkingLevel: "high" },
      toolNames: ["workspace.read"],
    });
    expect(factoryInput?.customTools).toHaveLength(1);
    expect(session.prompt).toHaveBeenCalledWith("Continue the approved plan", {
      expandPromptTemplates: false,
    });

    listener?.({
      type: "message_end",
      message: {
        role: "assistant",
        content: [{ type: "text", text: "Implemented safely" }],
        usage: {
          input: 10,
          output: 4,
          cacheRead: 2,
          cacheWrite: 1,
          cost: { total: 0.03 },
        },
      },
    } as AgentSessionEvent);
    expect(emitted).toEqual(
      expect.arrayContaining([
        {
          type: "message",
          role: "assistant",
          content: "Implemented safely",
        },
        {
          type: "usage",
          usage: {
            provider: "openrouter",
            model: "model-a",
            inputTokens: 13,
            outputTokens: 4,
            costUsd: 0.03,
          },
        },
      ]),
    );

    const tool = factoryInput?.customTools[0];
    if (!tool) throw new Error("Missing custom tool");
    const toolResultPromise = tool.execute(
      "sdk-call-id",
      { path: "src/index.ts" },
      undefined,
      undefined,
      {} as never,
    );
    await vi.waitFor(() =>
      expect(emitted.some((event) => event.type === "tool")).toBe(true),
    );
    const toolEvent = emitted.find((event) => event.type === "tool");
    if (typeof toolEvent?.requestId !== "string")
      throw new Error("Missing Forge request ID");
    messages.push({
      ...base(),
      type: "tool.result",
      requestId: toolEvent.requestId,
      ok: true,
      result: { content: "file" },
    });
    await expect(toolResultPromise).resolves.toMatchObject({
      content: [{ type: "text", text: '{"content":"file"}' }],
    });

    messages.push({
      ...base(),
      type: "session.answer",
      promptId: "33333333-3333-4333-8333-333333333333",
      optionIds: ["teams"],
      text: "Internal teams",
    });
    await vi.waitFor(() => expect(session.steer).toHaveBeenCalledOnce());
    expect(session.followUp).not.toHaveBeenCalled();

    controller.abort("stop");
    await vi.waitFor(() => expect(session.abort).toHaveBeenCalledOnce());
    await running;
    expect(session.dispose).toHaveBeenCalledOnce();
  });

  it("propagates message pump failures and aborts the active session", async () => {
    const prompt = deferred<void>();
    const session = {
      isStreaming: false,
      subscribe: vi.fn(() => vi.fn()),
      prompt: vi.fn(() => prompt.promise),
      steer: vi.fn(async () => undefined),
      followUp: vi.fn(async () => undefined),
      abort: vi.fn(async () => undefined),
      dispose: vi.fn(),
    };
    const messages: AsyncIterable<ParentToChildIpc> = {
      [Symbol.asyncIterator]: () => ({
        next: async () => {
          throw new Error("IPC message pump failed");
        },
      }),
    };
    const adapter = new PiCodingAgentAdapter({
      cwd: "/workspace",
      createSession: async () => session,
    });

    await expect(
      adapter.run({
        start,
        messages,
        emit: vi.fn(),
        signal: new AbortController().signal,
      }),
    ).rejects.toThrow("IPC message pump failed");
    expect(session.abort).toHaveBeenCalledOnce();
    expect(session.dispose).toHaveBeenCalledOnce();
  });

  it("rejects invalid or duplicate Forge tool declarations", () => {
    expect(
      () =>
        new PiCodingAgentAdapter({
          cwd: "/workspace",
          tools: [{ name: "../read", description: "bad", parameters: {} }],
        }),
    ).toThrow("Invalid Forge tool name");
    expect(
      () =>
        new PiCodingAgentAdapter({
          cwd: "/workspace",
          tools: [
            { name: "read", description: "one", parameters: {} },
            { name: "read", description: "two", parameters: {} },
          ],
        }),
    ).toThrow("Duplicate Forge tool");
  });
});
