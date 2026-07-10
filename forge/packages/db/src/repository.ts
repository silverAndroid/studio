import { randomUUID } from "node:crypto";
import type {
  EventEnvelope,
  IssueId,
  PromptId,
  RunId,
  RunState,
  WorkspaceId,
} from "@forge/contracts";
import {
  EventEnvelopeSchema,
  JsonValueSchema,
  RepositoryRefSchema,
  RunSchema,
  StackSchema,
} from "@forge/contracts";
import postgres, { type Sql, type TransactionSql } from "postgres";

declare const redactedJsonBrand: unique symbol;

export type RedactedJson = unknown & {
  readonly [redactedJsonBrand]: "redacted-non-secret-json";
};

export type Stack = ReturnType<typeof StackSchema.parse>;
export type RepositoryRef = ReturnType<typeof RepositoryRefSchema.parse>;

const sensitiveKey =
  /(authorization|cookie|credential|password|private.?key|secret|token)/i;

const assertRedacted = (value: unknown, key?: string): void => {
  if (key && sensitiveKey.test(key) && value !== "[REDACTED]") {
    throw new Error(`Sensitive JSON field ${key} must be redacted`);
  }
  if (Array.isArray(value)) {
    for (const item of value) assertRedacted(item);
    return;
  }
  if (value !== null && typeof value === "object") {
    for (const [childKey, child] of Object.entries(value)) {
      assertRedacted(child, childKey);
    }
  }
};

export const redactedJson = (value: unknown): RedactedJson => {
  const parsed = JsonValueSchema.parse(value);
  assertRedacted(parsed);
  return parsed as RedactedJson;
};

export interface EncryptedResumeToken {
  ciphertext: Uint8Array;
  nonce: Uint8Array;
  keyId: string;
}

export const encryptedResumeToken = (
  value: EncryptedResumeToken,
): EncryptedResumeToken => {
  if (value.ciphertext.byteLength < 16)
    throw new Error("Ciphertext is too short");
  if (value.nonce.byteLength < 12) throw new Error("Nonce is too short");
  if (value.keyId.trim().length === 0) throw new Error("Key ID is required");
  return value;
};

export interface NewIssue {
  id?: IssueId;
  provider: string;
  externalId: string;
  identifier: string;
  title: string;
  description: string;
  kind: "new_repository" | "existing_repository";
  stackOverride?: Stack;
  repository?: RepositoryRef;
  labels: string[];
  blockedBy: IssueId[];
  state: string;
  url: string;
  providerUpdatedAt: Date;
}

export interface StoredIssue extends NewIssue {
  id: IssueId;
  createdAt: Date;
  updatedAt: Date;
}

export interface StoredPage<T> {
  items: T[];
  nextCursor: string | null;
}

export interface NewRun {
  id?: RunId;
  issueId: IssueId;
  workspaceId?: WorkspaceId | null;
  state?: RunState;
  selectedStack?: Stack | null;
  waitReason?: string | null;
  retryAt?: Date | null;
  retryFromState?: RunState | null;
  recoveryState?: RedactedJson;
}

export interface StoredRun {
  id: RunId;
  issueId: IssueId;
  workspaceId: WorkspaceId | null;
  state: RunState;
  selectedStack: Stack | null;
  retryCount: number;
  retryAt: Date | null;
  retryFromState: RunState | null;
  recoveryState: RedactedJson;
  waitReason: string | null;
  startedAt: Date | null;
  finishedAt: Date | null;
  failureCode: string | null;
  createdAt: Date;
  updatedAt: Date;
}

export interface UpdateRunStateInput {
  id: RunId;
  expectedState: RunState;
  state: RunState;
  waitReason?: string | null;
  retryAt?: Date | null;
  retryFromState?: RunState | null;
  failureCode?: string | null;
}

