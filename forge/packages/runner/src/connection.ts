import { randomUUID } from "node:crypto";
import { EventEmitter } from "node:events";
import {
  OrchestratorRunnerFrameSchema,
  RunnerOrchestratorFrameSchema,
} from "@forge/contracts";

export type ConnectionState =
  | "disconnected"
  | "connecting"
  | "handshaking"
  | "connected"
  | "stopped";

export interface RunnerTransport {
  connect(): Promise<void>;
  close(): Promise<void>;
  send(frame: unknown): Promise<void>;
  onMessage(handler: (frame: unknown) => void): () => void;
  onClose(handler: (error?: Error) => void): () => void;
}

export interface ConnectionOptions {
  runnerId: string;
  name: string;
  capabilities: readonly {
    name: string;
    version?: string;
    attributes?: Record<string, string>;
  }[];
  maxConcurrency: number;
  heartbeatIntervalMs?: number;
  reconnectBaseMs?: number;
  reconnectMaxMs?: number;
  now?: () => Date;
  load?: () => { cpu: number; memory: number };
}

export type JobResult = {
  status: "succeeded" | "failed" | "cancelled";
  result?: unknown;
  error?: string;
};

export class RunnerConnection extends EventEmitter {
  state: ConnectionState = "disconnected";
  readonly activeJobs = new Set<string>();
  private readonly results = new Map<string, JobResult>();
  private heartbeat?: NodeJS.Timeout;
  private reconnect?: NodeJS.Timeout;
  private attempt = 0;
  private stopped = false;
  private removeListeners: (() => void)[] = [];

  constructor(
    private readonly transport: RunnerTransport,
    private readonly options: ConnectionOptions,
  ) {
    super();
    if (
      !Number.isInteger(options.maxConcurrency) ||
      options.maxConcurrency < 1
    ) {
      throw new Error("maxConcurrency must be a positive integer");
    }
  }

  async start(): Promise<void> {
    if (this.state !== "disconnected") return;
    this.stopped = false;
    await this.connect();
  }

  async stop(): Promise<void> {
    this.stopped = true;
    this.state = "stopped";
    if (this.heartbeat) clearInterval(this.heartbeat);
    if (this.reconnect) clearTimeout(this.reconnect);
    for (const remove of this.removeListeners.splice(0)) remove();
    await this.transport.close();
  }

  canAccept(requiredCapabilities: readonly string[]): boolean {
    const available = new Set(
      this.options.capabilities.map(({ name }) => name),
    );
    return (
      this.state === "connected" &&
      this.activeJobs.size < this.options.maxConcurrency &&
      requiredCapabilities.every((capability) => available.has(capability))
    );
  }

  acceptJob(jobId: string, requiredCapabilities: readonly string[]): boolean {
    if (this.results.has(jobId)) {
      void this.sendResult(jobId, this.results.get(jobId) as JobResult);
      return false;
    }
    if (this.activeJobs.has(jobId)) return true;
    if (!this.canAccept(requiredCapabilities)) return false;
    this.activeJobs.add(jobId);
    return true;
  }

  async completeJob(jobId: string, result: JobResult): Promise<void> {
    const previous = this.results.get(jobId);
    if (previous) {
      if (JSON.stringify(previous) !== JSON.stringify(result)) {
        throw new Error(`job ${jobId} already has a different terminal result`);
      }
      await this.sendResult(jobId, previous);
      return;
    }
    this.activeJobs.delete(jobId);
    this.results.set(jobId, structuredClone(result));
    await this.sendResult(jobId, result);
  }

  getJobResult(jobId: string): JobResult | undefined {
    const result = this.results.get(jobId);
    return result ? structuredClone(result) : undefined;
  }

  private async connect(): Promise<void> {
    this.state = "connecting";
    try {
      await this.transport.connect();
      this.state = "handshaking";
      this.removeListeners.push(
        this.transport.onMessage((frame) => this.handleMessage(frame)),
        this.transport.onClose((error) => this.handleClose(error)),
      );
      await this.send(
        this.frame("hello", {
          runnerId: this.options.runnerId,
          name: this.options.name,
          platform: "darwin",
          architecture: process.arch === "arm64" ? "arm64" : "x64",
          capabilities: this.options.capabilities,
          maxConcurrency: this.options.maxConcurrency,
        }),
      );
    } catch (error) {
      this.handleClose(
        error instanceof Error ? error : new Error(String(error)),
      );
    }
  }

  private handleMessage(value: unknown): void {
    const parsed = OrchestratorRunnerFrameSchema.safeParse(value);
    if (!parsed.success) {
      this.emit("protocolError", parsed.error);
      return;
    }
    const frame = parsed.data;
    if (frame.type === "hello.accept") {
      this.state = "connected";
      this.attempt = 0;
      const interval = frame.heartbeatIntervalMs;
      if (this.heartbeat) clearInterval(this.heartbeat);
      this.heartbeat = setInterval(() => void this.sendHeartbeat(), interval);
      void this.sendHeartbeat();
    }
    this.emit("frame", frame);
  }

  private handleClose(error?: Error): void {
    if (this.stopped || this.state === "stopped") return;
    this.state = "disconnected";
    if (this.heartbeat) clearInterval(this.heartbeat);
    for (const remove of this.removeListeners.splice(0)) remove();
    this.emit("disconnect", error);
    const base = this.options.reconnectBaseMs ?? 250;
    const maximum = this.options.reconnectMaxMs ?? 30_000;
    const delay = Math.min(maximum, base * 2 ** this.attempt++);
    const jittered = Math.round(delay * (0.75 + Math.random() * 0.5));
    this.reconnect = setTimeout(() => void this.connect(), jittered);
  }

  private async sendHeartbeat(): Promise<void> {
    if (this.state !== "connected") return;
    const load = this.options.load?.() ?? { cpu: 0, memory: 0 };
    await this.send(
      this.frame("heartbeat", {
        runnerId: this.options.runnerId,
        activeJobIds: [...this.activeJobs],
        load: { cpu: clamp(load.cpu), memory: clamp(load.memory) },
      }),
    );
  }

  private sendResult(jobId: string, result: JobResult): Promise<void> {
    return this.send(this.frame("job.result", { jobId, ...result }));
  }

  private send(frame: unknown): Promise<void> {
    return this.transport.send(RunnerOrchestratorFrameSchema.parse(frame));
  }

  private frame(
    type: string,
    fields: Record<string, unknown>,
  ): Record<string, unknown> {
    return {
      protocolVersion: 1,
      frameId: randomUUID(),
      sentAt: (this.options.now?.() ?? new Date()).toISOString(),
      type,
      ...fields,
    };
  }
}

function clamp(value: number): number {
  return Math.max(0, Math.min(1, Number.isFinite(value) ? value : 0));
}
