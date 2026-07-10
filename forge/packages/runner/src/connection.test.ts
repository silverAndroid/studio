import { randomUUID } from "node:crypto";
import { EventEmitter } from "node:events";
import {
  type RunnerOrchestratorFrame,
  RunnerOrchestratorFrameSchema,
} from "@forge/contracts";
import { describe, expect, it, vi } from "vitest";
import { RunnerConnection, type RunnerTransport } from "./connection.js";

const RUNNER_ID = "00000000-0000-4000-8000-000000000001";
const JOB_ID = "00000000-0000-4000-8000-000000000002";
const JOB_ID_2 = "00000000-0000-4000-8000-000000000003";

class FakeTransport implements RunnerTransport {
  readonly events = new EventEmitter();
  readonly sent: RunnerOrchestratorFrame[] = [];

  async connect(): Promise<void> {}
  async close(): Promise<void> {}
  async send(frame: unknown): Promise<void> {
    this.sent.push(RunnerOrchestratorFrameSchema.parse(frame));
  }
  onMessage(handler: (frame: unknown) => void): () => void {
    this.events.on("message", handler);
    return () => this.events.off("message", handler);
  }
  onClose(handler: (error?: Error) => void): () => void {
    this.events.on("close", handler);
    return () => this.events.off("close", handler);
  }
}

function accepted(
  extra: Record<string, unknown> = {},
): Record<string, unknown> {
  return {
    protocolVersion: 1,
    frameId: randomUUID(),
    sentAt: new Date().toISOString(),
    type: "hello.accept",
    heartbeatIntervalMs: 1_000,
    maxFrameBytes: 1024 * 1024,
    ...extra,
  };
}

describe("RunnerConnection", () => {
  it("parses all inbound and outbound frames with the frozen schemas", async () => {
    vi.useFakeTimers();
    const transport = new FakeTransport();
    const connection = new RunnerConnection(transport, {
      runnerId: RUNNER_ID,
      name: "test",
      capabilities: [{ name: "node" }],
      maxConcurrency: 1,
      heartbeatIntervalMs: 1_000,
    });
    await connection.start();
    expect(transport.sent[0]?.type).toBe("hello");
    transport.events.emit("message", accepted());
    await vi.advanceTimersByTimeAsync(0);
    expect(connection.state).toBe("connected");
    expect(connection.acceptJob(JOB_ID, ["node"])).toBe(true);
    expect(connection.acceptJob(JOB_ID_2, ["node"])).toBe(false);
    await connection.completeJob(JOB_ID, {
      status: "succeeded",
      result: { ok: true },
    });
    expect(connection.acceptJob(JOB_ID, ["node"])).toBe(false);
    expect(
      transport.sent.filter(({ type }) => type === "job.result"),
    ).toHaveLength(2);
    await connection.stop();
    vi.useRealTimers();
  });

  it("rejects malformed inbound and outbound frames", async () => {
    vi.useFakeTimers();
    const transport = new FakeTransport();
    const connection = new RunnerConnection(transport, {
      runnerId: RUNNER_ID,
      name: "test",
      capabilities: [],
      maxConcurrency: 1,
    });
    const protocolErrors: unknown[] = [];
    connection.on("protocolError", (error) => protocolErrors.push(error));
    await connection.start();
    transport.events.emit("message", accepted({ injected: true }));
    expect(connection.state).toBe("handshaking");
    expect(protocolErrors).toHaveLength(1);
    transport.events.emit("message", accepted());
    await vi.advanceTimersByTimeAsync(0);
    expect(connection.acceptJob(JOB_ID, [])).toBe(true);
    await expect(
      connection.completeJob(JOB_ID, {
        status: "succeeded",
        result: BigInt(1),
      }),
    ).rejects.toThrow();
    await connection.stop();
    vi.useRealTimers();
  });

  it("reconnects with backoff after transport closure", async () => {
    vi.useFakeTimers();
    const transport = new FakeTransport();
    const connect = vi.spyOn(transport, "connect");
    const connection = new RunnerConnection(transport, {
      runnerId: RUNNER_ID,
      name: "test",
      capabilities: [],
      maxConcurrency: 1,
      reconnectBaseMs: 10,
      reconnectMaxMs: 10,
    });
    await connection.start();
    transport.events.emit("close");
    await vi.advanceTimersByTimeAsync(20);
    expect(connect).toHaveBeenCalledTimes(2);
    await connection.stop();
    vi.useRealTimers();
  });
});
