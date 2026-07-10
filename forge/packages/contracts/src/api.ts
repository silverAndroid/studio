import { z } from "zod";
import {
  createPageSchema,
  JsonValueSchema,
  NonEmptyStringSchema,
  RelativePathSchema,
  Sha256Schema,
  TimestampSchema,
} from "./common.js";
import {
  ApprovalIdSchema,
  IssueIdSchema,
  JobIdSchema,
  PlanIdSchema,
  PreviewIdSchema,
  PromptIdSchema,
  RunIdSchema,
  RunnerIdSchema,
  WorkflowVersionIdSchema,
  WorkspaceIdSchema,
} from "./ids.js";
import { RunStateSchema } from "./run-state.js";

export const IssueKindSchema = z.enum([
  "new_repository",
  "existing_repository",
]);
export const GitProviderSchema = z.enum(["github", "gitea"]);
export const StackSchema = z.enum([
  "tanstack_start",
  "android",
  "ios",
  "kmp",
  "ktor",
  "cloudflare_workers",
]);
export const ControlActionSchema = z.enum([
  "start",
  "stop",
  "retry",
  "delete_workspace",
]);
export const DecisionSchema = z.enum(["approve", "reject", "revise", "cancel"]);
export const RunnerStatusSchema = z.enum([
  "online",
  "offline",
  "busy",
  "draining",
]);
export const JobStatusSchema = z.enum([
  "queued",
  "assigned",
  "running",
  "succeeded",
  "failed",
  "cancelled",
  "lost",
]);
export const PreviewStatusSchema = z.enum([
  "starting",
  "ready",
  "stopping",
  "stopped",
  "failed",
]);

export const RepositoryRefSchema = z
  .object({
    provider: GitProviderSchema,
    owner: NonEmptyStringSchema,
    name: NonEmptyStringSchema,
    cloneUrl: z.url(),
    baseRef: NonEmptyStringSchema.optional(),
  })
  .strict();

export const IssueSchema = z
  .object({
    id: IssueIdSchema,
    externalId: NonEmptyStringSchema,
    identifier: NonEmptyStringSchema,
    title: NonEmptyStringSchema,
    description: z.string(),
    kind: IssueKindSchema,
    stackOverride: StackSchema.optional(),
    repository: RepositoryRefSchema.optional(),
    labels: z.array(z.string()),
    blockedBy: z.array(IssueIdSchema),
    state: NonEmptyStringSchema,
    url: z.url(),
    createdAt: TimestampSchema,
    updatedAt: TimestampSchema,
  })
  .strict()
  .refine(
    (issue) =>
      issue.kind !== "existing_repository" || issue.repository !== undefined,
    {
      message: "Existing repository issues require repository details",
      path: ["repository"],
    },
  );
export const IssuePageSchema = createPageSchema(IssueSchema);

export const RunSchema = z
  .object({
    id: RunIdSchema,
    issueId: IssueIdSchema,
    workspaceId: WorkspaceIdSchema.nullable(),
    state: RunStateSchema,
    attempt: z.number().int().positive(),
    selectedStack: StackSchema.nullable(),
    startedAt: TimestampSchema.nullable(),
    finishedAt: TimestampSchema.nullable(),
    retryAt: TimestampSchema.nullable(),
    failureCode: z.string().nullable(),
    createdAt: TimestampSchema,
    updatedAt: TimestampSchema,
  })
  .strict();
export const RunPageSchema = createPageSchema(RunSchema);

export const RunControlRequestSchema = z
  .object({
    action: ControlActionSchema,
    expectedState: RunStateSchema.optional(),
    idempotencyKey: z.uuid(),
  })
  .strict();
export const RunControlResponseSchema = z
  .object({ run: RunSchema, accepted: z.boolean() })
  .strict();

export const PromptOptionSchema = z
  .object({
    id: z.string().min(1),
    label: NonEmptyStringSchema,
    description: z.string().optional(),
  })
  .strict();
