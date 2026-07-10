import { z } from "zod";
import { RunIdSchema } from "./ids.js";

export const RUN_STATES = [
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
] as const;

export const RunStateSchema = z.enum(RUN_STATES);
export type RunState = z.infer<typeof RunStateSchema>;

export const TERMINAL_RUN_STATES = [
  "succeeded",
  "failed",
  "stopped",
] as const satisfies readonly RunState[];

export const RUN_TRANSITIONS = {
  queued: ["preparing", "stopping", "failed"],
  preparing: [
    "brainstorming",
    "planning",
    "executing",
    "retry_wait",
    "failed",
    "stopping",
  ],
  brainstorming: [
    "awaiting_input",
    "planning",
    "retry_wait",
    "failed",
    "stopping",
  ],
  awaiting_input: ["brainstorming", "planning", "stopping", "failed"],
  planning: [
    "awaiting_input",
    "awaiting_plan_approval",
    "retry_wait",
    "failed",
    "stopping",
  ],
  awaiting_plan_approval: ["planning", "executing", "stopping", "failed"],
  executing: [
    "awaiting_input",
    "verifying",
    "retry_wait",
    "failed",
    "stopping",
  ],
  verifying: ["executing", "succeeded", "retry_wait", "failed", "stopping"],
  succeeded: [],
  failed: ["queued"],
  stopping: ["stopped", "failed"],
  stopped: ["queued"],
  retry_wait: [
    "preparing",
    "brainstorming",
    "planning",
    "executing",
    "verifying",
    "failed",
    "stopping",
  ],
} as const satisfies Record<RunState, readonly RunState[]>;

export const isTerminalRunState = (state: RunState): boolean =>
  (TERMINAL_RUN_STATES as readonly RunState[]).includes(state);

export const canTransitionRun = (from: RunState, to: RunState): boolean =>
  (RUN_TRANSITIONS[from] as readonly RunState[]).includes(to);

export const assertRunTransition = (from: RunState, to: RunState): void => {
  if (!canTransitionRun(from, to)) {
    throw new Error(`Illegal run transition: ${from} -> ${to}`);
  }
};

export const RunTransitionSchema = z
  .object({
    runId: RunIdSchema,
    from: RunStateSchema,
    to: RunStateSchema,
    reason: z.string().trim().min(1).max(2000).optional(),
  })
  .strict()
  .refine(({ from, to }) => canTransitionRun(from, to), {
    message: "Illegal run transition",
    path: ["to"],
  });
