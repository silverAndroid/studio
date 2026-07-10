import { RUN_STATES } from "@forge/contracts";
import { sql } from "drizzle-orm";
import {
  bigint,
  boolean,
  customType,
  index,
  integer,
  jsonb,
  numeric,
  pgEnum,
  pgTable,
  primaryKey,
  text,
  timestamp,
  unique,
  uniqueIndex,
  uuid,
} from "drizzle-orm/pg-core";

const bytea = customType<{ data: Uint8Array; driverData: Buffer }>({
  dataType: () => "bytea",
  toDriver: (value) => Buffer.from(value),
  fromDriver: (value) => new Uint8Array(value),
});

const timestamps = {
  createdAt: timestamp("created_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
  updatedAt: timestamp("updated_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
};

export const runStateEnum = pgEnum("run_state", RUN_STATES);
export const issueKindEnum = pgEnum("issue_kind", [
  "new_repository",
  "existing_repository",
]);
export const stackEnum = pgEnum("stack", [
  "tanstack_start",
  "android",
  "ios",
  "kmp",
  "ktor",
  "cloudflare_workers",
]);
export const promptKindEnum = pgEnum("prompt_kind", [
  "choice",
  "multi_choice",
  "text",
]);
export const promptStatusEnum = pgEnum("prompt_status", [
  "pending",
  "answered",
  "expired",
  "cancelled",
]);
export const planStatusEnum = pgEnum("plan_status", [
  "draft",
  "pending",
  "approved",
  "rejected",
  "superseded",
  "cancelled",
]);
export const decisionEnum = pgEnum("decision", [
  "approve",
  "reject",
  "revise",
  "cancel",
]);
export const approvalStatusEnum = pgEnum("approval_status", [
  "pending",
  "approved",
  "rejected",
  "consumed",
  "expired",
]);
export const runnerStatusEnum = pgEnum("runner_status", [
  "online",
  "offline",
  "busy",
  "draining",
]);
export const jobStatusEnum = pgEnum("job_status", [
  "queued",
  "assigned",
  "running",
  "succeeded",
  "failed",
  "cancelled",
  "lost",
]);
export const previewStatusEnum = pgEnum("preview_status", [
  "starting",
  "ready",
  "stopping",
  "stopped",
  "failed",
]);
export const notificationStatusEnum = pgEnum("notification_status", [
  "pending",
  "delivering",
  "delivered",
  "failed",
  "cancelled",
]);
export const providerOperationStatusEnum = pgEnum("provider_operation_status", [
  "pending",
  "running",
  "succeeded",
  "failed",
  "uncertain",
]);

export const workflowVersions = pgTable("workflow_versions", {
  id: uuid().primaryKey().defaultRandom(),
  version: integer().notNull(),
  source: text().notNull(),
  hash: text().notNull(),
  valid: boolean().notNull(),
  diagnostics: jsonb().notNull().default([]),
  config: jsonb(),
  createdAt: timestamp("created_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
});

export const issues = pgTable(
  "issues",
  {
    id: uuid().primaryKey().defaultRandom(),
    provider: text().notNull(),
    externalId: text("external_id").notNull(),
    identifier: text().notNull(),
    title: text().notNull(),
    description: text().notNull().default(""),
    kind: issueKindEnum().notNull(),
    stackOverride: stackEnum("stack_override"),
    repository: jsonb(),
    labels: jsonb().notNull().default([]),
    blockedBy: jsonb("blocked_by").notNull().default([]),
    state: text().notNull(),
    url: text().notNull(),
    providerUpdatedAt: timestamp("provider_updated_at", {
      withTimezone: true,
    }).notNull(),
    ...timestamps,
  },
  (table) => [
    unique().on(table.provider, table.externalId),
    index("issues_dashboard_idx").on(table.state, table.updatedAt),
  ],
);

export const workspaces = pgTable("workspaces", {
  id: uuid().primaryKey().defaultRandom(),
  issueId: uuid("issue_id")
    .notNull()
    .references(() => issues.id),
  path: text().notNull().unique(),
  status: text().notNull(),
  repositoryProvider: text("repository_provider"),
  repositoryOwner: text("repository_owner"),
  repositoryName: text("repository_name"),
  baseRef: text("base_ref"),
  jjChangeId: text("jj_change_id"),
  revision: text(),
  contentHash: text("content_hash"),
  archivedAt: timestamp("archived_at", { withTimezone: true }),
  deletedAt: timestamp("deleted_at", { withTimezone: true }),
  ...timestamps,
});

export const runs = pgTable(
  "runs",
  {
    id: uuid().primaryKey().defaultRandom(),
    issueId: uuid("issue_id")
      .notNull()
      .references(() => issues.id),
    workspaceId: uuid("workspace_id").references(() => workspaces.id),
    workflowVersionId: uuid("workflow_version_id").references(
      () => workflowVersions.id,
    ),
    state: runStateEnum().notNull().default("queued"),
    selectedStack: stackEnum("selected_stack"),
    lastEventSequence: bigint("last_event_sequence", { mode: "number" })
      .notNull()
      .default(0),
    retryCount: integer("retry_count").notNull().default(0),
    retryAt: timestamp("retry_at", { withTimezone: true }),
    retryFromState: runStateEnum("retry_from_state"),
    recoveryState: jsonb("recovery_state").notNull().default({}),
    waitReason: text("wait_reason"),
    claimToken: uuid("claim_token").unique(),
    claimedBy: text("claimed_by"),
    claimedAt: timestamp("claimed_at", { withTimezone: true }),
    claimExpiresAt: timestamp("claim_expires_at", { withTimezone: true }),
    startedAt: timestamp("started_at", { withTimezone: true }),
    finishedAt: timestamp("finished_at", { withTimezone: true }),
    failureCode: text("failure_code"),
    failureDetail: text("failure_detail"),
    ...timestamps,
  },
  (table) => [
    index("runs_dashboard_idx").on(table.state, table.updatedAt),
    uniqueIndex("runs_one_active_per_issue_idx")
      .on(table.issueId)
      .where(sql`state NOT IN ('succeeded', 'failed', 'stopped')`),
  ],
);

export const attempts = pgTable(
  "attempts",
  {
    id: uuid().primaryKey().defaultRandom(),
    runId: uuid("run_id")
      .notNull()
      .references(() => runs.id, { onDelete: "cascade" }),
    number: integer().notNull(),
    state: runStateEnum().notNull(),
    resumeCheckpoint: jsonb("resume_checkpoint").notNull().default({}),
    retryReason: text("retry_reason"),
    startedAt: timestamp("started_at", { withTimezone: true })
      .notNull()
      .defaultNow(),
    finishedAt: timestamp("finished_at", { withTimezone: true }),
  },
  (table) => [unique().on(table.runId, table.number)],
);

export const sessions = pgTable("sessions", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id")
    .notNull()
    .references(() => runs.id, { onDelete: "cascade" }),
  attemptId: uuid("attempt_id").references(() => attempts.id, {
    onDelete: "set null",
  }),
  kind: text().notNull(),
  provider: text(),
  model: text(),
  externalId: text("external_id"),
  resumeTokenCiphertext: bytea("resume_token_ciphertext"),
  resumeTokenNonce: bytea("resume_token_nonce"),
  resumeTokenKeyId: text("resume_token_key_id"),
  state: jsonb().notNull().default({}),
  startedAt: timestamp("started_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
  endedAt: timestamp("ended_at", { withTimezone: true }),
});

export const events = pgTable(
  "events",
  {
    id: uuid().primaryKey().defaultRandom(),
    runId: uuid("run_id")
      .notNull()
      .references(() => runs.id, { onDelete: "cascade" }),
    sequence: bigint({ mode: "number" }).notNull(),
    type: text().notNull(),
    occurredAt: timestamp("occurred_at", { withTimezone: true })
      .notNull()
      .defaultNow(),
    producer: text().notNull(),
    schemaVersion: integer("schema_version").notNull().default(1),
    payload: jsonb().notNull(),
  },
  (table) => [
    unique().on(table.runId, table.sequence),
    index("events_replay_idx").on(table.runId, table.sequence),
  ],
);

export const messages = pgTable("messages", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id")
    .notNull()
    .references(() => runs.id, { onDelete: "cascade" }),
  sessionId: uuid("session_id").references(() => sessions.id, {
    onDelete: "set null",
  }),
  eventId: uuid("event_id").references(() => events.id, {
    onDelete: "set null",
  }),
  role: text().notNull(),
  kind: text().notNull().default("message"),
  content: jsonb().notNull(),
  providerMessageId: text("provider_message_id"),
  inputTokens: integer("input_tokens"),
  outputTokens: integer("output_tokens"),
  costUsd: numeric("cost_usd", { precision: 18, scale: 8 }),
  createdAt: timestamp("created_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
});

export const prompts = pgTable("prompts", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id")
    .notNull()
    .references(() => runs.id, { onDelete: "cascade" }),
  sessionId: uuid("session_id").references(() => sessions.id, {
    onDelete: "set null",
  }),
  kind: promptKindEnum().notNull(),
  question: text().notNull(),
  status: promptStatusEnum().notNull().default("pending"),
  allowFreeText: boolean("allow_free_text").notNull().default(false),
  expiresAt: timestamp("expires_at", { withTimezone: true }),
  answeredAt: timestamp("answered_at", { withTimezone: true }),
  cancelledAt: timestamp("cancelled_at", { withTimezone: true }),
  createdAt: timestamp("created_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
});

export const promptOptions = pgTable(
  "prompt_options",
  {
    promptId: uuid("prompt_id")
      .notNull()
      .references(() => prompts.id, { onDelete: "cascade" }),
    id: text().notNull(),
    position: integer().notNull(),
    label: text().notNull(),
    description: text(),
  },
  (table) => [primaryKey({ columns: [table.promptId, table.id] })],
);

export const promptResponses = pgTable("prompt_responses", {
  id: uuid().primaryKey().defaultRandom(),
  promptId: uuid("prompt_id")
    .notNull()
    .unique()
    .references(() => prompts.id, { onDelete: "cascade" }),
  idempotencyKey: uuid("idempotency_key").notNull().unique(),
  actor: text().notNull(),
  source: text().notNull(),
  optionIds: jsonb("option_ids").notNull().default([]),
  text: text(),
  createdAt: timestamp("created_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
});

export const plans = pgTable("plans", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id")
    .notNull()
    .references(() => runs.id, { onDelete: "cascade" }),
  version: integer().notNull(),
  status: planStatusEnum().notNull(),
  productBrief: text("product_brief").notNull(),
  selectedStack: stackEnum("selected_stack").notNull(),
  steps: jsonb().notNull(),
  createdAt: timestamp("created_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
});

export const planDecisions = pgTable("plan_decisions", {
  id: uuid().primaryKey().defaultRandom(),
  planId: uuid("plan_id")
    .notNull()
    .references(() => plans.id, { onDelete: "cascade" }),
  decision: decisionEnum().notNull(),
  reason: text(),
  actor: text().notNull(),
  idempotencyKey: uuid("idempotency_key").notNull().unique(),
  createdAt: timestamp("created_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
});

export const commandApprovals = pgTable("command_approvals", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id")
    .notNull()
    .references(() => runs.id, { onDelete: "cascade" }),
  command: jsonb().notNull(),
  commandFingerprint: text("command_fingerprint").notNull(),
  status: approvalStatusEnum().notNull().default("pending"),
  reason: text(),
  decisionIdempotencyKey: uuid("decision_idempotency_key").unique(),
  decidedBy: text("decided_by"),
  decidedAt: timestamp("decided_at", { withTimezone: true }),
  consumedAt: timestamp("consumed_at", { withTimezone: true }),
  expiresAt: timestamp("expires_at", { withTimezone: true }),
  createdAt: timestamp("created_at", { withTimezone: true })
    .notNull()
    .defaultNow(),
});

export const runners = pgTable("runners", {
  id: uuid().primaryKey().defaultRandom(),
  name: text().notNull(),
  status: runnerStatusEnum().notNull(),
  platform: text().notNull(),
  architecture: text().notNull(),
  maxConcurrency: integer("max_concurrency").notNull(),
  protocolVersion: integer("protocol_version").notNull(),
  connectionId: uuid("connection_id").unique(),
  recoveryState: jsonb("recovery_state").notNull().default({}),
  lastHeartbeatAt: timestamp("last_heartbeat_at", {
    withTimezone: true,
  }).notNull(),
  ...timestamps,
});

export const runnerCapabilities = pgTable(
  "runner_capabilities",
  {
    runnerId: uuid("runner_id")
      .notNull()
      .references(() => runners.id, { onDelete: "cascade" }),
    name: text().notNull(),
    version: text(),
    attributes: jsonb().notNull().default({}),
    observedAt: timestamp("observed_at", { withTimezone: true })
      .notNull()
      .defaultNow(),
  },
  (table) => [primaryKey({ columns: [table.runnerId, table.name] })],
);

export const runnerJobs = pgTable("runner_jobs", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id")
    .notNull()
    .references(() => runs.id, { onDelete: "cascade" }),
  runnerId: uuid("runner_id").references(() => runners.id, {
    onDelete: "set null",
  }),
  status: jobStatusEnum().notNull().default("queued"),
  requiredCapabilities: jsonb("required_capabilities").notNull().default([]),
  payload: jsonb().notNull(),
  idempotencyKey: uuid("idempotency_key").notNull().unique(),
  claimToken: uuid("claim_token").unique(),
  claimExpiresAt: timestamp("claim_expires_at", { withTimezone: true }),
  offeredAt: timestamp("offered_at", { withTimezone: true }),
  startedAt: timestamp("started_at", { withTimezone: true }),
  finishedAt: timestamp("finished_at", { withTimezone: true }),
  resultKey: uuid("result_key").unique(),
  result: jsonb(),
  error: text(),
  recoveryState: jsonb("recovery_state").notNull().default({}),
  ...timestamps,
});

export const previews = pgTable("previews", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id")
    .notNull()
    .references(() => runs.id, { onDelete: "cascade" }),
  runnerId: uuid("runner_id")
    .notNull()
    .references(() => runners.id),
  jobId: uuid("job_id").references(() => runnerJobs.id, {
    onDelete: "set null",
  }),
  status: previewStatusEnum().notNull(),
  path: text().notNull(),
  upstreamPort: integer("upstream_port").notNull(),
  processState: jsonb("process_state").notNull().default({}),
  ...timestamps,
  expiresAt: timestamp("expires_at", { withTimezone: true }),
});

export const notifications = pgTable("notifications", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id").references(() => runs.id, { onDelete: "cascade" }),
  channel: text().notNull(),
  kind: text().notNull(),
  recipient: text().notNull(),
  payload: jsonb().notNull(),
  status: notificationStatusEnum().notNull().default("pending"),
  idempotencyKey: uuid("idempotency_key").notNull().unique(),
  attempts: integer().notNull().default(0),
  nextAttemptAt: timestamp("next_attempt_at", { withTimezone: true }),
  lastError: text("last_error"),
  externalId: text("external_id"),
  deliveredAt: timestamp("delivered_at", { withTimezone: true }),
  ...timestamps,
});

export const remotes = pgTable("remotes", {
  id: uuid().primaryKey().defaultRandom(),
  workspaceId: uuid("workspace_id")
    .notNull()
    .references(() => workspaces.id, { onDelete: "cascade" }),
  provider: text().notNull(),
  owner: text().notNull(),
  name: text().notNull(),
  cloneUrl: text("clone_url").notNull(),
  externalId: text("external_id"),
  defaultBranch: text("default_branch"),
  visibility: text().notNull(),
  state: jsonb().notNull().default({}),
  ...timestamps,
});

export const providerOperations = pgTable("provider_operations", {
  id: uuid().primaryKey().defaultRandom(),
  runId: uuid("run_id").references(() => runs.id, { onDelete: "cascade" }),
  provider: text().notNull(),
  operation: text().notNull(),
  idempotencyKey: uuid("idempotency_key").notNull(),
  externalId: text("external_id"),
  status: providerOperationStatusEnum().notNull().default("pending"),
  request: jsonb().notNull(),
  response: jsonb(),
  error: text(),
  attempts: integer().notNull().default(0),
  nextAttemptAt: timestamp("next_attempt_at", { withTimezone: true }),
  reconciliationAfter: timestamp("reconciliation_after", {
    withTimezone: true,
  }),
  startedAt: timestamp("started_at", { withTimezone: true }),
  completedAt: timestamp("completed_at", { withTimezone: true }),
  ...timestamps,
});
