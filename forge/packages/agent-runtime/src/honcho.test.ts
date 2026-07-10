import { describe, expect, it, vi } from "vitest";
import {
  type HonchoClient,
  ResilientMemory,
  type TranscriptStore,
} from "./honcho.js";
import type { TranscriptMessage } from "./types.js";

const messages: TranscriptMessage[] = [
  {
    id: "m1",
    role: "assistant",
    content: "stored",
    createdAt: "2026-07-10T12:00:00.000Z",
  },
];

const store = (): TranscriptStore => ({
  load: vi.fn(async () => messages),
  append: vi.fn(async () => undefined),
});

describe("resilient Honcho memory", () => {
  it("keeps PostgreSQL canonical while Honcho is degraded with backoff", async () => {
    let now = 1_000;
    const postgres = store();
    const honcho: HonchoClient = {
      health: vi.fn(async () => true),
      hydrate: vi.fn(async () => {
        throw new Error("Honcho unavailable");
      }),
      sync: vi.fn(async () => undefined),
    };
    const memory = new ResilientMemory(
      postgres,
      honcho,
      { initialDelayMs: 100, maxDelayMs: 1_000, multiplier: 2 },
      () => now,
    );
    await expect(memory.hydrate("run")).resolves.toEqual(messages);
    expect(memory.status()).toEqual({
      state: "degraded",
      failures: 1,
      retryAt: 1_100,
      error: "Honcho unavailable",
    });
    await memory.append("run", messages);
    expect(postgres.append).toHaveBeenCalledOnce();
    expect(honcho.sync).not.toHaveBeenCalled();
    now = 1_100;
    await expect(memory.probe()).resolves.toBe(true);
    expect(memory.status()).toEqual({ state: "healthy", failures: 0 });
  });

  it("operates in PostgreSQL-only mode when disabled", async () => {
    const postgres = store();
    const memory = new ResilientMemory(postgres, undefined);
    await memory.append("run", messages);
    expect(postgres.append).toHaveBeenCalledWith("run", messages);
    expect(memory.status()).toEqual({ state: "disabled" });
  });
});
