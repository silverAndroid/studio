import { z } from "zod";
import { TimestampSchema } from "./common.js";
import {
  ApprovalIdSchema,
  EventIdSchema,
  JobIdSchema,
  PlanIdSchema,
  PreviewIdSchema,
  PromptIdSchema,
  RunIdSchema,
  RunnerIdSchema,
} from "./ids.js";
import { canTransitionRun, RunStateSchema } from "./run-state.js";

export const MAX_EVENT_SEQUENCE = Number.MAX_SAFE_INTEGER;
export const EventSequenceSchema = z
  .number()
  .int()
  .positive()
  .max(MAX_EVENT_SEQUENCE);

export const EventTypeSchema = z.enum([
  "run.state_changed",
  "message.created",
  "summary.updated",
  "prompt.created",
  "prompt.answered",
  "plan.created",
  "plan.decided",
  "command.approval_requested",
  "command.approval_decided",
  "tool.started",
  "tool.completed",
  "usage.recorded",
  "runner.job_updated",
  "preview.updated",
  "log.appended",
]);

export const RunStateChangedPayloadSchema = z
  .object({
    from: RunStateSchema,
    to: RunStateSchema,
    reason: z.string().optional(),
  })
  .strict()
  .refine(({ from, to }) => canTransitionRun(from, to), {
    message: "Illegal run transition",
    path: ["to"],
  });
export const MessageCreatedPayloadSchema = z
  .object({
    messageId: z.uuid(),
    role: z.enum(["user", "assistant", "tool", "system"]),
    content: z.string(),
  })
  .strict();
export const SummaryUpdatedPayloadSchema = z
  .object({ content: z.string().min(1) })
  .strict();
export const PromptCreatedPayloadSchema = z
  .object({
    promptId: PromptIdSchema,
    kind: z.enum(["choice", "multi_choice", "text"]),
    question: z.string().min(1),
  })
  .strict();
export const PromptAnsweredPayloadSchema = z
  .object({
    promptId: PromptIdSchema,
    source: z.enum(["forge", "discord"]),
    actor: z.string().min(1),
  })
  .strict();
export const PlanCreatedPayloadSchema = z
  .object({ planId: PlanIdSchema, version: z.number().int().positive() })
  .strict();
export const PlanDecidedPayloadSchema = z
  .object({
    planId: PlanIdSchema,
    decision: z.enum(["approve", "reject", "revise", "cancel"]),
    actor: z.string().min(1),
  })
  .strict();
export const CommandApprovalRequestedPayloadSchema = z
  .object({
    approvalId: ApprovalIdSchema,
    executable: z.string().min(1),
    reason: z.string().min(1),
  })
  .strict();
export const CommandApprovalDecidedPayloadSchema = z
  .object({
    approvalId: ApprovalIdSchema,
    decision: z.enum(["approve", "reject"]),
    actor: z.string().min(1),
  })
  .strict();
export const ToolStartedPayloadSchema = z
  .object({ requestId: z.uuid(), name: z.string().min(1) })
  .strict();
export const ToolCompletedPayloadSchema = z
  .object({
    requestId: z.uuid(),
    name: z.string().min(1),
    ok: z.boolean(),
    error: z.string().optional(),
  })
  .strict();
export const UsagePayloadSchema = z
  .object({
    provider: z.string().min(1),
    model: z.string().min(1),
    inputTokens: z.number().int().nonnegative(),
    outputTokens: z.number().int().nonnegative(),
    costUsd: z.number().nonnegative(),
  })
  .strict();
export const RunnerJobUpdatedPayloadSchema = z
  .object({
    jobId: JobIdSchema,
    status: z.enum([
      "queued",
      "assigned",
      "running",
      "succeeded",
      "failed",
      "cancelled",
      "lost",
    ]),
    runnerId: RunnerIdSchema.nullable(),
  })
  .strict();
export const PreviewUpdatedPayloadSchema = z
  .object({
    previewId: PreviewIdSchema,
    status: z.enum(["starting", "ready", "stopping", "stopped", "failed"]),
    path: z.string().startsWith("/").optional(),
  })
  .strict();
export const LogAppendedPayloadSchema = z
  .object({
    stream: z.enum(["stdout", "stderr", "system"]),
    content: z.string(),
    redacted: z.boolean(),
  })
  .strict();

const EventEnvelopeBaseSchema = z.object({
  id: EventIdSchema,
  runId: RunIdSchema,
  sequence: EventSequenceSchema,
  occurredAt: TimestampSchema,
  producer: z.string().min(1),
  schemaVersion: z.literal(1),
});

export const EventEnvelopeSchema = z.discriminatedUnion("type", [
  EventEnvelopeBaseSchema.extend({
    type: z.literal("run.state_changed"),
    payload: RunStateChangedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("message.created"),
    payload: MessageCreatedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("summary.updated"),
    payload: SummaryUpdatedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("prompt.created"),
    payload: PromptCreatedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("prompt.answered"),
    payload: PromptAnsweredPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("plan.created"),
    payload: PlanCreatedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("plan.decided"),
    payload: PlanDecidedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("command.approval_requested"),
    payload: CommandApprovalRequestedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("command.approval_decided"),
    payload: CommandApprovalDecidedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("tool.started"),
    payload: ToolStartedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("tool.completed"),
    payload: ToolCompletedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("usage.recorded"),
    payload: UsagePayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("runner.job_updated"),
    payload: RunnerJobUpdatedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("preview.updated"),
    payload: PreviewUpdatedPayloadSchema,
  }).strict(),
  EventEnvelopeBaseSchema.extend({
    type: z.literal("log.appended"),
    payload: LogAppendedPayloadSchema,
  }).strict(),
]);
export type EventEnvelope = z.infer<typeof EventEnvelopeSchema>;

export const LastEventIdSchema = z
  .string()
  .regex(/^\d+$/)
  .transform(Number)
  .pipe(z.number().int().nonnegative().max(MAX_EVENT_SEQUENCE));

export const parseLastEventId = (value: string | null | undefined): number =>
  value == null || value === "" ? 0 : LastEventIdSchema.parse(value);

export const selectReplayEvents = (
  events: readonly EventEnvelope[],
  lastEventId?: string | null,
): EventEnvelope[] => {
  const after = parseLastEventId(lastEventId);
  const bySequence = new Map<number, EventEnvelope>();
  let runId: string | undefined;
  for (const event of events) {
    const parsed = EventEnvelopeSchema.parse(event);
    runId ??= parsed.runId;
    if (parsed.runId !== runId)
      throw new Error("Replay input must contain events from exactly one run");
    if (parsed.sequence > after) bySequence.set(parsed.sequence, parsed);
  }
  return [...bySequence.values()].sort(
    (left, right) => left.sequence - right.sequence,
  );
};

export const assertMonotonicRunEvents = (
  events: readonly EventEnvelope[],
): void => {
  const sequences = new Map<string, number>();
  for (const event of events) {
    const parsed = EventEnvelopeSchema.parse(event);
    const previous = sequences.get(parsed.runId) ?? 0;
    if (parsed.sequence <= previous)
      throw new Error(`Non-monotonic event sequence for run ${parsed.runId}`);
    sequences.set(parsed.runId, parsed.sequence);
  }
};

export const toSseEvent = (
  event: EventEnvelope,
): { id: string; event: string; data: string } => {
  const parsed = EventEnvelopeSchema.parse(event);
  return {
    id: String(parsed.sequence),
    event: parsed.type,
    data: JSON.stringify(parsed),
  };
};
