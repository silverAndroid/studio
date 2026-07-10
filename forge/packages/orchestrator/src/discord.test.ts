import { describe, expect, it, vi } from "vitest";
import {
  DiscordAdapter,
  type DiscordAnswerStore,
  DiscordGatewayLifecycle,
  FakeDiscordRest,
  type GatewayConnector,
  type GatewayEvent,
  type GatewaySocket,
} from "./discord.js";

class AtomicAnswers implements DiscordAnswerStore {
  private readonly answered = new Set<string>();
  async answer(input: { promptId: string }): Promise<{ won: boolean }> {
    if (this.answered.has(input.promptId)) return { won: false };
    this.answered.add(input.promptId);
    return { won: true };
  }
}

const prompt = {
  id: "prompt-1",
  runId: "run-1",
  kind: "choice" as const,
  question: "Pick one",
  options: [
    { id: "a", label: "A" },
    { id: "b", label: "B" },
  ],
  status: "pending" as const,
};

describe("Discord adapter", () => {
  it("posts run links and accepts the first configured-channel member answer", async () => {
    const rest = new FakeDiscordRest();
    const adapter = new DiscordAdapter(
      "channel",
      "https://forge.invalid",
      rest,
      new AtomicAnswers(),
    );
    await adapter.notifyRun("run-1", "Started");
    await adapter.postPrompt(prompt);
    const payload = rest.posts[1]?.payload as {
      components: Array<{
        type: number;
        components: Array<{ custom_id: string }>;
      }>;
    };
    const row = payload.components[0];
    const customId = row?.components[0]?.custom_id as string;
    expect(row?.type).toBe(1);
    expect(
      new Set(row?.components.map((component) => component.custom_id)).size,
    ).toBe(2);
    await expect(
      adapter.interaction({
        id: "i1",
        customId,
        channelId: "channel",
        memberId: "member",
        selectedValues: ["a"],
      }),
    ).resolves.toBe("accepted");
    await expect(
      adapter.interaction({
        id: "i2",
        customId,
        channelId: "channel",
        memberId: "member2",
        selectedValues: ["b"],
      }),
    ).resolves.toBe("rejected");
    const notification = rest.posts[0]?.payload as
      | { content: string }
      | undefined;
    expect(notification?.content).toContain("https://forge.invalid/runs/run-1");
  });

  it("posts selects inside action rows with option IDs", async () => {
    const rest = new FakeDiscordRest();
    const adapter = new DiscordAdapter(
      "channel",
      "https://forge.invalid",
      rest,
      new AtomicAnswers(),
    );
    await adapter.postPrompt({
      ...prompt,
      options: Array.from({ length: 6 }, (_, index) => ({
        id: `option-${index}`,
        label: `Option ${index}`,
      })),
    });
    const payload = rest.posts[0]?.payload as {
      components: Array<{
        type: number;
        components: Array<{
          type: number;
          options: Array<{ label: string; value: string }>;
        }>;
      }>;
    };
    expect(payload.components[0]?.type).toBe(1);
    expect(payload.components[0]?.components[0]?.type).toBe(3);
    expect(payload.components[0]?.components[0]?.options).toHaveLength(6);
    expect(payload.components[0]?.components[0]?.options[0]).toEqual({
      label: "Option 0",
      value: "option-0",
    });
  });

  it("rejects free text, wrong channels, stale and deleted interactions", async () => {
    const rest = new FakeDiscordRest();
    const adapter = new DiscordAdapter(
      "channel",
      "https://forge.invalid",
      rest,
      new AtomicAnswers(),
    );
    await expect(
      adapter.postPrompt({ ...prompt, kind: "text" }),
    ).rejects.toThrow("free-text");
    await adapter.postPrompt(prompt);
    const payload = rest.posts[0]?.payload as {
      components: Array<{ components: Array<{ custom_id: string }> }>;
    };
    const customId = payload.components[0]?.components[0]?.custom_id as string;
    await expect(
      adapter.interaction({
        id: "wrong",
        customId,
        channelId: "other",
        memberId: "member",
        selectedValues: ["a"],
      }),
    ).resolves.toBe("rejected");
    await expect(
      adapter.interaction({
        id: "deleted",
        customId,
        channelId: "channel",
        memberId: "member",
        selectedValues: ["a"],
        messageDeleted: true,
      }),
    ).resolves.toBe("rejected");
    await expect(
      adapter.interaction({
        id: "stale",
        customId: "forge:prompt:nope:000000000000",
        channelId: "channel",
        memberId: "member",
        selectedValues: ["a"],
      }),
    ).resolves.toBe("rejected");
  });
});

describe("Discord gateway lifecycle", () => {
  it("identifies, heartbeats and reconnects with resume state", async () => {
    vi.useFakeTimers();
    try {
      const sent: unknown[] = [];
      let callbacks:
        | { onDispatch: (event: GatewayEvent) => void; onClose: () => void }
        | undefined;
      let connections = 0;
      const socket: GatewaySocket = {
        send(value) {
          sent.push(value);
        },
        close() {},
      };
      const urls: Array<string | undefined> = [];
      const connector: GatewayConnector = {
        async connect(url, next) {
          urls.push(url);
          callbacks = next;
          connections += 1;
          return socket;
        },
      };
      const lifecycle = new DiscordGatewayLifecycle(
        connector,
        "gateway-token",
        async () => {},
        () => 0,
      );
      await lifecycle.start();
      callbacks?.onDispatch({ op: "hello", heartbeatIntervalMs: 1000 });
      callbacks?.onDispatch({
        op: "ready",
        sessionId: "session",
        resumeGatewayUrl: "wss://resume.invalid",
        sequence: 3,
      });
      expect(sent[0]).toEqual({
        op: 2,
        d: {
          token: "gateway-token",
          intents: 0,
          properties: {
            os: process.platform,
            browser: "forge",
            device: "forge",
          },
        },
      });
      await vi.advanceTimersByTimeAsync(1000);
      expect(sent[1]).toEqual({ op: 1, d: 3 });
      callbacks?.onDispatch({ op: "heartbeat_ack" });
      callbacks?.onClose();
      await vi.advanceTimersByTimeAsync(400);
      expect(connections).toBe(2);
      callbacks?.onDispatch({ op: "hello", heartbeatIntervalMs: 1000 });
      expect(urls).toEqual([undefined, "wss://resume.invalid"]);
      expect(sent.at(-1)).toEqual({
        op: 6,
        d: { token: "gateway-token", session_id: "session", seq: 3 },
      });
      lifecycle.stop();
    } finally {
      vi.useRealTimers();
    }
  });
});
