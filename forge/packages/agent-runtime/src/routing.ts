import type {
  ModelDescriptor,
  ModelPolicy,
  RuntimeBudgets,
  RuntimeUsage,
} from "./types.js";

export class BudgetExceededError extends Error {
  constructor(readonly budget: keyof RuntimeBudgets) {
    super(`Runtime budget exceeded: ${budget}`);
    this.name = "BudgetExceededError";
  }
}

export class BudgetTracker {
  readonly startedAt: number;
  private inputTokens = 0;
  private outputTokens = 0;
  private costUsd = 0;

  constructor(
    readonly limits: RuntimeBudgets,
    private readonly now: () => number = Date.now,
  ) {
    this.startedAt = now();
  }

  assertAvailable(): void {
    if (this.now() - this.startedAt >= this.limits.maxDurationMs)
      throw new BudgetExceededError("maxDurationMs");
    if (this.inputTokens >= this.limits.maxInputTokens)
      throw new BudgetExceededError("maxInputTokens");
    if (this.outputTokens >= this.limits.maxOutputTokens)
      throw new BudgetExceededError("maxOutputTokens");
    if (this.costUsd >= this.limits.maxCostUsd)
      throw new BudgetExceededError("maxCostUsd");
  }

  record(usage: RuntimeUsage): void {
    if (
      !Number.isInteger(usage.inputTokens) ||
      usage.inputTokens < 0 ||
      !Number.isInteger(usage.outputTokens) ||
      usage.outputTokens < 0 ||
      !Number.isFinite(usage.costUsd) ||
      usage.costUsd < 0
    )
      throw new Error("Invalid usage record");
    const inputTokens = this.inputTokens + usage.inputTokens;
    const outputTokens = this.outputTokens + usage.outputTokens;
    const costUsd = this.costUsd + usage.costUsd;
    if (inputTokens > this.limits.maxInputTokens)
      throw new BudgetExceededError("maxInputTokens");
    if (outputTokens > this.limits.maxOutputTokens)
      throw new BudgetExceededError("maxOutputTokens");
    if (costUsd > this.limits.maxCostUsd)
      throw new BudgetExceededError("maxCostUsd");
    if (this.now() - this.startedAt > this.limits.maxDurationMs)
      throw new BudgetExceededError("maxDurationMs");
    this.inputTokens = inputTokens;
    this.outputTokens = outputTokens;
    this.costUsd = costUsd;
  }

  snapshot(): Readonly<{
    inputTokens: number;
    outputTokens: number;
    costUsd: number;
    durationMs: number;
  }> {
    return {
      inputTokens: this.inputTokens,
      outputTokens: this.outputTokens,
      costUsd: this.costUsd,
      durationMs: Math.max(0, this.now() - this.startedAt),
    };
  }
}

const isDenied = (id: string, denied: readonly string[]): boolean =>
  denied.some(
    (pattern) =>
      id === pattern ||
      (pattern.endsWith("/*") && id.startsWith(pattern.slice(0, -1))),
  );

const isAllowed = (id: string, allowed: readonly string[]): boolean =>
  allowed.some(
    (pattern) =>
      id === pattern ||
      pattern === "openrouter/auto" ||
      (pattern.endsWith("/*") && id.startsWith(pattern.slice(0, -1))),
  );

export const selectModels = (
  available: readonly ModelDescriptor[],
  policy: ModelPolicy,
  requirements: { contextTokens: number; outputTokens: number },
): ModelDescriptor[] => {
  if (!Number.isInteger(policy.maxFallbacks) || policy.maxFallbacks < 0)
    throw new Error("maxFallbacks must be a non-negative integer");
  const eligible = available.filter(
    (model) =>
      isAllowed(model.id, policy.allowed) &&
      !isDenied(model.id, policy.denied) &&
      policy.requiredCapabilities.every((capability) =>
        model.capabilities.includes(capability),
      ) &&
      model.contextTokens >= requirements.contextTokens &&
      model.maxOutputTokens >= requirements.outputTokens,
  );
  if (eligible.length === 0)
    throw new Error("No model satisfies runtime policy");
  return eligible.slice(0, policy.maxFallbacks + 1);
};

export interface ModelAttempt<T> {
  model: ModelDescriptor;
  execute: (model: ModelDescriptor) => Promise<T>;
  retryable: (error: unknown) => boolean;
}

export const executeWithFallbacks = async <T>(
  models: readonly ModelDescriptor[],
  execute: (model: ModelDescriptor) => Promise<T>,
  retryable: (error: unknown) => boolean,
): Promise<T> => {
  let lastError: unknown;
  for (const model of models) {
    try {
      return await execute(model);
    } catch (error) {
      lastError = error;
      if (!retryable(error)) throw error;
    }
  }
  throw lastError ?? new Error("No model attempts were available");
};
