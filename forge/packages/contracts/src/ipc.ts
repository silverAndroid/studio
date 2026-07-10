import { z } from "zod";
import { CommandRequestSchema, PlanSchema, PromptSchema } from "./api.js";
import { JsonValueSchema, TimestampSchema } from "./common.js";
import { CommandIdSchema, RunIdSchema, SessionIdSchema } from "./ids.js";

const IpcBaseSchema = z.object({
  protocolVersion: z.literal(1),
  messageId: z.uuid(),
  runId: RunIdSchema,
  sentAt: TimestampSchema,
});

export const ParentToChildIpcSchema = z.discriminatedUnion("type", [
  IpcBaseSchema.extend({
    type: z.literal("session.start"),
    sessionId: SessionIdSchema,
    systemPrompt: z.string().min(1),
    input: z.string().min(1),
    resume: z.boolean(),
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("session.answer"),
    promptId: z.uuid(),
    optionIds: z.array(z.string()),
    text: z.string().optional(),
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("tool.result"),
    requestId: z.uuid(),
    ok: z.boolean(),
    result: JsonValueSchema.optional(),
    error: z.string().optional(),
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("session.cancel"),
    reason: z.string().min(1),
  }).strict(),
  IpcBaseSchema.extend({ type: z.literal("session.shutdown") }).strict(),
]);

export const ChildToParentIpcSchema = z.discriminatedUnion("type", [
  IpcBaseSchema.extend({
    type: z.literal("session.ready"),
    sessionId: SessionIdSchema,
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("session.message"),
    role: z.enum(["assistant", "tool"]),
    content: z.string(),
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("session.summary"),
    content: z.string(),
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("session.prompt"),
    prompt: PromptSchema,
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("session.plan"),
    plan: PlanSchema,
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("tool.request"),
    requestId: z.uuid(),
    name: z.string().min(1),
    input: JsonValueSchema,
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("command.request"),
    commandId: CommandIdSchema,
    command: CommandRequestSchema,
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("usage"),
    provider: z.string().min(1),
    model: z.string().min(1),
    inputTokens: z.number().int().nonnegative(),
    outputTokens: z.number().int().nonnegative(),
    costUsd: z.number().nonnegative(),
  }).strict(),
  IpcBaseSchema.extend({
    type: z.literal("session.completed"),
    outcome: z.enum(["completed", "cancelled", "failed"]),
    error: z.string().optional(),
  }).strict(),
]);

export type ParentToChildIpc = z.infer<typeof ParentToChildIpcSchema>;
export type ChildToParentIpc = z.infer<typeof ChildToParentIpcSchema>;
