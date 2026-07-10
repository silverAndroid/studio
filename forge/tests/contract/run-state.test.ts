import {
  assertRunTransition,
  canTransitionRun,
  isTerminalRunState,
  RUN_STATES,
  RunStateSchema,
  RunTransitionSchema,
} from "@forge/contracts";
import { describe, expect, it } from "vitest";

describe("run state contracts", () => {
  it("contains the exact Phase 1 states", () => {
    expect(RUN_STATES).toEqual([
      "queued",
      "preparing",
      "brainstorming",
      "awaiting_input",
      "planning",
      "awaiting_plan_approval",
      "executing",
      "verifying",
      "succeeded",
      "failed",
      "stopping",
      "stopped",
      "retry_wait",
    ]);
  });

  it("rejects unknown states", () => {
    expect(RunStateSchema.safeParse("running").success).toBe(false);
  });

  it("permits defined lifecycle transitions", () => {
    expect(canTransitionRun("queued", "preparing")).toBe(true);
    expect(canTransitionRun("executing", "verifying")).toBe(true);
    expect(canTransitionRun("verifying", "succeeded")).toBe(true);
    expect(canTransitionRun("stopping", "stopped")).toBe(true);
    expect(canTransitionRun("retry_wait", "executing")).toBe(true);
  });

  it("blocks skipped, self, and terminal transitions", () => {
    expect(canTransitionRun("queued", "succeeded")).toBe(false);
    expect(canTransitionRun("executing", "executing")).toBe(false);
    expect(canTransitionRun("succeeded", "queued")).toBe(false);
    expect(() => assertRunTransition("failed", "executing")).toThrow(
      "Illegal run transition",
    );
  });

  it("runtime-validates transitions", () => {
    const input = {
      runId: "00000000-0000-4000-8000-000000000002",
      from: "planning",
      to: "executing",
    };
    expect(RunTransitionSchema.safeParse(input).success).toBe(false);
    expect(
      RunTransitionSchema.safeParse({ ...input, to: "awaiting_plan_approval" })
        .success,
    ).toBe(true);
  });

  it("identifies only terminal states", () => {
    expect(isTerminalRunState("succeeded")).toBe(true);
    expect(isTerminalRunState("failed")).toBe(true);
    expect(isTerminalRunState("stopped")).toBe(true);
    expect(isTerminalRunState("stopping")).toBe(false);
  });
});