export interface AppendEventInput {
  id?: EventEnvelope["id"];
  runId: RunId;
  type: EventEnvelope["type"];
  occurredAt?: Date;
  producer: string;
  schemaVersion?: 1;
  payload: EventEnvelope["payload"];
}

export interface PromptAnswerInput {
  id?: string;
  promptId: PromptId;
  idempotencyKey: string;
  actor: string;
  source: string;
  optionIds: string[];
  text?: string;
}

export interface StoredPromptAnswer {
  id: string;
  promptId: PromptId;
  idempotencyKey: string;
  actor: string;
  source: string;
  optionIds: string[];
  text: string | null;
  createdAt: Date;
}

export type FirstAnswerResult =
  | { won: true; answer: StoredPromptAnswer }
  | { won: false; answer: StoredPromptAnswer | null };

export interface ProviderOperationInput {
  id?: string;
  runId?: RunId | null;
  provider: string;
  operation: string;
  idempotencyKey: string;
  request: RedactedJson;
}

export interface StoredProviderOperation {
  id: string;
  runId: RunId | null;
  provider: string;
  operation: string;
  idempotencyKey: string;
  externalId: string | null;
  status: "pending" | "running" | "succeeded" | "failed" | "uncertain";
  request: RedactedJson;
  response: RedactedJson | null;
  attempts: number;
  createdAt: Date;
  updatedAt: Date;
}

export interface IdempotentProviderOperation {
  created: boolean;
  operation: StoredProviderOperation;
}

export interface ForgeTransaction {
  createIssue(input: NewIssue): Promise<StoredIssue>;
  getIssue(id: IssueId): Promise<StoredIssue | null>;
  listIssues(
    cursor?: IssueId,
    limit?: number,
  ): Promise<StoredPage<StoredIssue>>;
  createRun(input: NewRun): Promise<StoredRun>;
  getRun(id: RunId): Promise<StoredRun | null>;
  listRuns(cursor?: RunId, limit?: number): Promise<StoredPage<StoredRun>>;
  updateRunState(input: UpdateRunStateInput): Promise<StoredRun | null>;
  appendEvent(input: AppendEventInput): Promise<EventEnvelope>;
  replayEvents(runId: RunId, afterSequence?: number): Promise<EventEnvelope[]>;
  answerPrompt(input: PromptAnswerInput): Promise<FirstAnswerResult>;
  beginProviderOperation(
    input: ProviderOperationInput,
  ): Promise<IdempotentProviderOperation>;
  completeProviderOperation(
    id: string,
    externalId: string,
    response: RedactedJson,
  ): Promise<StoredProviderOperation>;
}

export interface ForgeRepository extends ForgeTransaction {
  transaction<T>(
    work: (transaction: ForgeTransaction) => Promise<T>,
  ): Promise<T>;
  close(): Promise<void>;
}

type QuerySql = Sql | TransactionSql<Record<string, never>>;

type IssueRow = {
  id: IssueId;
  provider: string;
  external_id: string;
  identifier: string;
  title: string;
  description: string;
  kind: "new_repository" | "existing_repository";
  stack_override: Stack | null;
  repository: RepositoryRef | null;
  labels: string[];
  blocked_by: IssueId[];
  state: string;
  url: string;
  provider_updated_at: Date;
  created_at: Date;
  updated_at: Date;
};

type RunRow = {
  id: RunId;
  issue_id: IssueId;
  workspace_id: WorkspaceId | null;
  state: RunState;
  selected_stack: Stack | null;
  retry_count: number;
  retry_at: Date | null;
  retry_from_state: RunState | null;
  recovery_state: RedactedJson;
  wait_reason: string | null;
  started_at: Date | null;
  finished_at: Date | null;
  failure_code: string | null;
  created_at: Date;
  updated_at: Date;
};

type EventRow = {
  id: EventEnvelope["id"];
  run_id: RunId;
  sequence: number;
  type: EventEnvelope["type"];
  occurred_at: Date;
  producer: string;
  schema_version: 1;
  payload: EventEnvelope["payload"];
};

