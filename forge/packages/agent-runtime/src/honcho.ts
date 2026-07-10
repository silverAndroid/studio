import type { TranscriptMessage } from "./types.js";

export interface TranscriptStore {
  load(runId: string): Promise<readonly TranscriptMessage[]>;
  append(runId: string, messages: readonly TranscriptMessage[]): Promise<void>;
}

export interface HonchoClient {
  health(signal?: AbortSignal): Promise<boolean>;
  hydrate(
    runId: string,
    messages: readonly TranscriptMessage[],
    signal?: AbortSignal,
  ): Promise<void>;
  sync(
    runId: string,
    messages: readonly TranscriptMessage[],
    signal?: AbortSignal,
  ): Promise<void>;
}

export interface HonchoBackoff {
  initialDelayMs: number;
  maxDelayMs: number;
  multiplier: number;
}

export type HonchoStatus =
  | { state: "disabled" }
  | { state: "healthy"; failures: number }
  | { state: "degraded"; failures: number; retryAt: number; error: string };

export class ResilientMemory {
  private failures = 0;
  private retryAt = 0;
  private lastError = "";

  constructor(
    private readonly store: TranscriptStore,
    private readonly honcho: HonchoClient | undefined,
    private readonly backoff: HonchoBackoff = {
      initialDelayMs: 1_000,
      maxDelayMs: 60_000,
      multiplier: 2,
    },
    private readonly now: () => number = Date.now,
  ) {
    if (
      backoff.initialDelayMs <= 0 ||
      backoff.maxDelayMs < backoff.initialDelayMs ||
      backoff.multiplier < 1
    )
      throw new Error("Invalid Honcho backoff policy");
  }

  status(): HonchoStatus {
    if (!this.honcho) return { state: "disabled" };
    if (this.failures === 0) return { state: "healthy", failures: 0 };
    return {
      state: "degraded",
      failures: this.failures,
      retryAt: this.retryAt,
      error: this.lastError,
    };
  }

  async hydrate(
    runId: string,
    signal?: AbortSignal,
  ): Promise<readonly TranscriptMessage[]> {
    const messages = await this.store.load(runId);
    await this.tryHoncho((client) => client.hydrate(runId, messages, signal));
    return messages;
  }

  async append(
    runId: string,
    messages: readonly TranscriptMessage[],
    signal?: AbortSignal,
  ): Promise<void> {
    await this.store.append(runId, messages);
    await this.tryHoncho((client) => client.sync(runId, messages, signal));
  }

  async probe(signal?: AbortSignal): Promise<boolean> {
    if (!this.honcho || this.now() < this.retryAt) return false;
    try {
      const healthy = await this.honcho.health(signal);
      if (!healthy) throw new Error("Honcho health check failed");
      this.markHealthy();
      return true;
    } catch (error) {
      this.markFailure(error);
      return false;
    }
  }

  private async tryHoncho(
    operation: (client: HonchoClient) => Promise<void>,
  ): Promise<void> {
    if (!this.honcho || this.now() < this.retryAt) return;
    try {
      await operation(this.honcho);
      this.markHealthy();
    } catch (error) {
      this.markFailure(error);
    }
  }

  private markHealthy(): void {
    this.failures = 0;
    this.retryAt = 0;
    this.lastError = "";
  }

  private markFailure(error: unknown): void {
    this.failures += 1;
    const delay = Math.min(
      this.backoff.maxDelayMs,
      this.backoff.initialDelayMs *
        this.backoff.multiplier ** Math.max(0, this.failures - 1),
    );
    this.retryAt = this.now() + delay;
    this.lastError = error instanceof Error ? error.message : String(error);
  }
}