export const PromptSchema = z
  .object({
    id: PromptIdSchema,
    runId: RunIdSchema,
    kind: z.enum(["choice", "multi_choice", "text"]),
    question: NonEmptyStringSchema,
    options: z.array(PromptOptionSchema).max(25),
    status: z.enum(["pending", "answered", "expired", "cancelled"]),
    allowFreeText: z.boolean(),
    createdAt: TimestampSchema,
    answeredAt: TimestampSchema.nullable(),
  })
  .strict()
  .superRefine((prompt, context) => {
    if (prompt.kind !== "text" && prompt.options.length === 0)
      context.addIssue({
        code: "custom",
        message: "Choice prompts require options",
        path: ["options"],
      });
    if (prompt.kind === "text" && prompt.options.length > 0)
      context.addIssue({
        code: "custom",
        message: "Text prompts cannot have options",
        path: ["options"],
      });
  });
export const PromptAnswerSchema = z
  .object({
    optionIds: z.array(z.string().min(1)).max(25),
    text: z.string().trim().min(1).max(20_000).optional(),
    idempotencyKey: z.uuid(),
  })
  .strict()
  .refine(
    (answer) => answer.optionIds.length > 0 || answer.text !== undefined,
    "An answer is required",
  );

export const PlanStepSchema = z
  .object({
    id: z.string().min(1),
    title: NonEmptyStringSchema,
    description: NonEmptyStringSchema,
    dependsOn: z.array(z.string().min(1)),
  })
  .strict();
export const PlanSchema = z
  .object({
    id: PlanIdSchema,
    runId: RunIdSchema,
    version: z.number().int().positive(),
    status: z.enum([
      "draft",
      "pending",
      "approved",
      "rejected",
      "superseded",
      "cancelled",
    ]),
    productBrief: NonEmptyStringSchema,
    selectedStack: StackSchema,
    steps: z.array(PlanStepSchema).min(1),
    createdAt: TimestampSchema,
  })
  .strict();
export const PlanDecisionRequestSchema = z
  .object({
    decision: DecisionSchema,
    reason: z.string().trim().min(1).max(10_000).optional(),
    expectedVersion: z.number().int().positive(),
    idempotencyKey: z.uuid(),
  })
  .strict();
export const PlanDecisionSchema = z
  .object({
    id: ApprovalIdSchema,
    planId: PlanIdSchema,
    decision: DecisionSchema,
    reason: z.string().nullable(),
    actor: NonEmptyStringSchema,
    createdAt: TimestampSchema,
  })
  .strict();

export const CommandRequestSchema = z
  .object({
    executable: NonEmptyStringSchema,
    args: z.array(z.string().max(4096)).max(256),
    cwd: RelativePathSchema,
    envKeys: z.array(z.string().regex(/^[A-Z_][A-Z0-9_]*$/)),
    reason: NonEmptyStringSchema,
  })
  .strict();
export const CommandApprovalSchema = z
  .object({
    id: ApprovalIdSchema,
    runId: RunIdSchema,
    command: CommandRequestSchema,
    status: z.enum(["pending", "approved", "rejected", "consumed", "expired"]),
    decidedBy: z.string().nullable(),
    decidedAt: TimestampSchema.nullable(),
    createdAt: TimestampSchema,
  })
  .strict();
export const CommandApprovalDecisionSchema = z
  .object({
    decision: z.enum(["approve", "reject"]),
    reason: z.string().max(10_000).optional(),
    idempotencyKey: z.uuid(),
  })
  .strict();

export const FileEntrySchema = z
  .object({
    path: RelativePathSchema,
    kind: z.enum(["file", "directory", "symlink"]),
    size: z.number().int().nonnegative(),
    sha256: Sha256Schema.nullable(),
  })
  .strict();
export const FileContentSchema = z
  .object({
    path: RelativePathSchema,
    encoding: z.enum(["utf8", "base64"]),
    content: z.string(),
    sha256: Sha256Schema,
    truncated: z.boolean(),
  })
  .strict();
export const DiffFileSchema = z
  .object({
    path: RelativePathSchema,
    previousPath: RelativePathSchema.optional(),
    status: z.enum(["added", "modified", "deleted", "renamed"]),
    patch: z.string(),
    additions: z.number().int().nonnegative(),
    deletions: z.number().int().nonnegative(),
    truncated: z.boolean(),
  })
  .strict();