type PromptAnswerRow = {
  id: string;
  prompt_id: PromptId;
  idempotency_key: string;
  actor: string;
  source: string;
  option_ids: string[];
  text: string | null;
  created_at: Date;
};

type ProviderOperationRow = {
  id: string;
  run_id: RunId | null;
  provider: string;
  operation: string;
  idempotency_key: string;
  external_id: string | null;
  status: StoredProviderOperation["status"];
  request: RedactedJson;
  response: RedactedJson | null;
  attempts: number;
  created_at: Date;
  updated_at: Date;
};

const mapIssue = (row: IssueRow): StoredIssue => ({
  id: row.id,
  provider: row.provider,
  externalId: row.external_id,
  identifier: row.identifier,
  title: row.title,
  description: row.description,
  kind: row.kind,
  ...(row.stack_override === null ? {} : { stackOverride: row.stack_override }),
  ...(row.repository === null ? {} : { repository: row.repository }),
  labels: row.labels,
  blockedBy: row.blocked_by,
  state: row.state,
  url: row.url,
  providerUpdatedAt: row.provider_updated_at,
  createdAt: row.created_at,
  updatedAt: row.updated_at,
});

const mapRun = (row: RunRow): StoredRun => ({
  id: row.id,
  issueId: row.issue_id,
  workspaceId: row.workspace_id,
  state: row.state,
  selectedStack: row.selected_stack,
  retryCount: row.retry_count,
  retryAt: row.retry_at,
  retryFromState: row.retry_from_state,
  recoveryState: redactedJson(row.recovery_state),
  waitReason: row.wait_reason,
  startedAt: row.started_at,
  finishedAt: row.finished_at,
  failureCode: row.failure_code,
  createdAt: row.created_at,
  updatedAt: row.updated_at,
});

const mapEvent = (row: EventRow): EventEnvelope =>
  EventEnvelopeSchema.parse({
    id: row.id,
    runId: row.run_id,
    sequence: Number(row.sequence),
    type: row.type,
    occurredAt: row.occurred_at.toISOString(),
    producer: row.producer,
    schemaVersion: row.schema_version,
    payload: row.payload,
  });

const mapPromptAnswer = (row: PromptAnswerRow): StoredPromptAnswer => ({
  id: row.id,
  promptId: row.prompt_id,
  idempotencyKey: row.idempotency_key,
  actor: row.actor,
  source: row.source,
  optionIds: row.option_ids,
  text: row.text,
  createdAt: row.created_at,
});

const mapProviderOperation = (
  row: ProviderOperationRow,
): StoredProviderOperation => ({
  id: row.id,
  runId: row.run_id,
  provider: row.provider,
  operation: row.operation,
  idempotencyKey: row.idempotency_key,
  externalId: row.external_id,
  status: row.status,
  request: redactedJson(row.request),
  response: row.response === null ? null : redactedJson(row.response),
  attempts: row.attempts,
  createdAt: row.created_at,
  updatedAt: row.updated_at,
});

const validatePageLimit = (limit: number): void => {
  if (!Number.isSafeInteger(limit) || limit < 1 || limit > 100)
    throw new Error("Page limit must be an integer between 1 and 100");
};

const page = <T extends { id: string }>(
  rows: T[],
  limit: number,
): StoredPage<T> => {
  const hasMore = rows.length > limit;
  const items = rows.slice(0, limit);
  return {
    items,
    nextCursor: hasMore ? (items.at(-1)?.id ?? null) : null,
  };
};

class PostgresTransaction implements ForgeTransaction {
  constructor(private readonly sql: QuerySql) {}

