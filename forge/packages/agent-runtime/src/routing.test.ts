import { describe, expect, it, vi } from "vitest";
import {
  BudgetExceededError,
  BudgetTracker,
  executeWithFallbacks,
  selectModels,
} from "./routing.js";
import type { ModelDescriptor } from "./types.js";

const models = [
  {
    id: "openrouter/model-a",
    provider: "openrouter",
    capabilities: ["tools", "json"],
    contextTokens: 128_000,
    maxOutputTokens: 8_000,
  },
  {
    id: "openrouter/model-b",
    provider: "openrouter",
    capabilities: ["tools"],
    contextTokens: 64_000,
    maxOutputTokens: 4_000,
  },
  {
    id: "other/denied",
    provider: "other",
    capabilities: ["tools"],
    contextTokens: 128_000,
    maxOutputTokens: 8_000,
  },
];

describe("constrained routing", () => {
  it("filters capabilities, context, deny rules, and fallback count", () => {
    expect(
      selectModels(
        models,
        {
          allowed: ["openrouter/auto"],
          denied: ["openrouter/model-b"],
          requiredCapabilities: ["tools", "json"],
          maxFallbacks: 1,
        },
        { contextTokens: 100_000, outputTokens: 5_000 },
      ).map(({ id }) => id),
    ).toEqual(["openrouter/model-a"]);
  });

  it("bounds retryable fallbacks and stops on permanent errors", async () => {
    const execute = vi
      .fn<(model: ModelDescriptor) => Promise<string>>()
      .mockRejectedValueOnce(new Error("rate limited"))
      .mockResolvedValueOnce("ok");
    await expect(
      executeWithFallbacks(models.slice(0, 2), execute, () => true),
    ).resolves.toBe("ok");
    expect(execute).toHaveBeenCalledTimes(2);
    await expect(
      executeWithFallbacks(
        models,
        async () => {
          throw new TypeError("invalid request");
        },
        (error) => !(error instanceof TypeError),
      ),
    ).rejects.toThrow("invalid request");
  });

  it("enforces cumulative token, cost, and time budgets", () => {
    let now = 0;
    const budget = new BudgetTracker(
      {
        maxInputTokens: 10,
        maxOutputTokens: 10,
        maxCostUsd: 1,
        maxDurationMs: 100,
      },
      () => now,
    );
    budget.record({
      provider: "openrouter",
      model: "a",
      inputTokens: 5,
      outputTokens: 5,
      costUsd: 0.5,
    });
    expect(() =>
      budget.record({
        provider: "openrouter",
        model: "a",
        inputTokens: 6,
        outputTokens: 0,
        costUsd: 0,
      }),
    ).toThrow(BudgetExceededError);
    now = 100;
    expect(() => budget.assertAvailable()).toThrow("maxDurationMs");
  });
});