export const WorkspaceDiffSchema = z
  .object({
    workspaceId: WorkspaceIdSchema,
    revision: NonEmptyStringSchema,
    files: z.array(DiffFileSchema),
  })
  .strict();

export const SetupOperationSchema = z
  .object({
    kind: z.enum(["create_field", "update_field", "create_option"]),
    resource: NonEmptyStringSchema,
    before: JsonValueSchema.optional(),
    after: JsonValueSchema,
  })
  .strict();
export const SetupPreviewSchema = z
  .object({
    operations: z.array(SetupOperationSchema),
    warnings: z.array(z.string()),
    fingerprint: Sha256Schema,
  })
  .strict();
export const SetupApplyRequestSchema = z
  .object({ fingerprint: Sha256Schema, idempotencyKey: z.uuid() })
  .strict();

export const RunnerCapabilitySchema = z
  .object({
    name: NonEmptyStringSchema,
    version: NonEmptyStringSchema.optional(),
    attributes: z.record(z.string(), z.string()).default({}),
  })
  .strict();
export const RunnerSchema = z
  .object({
    id: RunnerIdSchema,
    name: NonEmptyStringSchema,
    status: RunnerStatusSchema,
    platform: z.literal("darwin"),
    architecture: z.enum(["arm64", "x64"]),
    capabilities: z.array(RunnerCapabilitySchema),
    maxConcurrency: z.number().int().positive(),
    activeJobs: z.number().int().nonnegative(),
    lastHeartbeatAt: TimestampSchema,
  })
  .strict();
export const RunnerJobSchema = z
  .object({
    id: JobIdSchema,
    runId: RunIdSchema,
    runnerId: RunnerIdSchema.nullable(),
    status: JobStatusSchema,
    requiredCapabilities: z.array(NonEmptyStringSchema),
    createdAt: TimestampSchema,
    startedAt: TimestampSchema.nullable(),
    finishedAt: TimestampSchema.nullable(),
  })
  .strict();

export const PreviewSchema = z
  .object({
    id: PreviewIdSchema,
    runId: RunIdSchema,
    runnerId: RunnerIdSchema,
    status: PreviewStatusSchema,
    path: z.string().regex(/^\/[a-zA-Z0-9/_-]*$/),
    upstreamPort: z.number().int().min(1).max(65535),
    createdAt: TimestampSchema,
    expiresAt: TimestampSchema.nullable(),
  })
  .strict();
export const PreviewControlSchema = z
  .object({
    action: z.enum(["start", "stop", "refresh"]),
    idempotencyKey: z.uuid(),
  })
  .strict();

export const HistoryEntrySchema = z
  .object({
    run: RunSchema,
    issue: IssueSchema,
    durationMs: z.number().int().nonnegative().nullable(),
    retryCount: z.number().int().nonnegative(),
    totalTokens: z.number().int().nonnegative(),
    totalCostUsd: z.number().nonnegative(),
  })
  .strict();
export const HistoryPageSchema = createPageSchema(HistoryEntrySchema);
export const MetricsSchema = z
  .object({
    windowStart: TimestampSchema,
    windowEnd: TimestampSchema,
    runs: z.number().int().nonnegative(),
    succeeded: z.number().int().nonnegative(),
    failed: z.number().int().nonnegative(),
    averageDurationMs: z.number().nonnegative().nullable(),
    retries: z.number().int().nonnegative(),
    inputTokens: z.number().int().nonnegative(),
    outputTokens: z.number().int().nonnegative(),
    costUsd: z.number().nonnegative(),
    byProvider: z.record(
      z.string(),
      z
        .object({
          requests: z.number().int().nonnegative(),
          tokens: z.number().int().nonnegative(),
          costUsd: z.number().nonnegative(),
        })
        .strict(),
    ),
  })
  .strict();

export const WorkflowDocumentSchema = z
  .object({
    id: WorkflowVersionIdSchema,
    version: z.number().int().positive(),
    source: z.string(),
    hash: Sha256Schema,
    valid: z.boolean(),
    createdAt: TimestampSchema,
  })
  .strict();
export const WorkflowUpdateRequestSchema = z
  .object({ source: z.string().min(1), expectedHash: Sha256Schema })
  .strict();