  async createIssue(input: NewIssue): Promise<StoredIssue> {
    const stackOverride =
      input.stackOverride === undefined
        ? undefined
        : StackSchema.parse(input.stackOverride);
    const repository =
      input.repository === undefined
        ? undefined
        : RepositoryRefSchema.parse(input.repository);
    if (input.kind === "existing_repository" && repository === undefined) {
      throw new Error("Existing repository issues require repository details");
    }
    const id = input.id ?? (randomUUID() as IssueId);
    const [row] = await this.sql<IssueRow[]>`
      INSERT INTO issues (
        id, provider, external_id, identifier, title, description, kind,
        stack_override, repository, labels, blocked_by, state, url,
        provider_updated_at
      ) VALUES (
        ${id}, ${input.provider}, ${input.externalId}, ${input.identifier},
        ${input.title}, ${input.description}, ${input.kind},
        ${stackOverride ?? null}, ${this.sql.json((repository ?? null) as never)},
        ${this.sql.json(input.labels)}, ${this.sql.json(input.blockedBy)},
        ${input.state}, ${input.url}, ${input.providerUpdatedAt}
      )
      RETURNING *
    `;
    if (!row) throw new Error("Issue insert returned no row");
    return mapIssue(row);
  }

  async getIssue(id: IssueId): Promise<StoredIssue | null> {
    const [row] = await this.sql<
      IssueRow[]
    >`SELECT * FROM issues WHERE id = ${id}`;
    return row ? mapIssue(row) : null;
  }

  async listIssues(
    cursor?: IssueId,
    limit = 50,
  ): Promise<StoredPage<StoredIssue>> {
    validatePageLimit(limit);
    const rows = cursor
      ? await this.sql<IssueRow[]>`
          SELECT issue.* FROM issues issue
          JOIN issues boundary ON boundary.id = ${cursor}
          WHERE (issue.updated_at, issue.id) < (boundary.updated_at, boundary.id)
          ORDER BY issue.updated_at DESC, issue.id DESC
          LIMIT ${limit + 1}
        `
      : await this.sql<IssueRow[]>`
          SELECT * FROM issues
          ORDER BY updated_at DESC, id DESC
          LIMIT ${limit + 1}
        `;
    return page(rows.map(mapIssue), limit);
  }

  async createRun(input: NewRun): Promise<StoredRun> {
    const id = input.id ?? (randomUUID() as RunId);
    const state = input.state ?? "queued";
    const selectedStack =
      input.selectedStack === undefined || input.selectedStack === null
        ? null
        : StackSchema.parse(input.selectedStack);
    const recoveryState = redactedJson(input.recoveryState ?? {});
    const [row] = await this.sql<RunRow[]>`
      INSERT INTO runs (
        id, issue_id, workspace_id, state, selected_stack, wait_reason,
        retry_at, retry_from_state, recovery_state
      ) VALUES (
        ${id}, ${input.issueId}, ${input.workspaceId ?? null}, ${state},
        ${selectedStack}, ${input.waitReason ?? null},
        ${input.retryAt ?? null}, ${input.retryFromState ?? null},
        ${this.sql.json(recoveryState as never)}
      )
      RETURNING *
    `;
    if (!row) throw new Error("Run insert returned no row");
    return mapRun(row);
  }

  async getRun(id: RunId): Promise<StoredRun | null> {
    const [row] = await this.sql<RunRow[]>`SELECT * FROM runs WHERE id = ${id}`;
    return row ? mapRun(row) : null;
  }

  async listRuns(cursor?: RunId, limit = 50): Promise<StoredPage<StoredRun>> {
    validatePageLimit(limit);
    const rows = cursor
      ? await this.sql<RunRow[]>`
          SELECT run.* FROM runs run
          JOIN runs boundary ON boundary.id = ${cursor}
          WHERE (run.updated_at, run.id) < (boundary.updated_at, boundary.id)
          ORDER BY run.updated_at DESC, run.id DESC
          LIMIT ${limit + 1}
        `
      : await this.sql<RunRow[]>`
          SELECT * FROM runs
          ORDER BY updated_at DESC, id DESC
          LIMIT ${limit + 1}
        `;
    return page(rows.map(mapRun), limit);
  }

