import { describe, expect, it } from "vitest";
import {
  buildContinuationContext,
  buildSystemPrompt,
  SessionMechanics,
} from "./prompts.js";
import type { RuntimePlan, RuntimePrompt } from "./types.js";

const runId = "11111111-1111-4111-8111-111111111111";
const prompt: RuntimePrompt = {
  id: "22222222-2222-4222-8222-222222222222",
  runId,
  kind: "choice",
  question: "Which audience?",
  options: [{ id: "teams", label: "Teams" }],
  status: "pending",
  allowFreeText: true,
  createdAt: "2026-07-10T12:00:00.000Z",
  answeredAt: null,
};
const plan: RuntimePlan = {
  id: "33333333-3333-4333-8333-333333333333",
  runId,
  version: 1,
  status: "pending",
  productBrief: "A focused product",
  selectedStack: "tanstack_start",
  steps: [
    { id: "one", title: "Build", description: "Build it", dependsOn: [] },
  ],
  createdAt: "2026-07-10T12:01:00.000Z",
};

describe("prompt and session mechanics", () => {
  it("layers original traits and continuation after policy context", () => {
    const output = buildSystemPrompt({
      foundation: "Protect user work.",
      workflow: "Stay in budget.",
      workspace: "/workspace",
      task: "Build the issue.",
      continuation: "Resume approved work.",
      traits: { initiative: "proactive" },
    });
    expect(output).toContain("Initiative: proactive");
    expect(output.indexOf("Workflow policy")).toBeLessThan(
      output.indexOf("Continuation context"),
    );
  });

  it("enforces brainstorm, plan, approval, and execution transitions", () => {
    const mechanics = new SessionMechanics(runId);
    mechanics.requestInput(prompt);
    expect(mechanics.phase).toBe("awaiting_input");
    mechanics.answer(prompt.id);
    mechanics.proposePlan(plan);
    expect(mechanics.phase).toBe("awaiting_plan_approval");
    mechanics.decidePlan("approve");
    mechanics.complete();
    expect(mechanics.phase).toBe("completed");
  });

  it("restores continuation state and bounds transcript context", () => {
    const restored = new SessionMechanics(runId, {
      phase: "awaiting_plan_approval",
      plan,
    });
    expect(restored.snapshot()).toEqual({
      phase: "awaiting_plan_approval",
      plan,
    });
    const context = buildContinuationContext(
      "summary",
      [
        { id: "1", role: "user", content: "old", createdAt: "2026-01-01" },
        {
          id: "2",
          role: "assistant",
          content: "recent",
          createdAt: "2026-01-02",
        },
      ],
      60,
    );
    expect(context).toContain("Prior summary: summary");
    expect(context.length).toBeLessThanOrEqual(60);
  });
});
