import { EventEmitter } from "node:events";
import { describe, expect, it, vi } from "vitest";
import {
  type IpcChannel,
  type PiAgentAdapter,
  runAgentChild,
} from "./pi-adapter.js";

class FakeChannel extends EventEmitter implements IpcChannel {
  sent: unknown[] = [];
  disconnected = false;

  send(message: unknown, callback?: (error: Error | null) => void): boolean {
    this.sent.push(message);
    callback?.(null);
    return true;
  }

  disconnect(): void {
    this.disconnected = true;
  }
}

const start = {
  protocolVersion: 1,
  messageId: "11111111-1111-4111-8111-111111111111",
  runId: "22222222-2222-4222-8222-222222222222",
  sentAt: "2026-07-10T12:00:00.000Z",
  type: "session.start",
  sessionId: "33333333-3333-4333-8333-333333333333",
  systemPrompt: "system",
  input: "build",
  resume: false,
} as const;

describe("injected Pi adapter child host", () => {
  it("normalizes adapter output over frozen IPC", async () => {
    const channel = new FakeChannel();
    const adapter: PiAgentAdapter = {
      run: vi.fn(async ({ emit }) => {
        emit({ type: "message", role: "assistant", content: "working" });
        emit({
          type: "usage",
          usage: {
            provider: "openrouter",
            model: "model-a",
            inputTokens: 10,
            outputTokens: 2,
            costUsd: 0.01,
          },
        });
      }),
    };
    runAgentChild(adapter, channel);
    channel.emit("message", start);
    await vi.waitFor(() => expect(channel.disconnected).toBe(true));
    expect(channel.sent).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          type: "session.ready",
          sessionId: start.sessionId,
        }),
        expect.objectContaining({
          type: "session.message",
          content: "working",
        }),
        expect.objectContaining({ type: "usage", inputTokens: 10 }),
        expect.objectContaining({
          type: "session.completed",
          outcome: "completed",
        }),
      ]),
    );
  });

  it("delivers cooperative cancellation to the injected adapter", async () => {
    const channel = new FakeChannel();
    let observedSignal: AbortSignal | undefined;
    const adapter: PiAgentAdapter = {
      run: async ({ messages, signal }) => {
        observedSignal = signal;
        for await (const message of messages) {
          if (message.type === "session.cancel") break;
        }
      },
    };
    runAgentChild(adapter, channel);
    channel.emit("message", start);
    channel.emit("message", {
      protocolVersion: 1,
      messageId: "44444444-4444-4444-8444-444444444444",
      runId: start.runId,
      sentAt: start.sentAt,
      type: "session.cancel",
      reason: "stop",
    });
    await vi.waitFor(() => expect(channel.disconnected).toBe(true));
    expect(observedSignal?.aborted).toBe(true);
    expect(channel.sent).toContainEqual(
      expect.objectContaining({
        type: "session.completed",
        outcome: "cancelled",
      }),
    );
  });
});