  async updateRunState(input: UpdateRunStateInput): Promise<StoredRun | null> {
    const terminal = ["succeeded", "failed", "stopped"].includes(input.state);
    const [row] = await this.sql<RunRow[]>`
      UPDATE runs
      SET state = ${input.state},
          wait_reason = ${input.waitReason ?? null},
          retry_at = ${input.retryAt ?? null},
          retry_from_state = ${input.retryFromState ?? null},
          failure_code = ${input.failureCode ?? null},
          started_at = CASE
            WHEN ${input.state} = 'preparing' THEN COALESCE(started_at, now())
            ELSE started_at
          END,
          finished_at = CASE WHEN ${terminal} THEN now() ELSE NULL END,
          updated_at = now()
      WHERE id = ${input.id} AND state = ${input.expectedState}
      RETURNING *
    `;
    return row ? mapRun(row) : null;
  }

  async appendEvent(input: AppendEventInput): Promise<EventEnvelope> {
    const [sequenceRow] = await this.sql<{ sequence: number }[]>`
      UPDATE runs
      SET last_event_sequence = last_event_sequence + 1, updated_at = now()
      WHERE id = ${input.runId}
        AND last_event_sequence < 9007199254740991
      RETURNING last_event_sequence AS sequence
    `;
    if (!sequenceRow) throw new Error(`Run ${input.runId} does not exist`);
    const id = input.id ?? (randomUUID() as EventEnvelope["id"]);
    const [row] = await this.sql<EventRow[]>`
      INSERT INTO events (
        id, run_id, sequence, type, occurred_at, producer, schema_version, payload
      ) VALUES (
        ${id}, ${input.runId}, ${sequenceRow.sequence}, ${input.type},
        ${input.occurredAt ?? new Date()}, ${input.producer},
        ${input.schemaVersion ?? 1}, ${this.sql.json(input.payload as never)}
      )
      RETURNING *
    `;
    if (!row) throw new Error("Event insert returned no row");
    return mapEvent(row);
  }

  async replayEvents(
    runId: RunId,
    afterSequence = 0,
  ): Promise<EventEnvelope[]> {
    if (!Number.isSafeInteger(afterSequence) || afterSequence < 0) {
      throw new Error("Replay sequence must be a nonnegative safe integer");
    }
    const rows = await this.sql<EventRow[]>`
      SELECT * FROM events
      WHERE run_id = ${runId} AND sequence > ${afterSequence}
      ORDER BY sequence
    `;
    return rows.map(mapEvent);
  }

  async answerPrompt(input: PromptAnswerInput): Promise<FirstAnswerResult> {
    const answerId = input.id ?? randomUUID();
    const [row] = await this.sql<PromptAnswerRow[]>`
      WITH claimed AS (
        UPDATE prompts
        SET status = 'answered', answered_at = now()
        WHERE id = ${input.promptId}
          AND status = 'pending'
          AND (expires_at IS NULL OR expires_at > now())
          AND NOT EXISTS (
            SELECT 1 FROM prompt_responses
            WHERE idempotency_key = ${input.idempotencyKey}
          )
        RETURNING answered_at
      )
      INSERT INTO prompt_responses (
        id, prompt_id, idempotency_key, actor, source, option_ids, text, created_at
      )
      SELECT
        ${answerId}, ${input.promptId}, ${input.idempotencyKey}, ${input.actor},
        ${input.source}, ${this.sql.json(input.optionIds)}, ${input.text ?? null},
        claimed.answered_at
      FROM claimed
      ON CONFLICT DO NOTHING
      RETURNING *
    `;
    if (row) return { won: true, answer: mapPromptAnswer(row) };
    await this.sql`
      UPDATE prompts
      SET status = 'expired'
      WHERE id = ${input.promptId}
        AND status = 'pending'
        AND expires_at <= now()
    `;
    const [existing] = await this.sql<PromptAnswerRow[]>`
      SELECT * FROM prompt_responses WHERE prompt_id = ${input.promptId}
    `;
    if (existing) return { won: false, answer: mapPromptAnswer(existing) };
    const [conflict] = await this.sql<{ id: string }[]>`
      SELECT id FROM prompt_responses
      WHERE idempotency_key = ${input.idempotencyKey}
    `;
    if (conflict) {
      throw new Error(
        "Prompt answer idempotency key belongs to another prompt",
      );
    }
    return { won: false, answer: null };
  }

  async beginProviderOperation(
    input: ProviderOperationInput,
  ): Promise<IdempotentProviderOperation> {
    const request = redactedJson(input.request);
    const [row] = await this.sql<
      (ProviderOperationRow & { created: boolean })[]
    >`
      INSERT INTO provider_operations (
        id, run_id, provider, operation, idempotency_key, request
      ) VALUES (
        ${input.id ?? randomUUID()}, ${input.runId ?? null}, ${input.provider},
        ${input.operation}, ${input.idempotencyKey}, ${this.sql.json(request as never)}
      )
      ON CONFLICT (provider, idempotency_key) DO UPDATE
      SET idempotency_key = EXCLUDED.idempotency_key
      RETURNING *, (xmax = 0) AS created
    `;
    if (!row) throw new Error("Provider operation insert returned no row");
    return { created: row.created, operation: mapProviderOperation(row) };
  }

  async completeProviderOperation(
    id: string,
    externalId: string,
    response: RedactedJson,
  ): Promise<StoredProviderOperation> {
    const redactedResponse = redactedJson(response);
    const [row] = await this.sql<ProviderOperationRow[]>`
      UPDATE provider_operations
      SET status = 'succeeded', external_id = ${externalId},
          response = ${this.sql.json(redactedResponse as never)}, completed_at = now(),
          updated_at = now()
      WHERE id = ${id}
        AND (external_id IS NULL OR external_id = ${externalId})
      RETURNING *
    `;
    if (!row) throw new Error(`Provider operation ${id} cannot be completed`);
    return mapProviderOperation(row);
  }
}

export class PostgresForgeRepository
  extends PostgresTransaction
  implements ForgeRepository
{
  readonly client: Sql;

  constructor(databaseUrlOrClient: string | Sql) {
    const client =
      typeof databaseUrlOrClient === "string"
        ? postgres(databaseUrlOrClient, { transform: { undefined: null } })
        : databaseUrlOrClient;
    super(client);
    this.client = client;
  }

  override async appendEvent(input: AppendEventInput): Promise<EventEnvelope> {
    return this.transaction((transaction) => transaction.appendEvent(input));
  }

  override async answerPrompt(
    input: PromptAnswerInput,
  ): Promise<FirstAnswerResult> {
    return this.transaction((transaction) => transaction.answerPrompt(input));
  }

  async transaction<T>(
    work: (transaction: ForgeTransaction) => Promise<T>,
  ): Promise<T> {
    const results = await this.client.begin(async (sql) =>
      work(new PostgresTransaction(sql)),
    );
    return results as T;
  }

  async close(): Promise<void> {
    await this.client.end();
  }
}

export const assertContractRun = (run: StoredRun): void => {
  RunSchema.parse({
    id: run.id,
    issueId: run.issueId,
    workspaceId: run.workspaceId,
    state: run.state,
    attempt: Math.max(run.retryCount + 1, 1),
    selectedStack: run.selectedStack,
    startedAt: run.startedAt?.toISOString() ?? null,
    finishedAt: run.finishedAt?.toISOString() ?? null,
    retryAt: run.retryAt?.toISOString() ?? null,
    failureCode: run.failureCode,
    createdAt: run.createdAt.toISOString(),
    updatedAt: run.updatedAt.toISOString(),
  });
};
