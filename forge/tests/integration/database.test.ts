import { randomUUID } from "node:crypto";
import { mkdtemp, rm, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import {
  ApprovalIdSchema,
  EventEnvelopeSchema,
  IssueIdSchema,
  PlanIdSchema,
  PromptIdSchema,
  RunIdSchema,
} from "@forge/contracts";
import {
  encryptedResumeToken,
  type ForgeRepository,
  listAppliedMigrations,
  migrateDown,
  migrateUp,
  PostgresDecisionRepository,
  PostgresForgeRepository,
  redactedJson,
  validateSchemaParity,
} from "@forge/db";
import postgres, { type Sql } from "postgres";
import { afterAll, beforeAll, describe, expect, it } from "vitest";

const databaseUrl = process.env.DATABASE_URL;
const requireDatabase = process.env.FORGE_REQUIRE_DATABASE === "1";
if (requireDatabase && !databaseUrl) {
  throw new Error("DATABASE_URL is required for test:integration");
}
const integration = describe.skipIf(!databaseUrl);

integration("PostgreSQL persistence", () => {
  let sql: Sql;
  let repository!: ForgeRepository;
  let decisions!: PostgresDecisionRepository;
  const schema = `forge_test_${randomUUID().replaceAll("-", "")}`;

  beforeAll(async () => {
    const admin = postgres(databaseUrl as string, { max: 1 });
    await admin.unsafe(`CREATE SCHEMA "${schema}"`);
    await admin.end();
    sql = postgres(databaseUrl as string, {
      max: 10,
      connection: { search_path: schema },
    });
  });

  afterAll(async () => {
    if (sql) await sql.end();
    const admin = postgres(databaseUrl as string, { max: 1 });
    await admin.unsafe(`DROP SCHEMA IF EXISTS "${schema}" CASCADE`);
    await admin.end();
  });

  it("migrates an empty database, rolls back, and clean-starts again", async () => {
    const first = await migrateUp(sql);
    expect(first.applied).toEqual(["1_initial"]);
    const tableRows = await sql<{ table_name: string }[]>`
      SELECT table_name
      FROM information_schema.tables
      WHERE table_schema = ${schema}
      ORDER BY table_name
    `;
    expect(tableRows.map((row) => row.table_name)).toEqual(
      expect.arrayContaining([
        "attempts",
        "command_approvals",
        "events",
        "issues",
        "messages",
        "notifications",
        "plans",
        "previews",
        "prompts",
        "provider_operations",
        "remotes",
        "runner_jobs",
        "runners",
        "runs",
        "sessions",
        "workflow_versions",
        "workspaces",
      ]),
    );
    expect(await migrateUp(sql)).toEqual({ applied: [], reverted: [] });
    expect(await listAppliedMigrations(sql)).toHaveLength(1);

    const down = await migrateDown(sql);
    expect(down.reverted).toEqual(["1_initial"]);
    const remaining = await sql<{ table_name: string }[]>`
      SELECT table_name
      FROM information_schema.tables
      WHERE table_schema = ${schema}
    `;
    expect(remaining.map((row) => row.table_name)).toEqual([
      "forge_schema_migrations",
    ]);

    expect((await migrateUp(sql)).applied).toEqual(["1_initial"]);
    repository = new PostgresForgeRepository(sql);
    decisions = new PostgresDecisionRepository(sql);
  });

  it("matches Drizzle columns and the constraint/index parity manifest", async () => {
    const parity = await validateSchemaParity(sql);
    expect(parity.tables).toBe(21);
    expect(parity.columns).toBeGreaterThan(150);
    expect(parity.constraints).toBeGreaterThan(90);
    expect(parity.indexes).toBe(25);
    expect(parity.checks).toBeGreaterThan(25);
  });

  it("rejects malformed, lower, and concurrently racing migrations", async () => {
    const duplicate = await migrationDirectory({
      "1_a.up.sql": "SELECT 1;",
      "1_a.down.sql": "SELECT 1;",
      "01_b.up.sql": "SELECT 1;",
      "01_b.down.sql": "SELECT 1;",
    });
    await expect(migrateUp(sql, duplicate)).rejects.toThrow(
      "Duplicate migration version 1",
    );
    await rm(duplicate, { recursive: true });

    const mismatch = await migrationDirectory({
      "1_a.up.sql": "SELECT 1;",
      "1_b.down.sql": "SELECT 1;",
    });
    await expect(migrateUp(sql, mismatch)).rejects.toThrow(
      "up/down names do not match",
    );
    await rm(mismatch, { recursive: true });

    await withDatabaseSchema(async (migrationSql) => {
      const directory = await migrationDirectory({
        "2_second.up.sql": "CREATE TABLE second_migration (id integer);",
        "2_second.down.sql": "DROP TABLE second_migration;",
      });
      await migrateUp(migrationSql, directory);
      await writeFile(
        join(directory, "1_first.up.sql"),
        "CREATE TABLE first_migration (id integer);",
      );
      await writeFile(
        join(directory, "1_first.down.sql"),
        "DROP TABLE first_migration;",
      );
      await expect(migrateUp(migrationSql, directory)).rejects.toThrow(
        "lower than already applied migration 2",
      );
      await rm(directory, { recursive: true });
    });

    await withDatabaseSchema(async (migrationSql) => {
      const directory = await migrationDirectory({
        "1_once.up.sql":
          "SELECT pg_sleep(0.1); CREATE TABLE migration_once (id integer);",
        "1_once.down.sql": "DROP TABLE migration_once;",
      });
      const results = await Promise.all([
        migrateUp(migrationSql, directory),
        migrateUp(migrationSql, directory),
      ]);
      expect(results.flatMap((result) => result.applied)).toEqual(["1_once"]);
      expect(await listAppliedMigrations(migrationSql)).toHaveLength(1);
      await rm(directory, { recursive: true });
    });
  });

  it("enforces UUIDs, active runs, claims, sequences, and runner results", async () => {
    await expect(
      sql`INSERT INTO issues (
        id, provider, external_id, identifier, title, kind, state, url,
        provider_updated_at
      ) VALUES (
        ${"not-a-uuid"}, 'linear', 'invalid', 'INVALID', 'Invalid',
        'new_repository', 'Todo', 'https://example.com/invalid', now()
      )`,
    ).rejects.toThrow();

    const issue = await createIssue(repository, "constraints");
    const run = await repository.createRun({ issueId: issue.id });
    await expect(repository.createRun({ issueId: issue.id })).rejects.toThrow();
    await sql`UPDATE runs SET state = 'failed' WHERE id = ${run.id}`;
    await expect(
      sql`INSERT INTO runs (
        id, issue_id, state, claim_token, claimed_by
      ) VALUES (${randomUUID()}, ${issue.id}, 'queued', ${randomUUID()}, 'worker')`,
    ).rejects.toThrow();
    await expect(
      sql`INSERT INTO events (
        id, run_id, sequence, type, producer, payload
      ) VALUES (
        ${randomUUID()}, ${run.id}, 0, 'message.created', 'test', ${sql.json({})}
      )`,
    ).rejects.toThrow();
    await expect(
      sql`INSERT INTO events (
        id, run_id, sequence, type, producer, payload
      ) VALUES (
        ${randomUUID()}, ${run.id}, 9007199254740992,
        'message.created', 'test', ${sql.json({})}
      )`,
    ).rejects.toThrow();

    const activeRun = await repository.createRun({ issueId: issue.id });
    const runnerId = randomUUID();
    await sql`INSERT INTO runners (
      id, name, status, platform, architecture, max_concurrency,
      protocol_version, last_heartbeat_at
    ) VALUES (
      ${runnerId}, 'runner', 'online', 'darwin', 'arm64', 1, 1, now()
    )`;
    const resultKey = randomUUID();
    await sql`INSERT INTO runner_jobs (
      id, run_id, runner_id, payload, idempotency_key, status,
      result_key, result
    ) VALUES (
      ${randomUUID()}, ${activeRun.id}, ${runnerId}, ${sql.json({})},
      ${randomUUID()}, 'succeeded', ${resultKey}, ${sql.json({ ok: true })}
    )`;
    await expect(
      sql`INSERT INTO runner_jobs (
        id, run_id, payload, idempotency_key, status, result_key, result
      ) VALUES (
        ${randomUUID()}, ${activeRun.id}, ${sql.json({})}, ${randomUUID()},
        'succeeded', ${resultKey}, ${sql.json({ ok: true })}
      )`,
    ).rejects.toThrow();
  });

  it("rejects contract-invalid stacks and repository references", async () => {
    await expect(
      createIssue(repository, "invalid-stack", {
        stackOverride: "react" as never,
      }),
    ).rejects.toThrow();
    await expect(
      createIssue(repository, "invalid-repository", {
        kind: "existing_repository",
        repository: {
          provider: "gitlab",
          owner: "owner",
          name: "name",
          cloneUrl: "not a url",
        } as never,
      }),
    ).rejects.toThrow();

    await expect(
      sql`INSERT INTO issues (
        provider, external_id, identifier, title, kind, stack_override,
        state, url, provider_updated_at
      ) VALUES (
        'linear', ${randomUUID()}, ${randomUUID()}, 'Invalid',
        'new_repository', 'react', 'Todo', 'https://example.com', now()
      )`,
    ).rejects.toThrow();
    await expect(
      sql`INSERT INTO issues (
        provider, external_id, identifier, title, kind, repository,
        state, url, provider_updated_at
      ) VALUES (
        'linear', ${randomUUID()}, ${randomUUID()}, 'Invalid',
        'existing_repository', ${sql.json({
          provider: "gitlab",
          owner: "",
          name: "repo",
          cloneUrl: "bad",
          extra: true,
        })}, 'Todo', 'https://example.com', now()
      )`,
    ).rejects.toThrow();
  });

  it("stores only encrypted session resume material and redacted JSON", async () => {
    expect(() => redactedJson({ authToken: "plaintext" })).toThrow(
      "must be redacted",
    );
    expect(redactedJson({ authToken: "[REDACTED]" })).toBeDefined();
    expect(() =>
      encryptedResumeToken({
        ciphertext: new Uint8Array(4),
        nonce: new Uint8Array(12),
        keyId: "key-1",
      }),
    ).toThrow("Ciphertext is too short");
    const columns = await sql<{ column_name: string }[]>`
      SELECT column_name FROM information_schema.columns
      WHERE table_schema = current_schema() AND table_name = 'sessions'
    `;
    expect(columns.map((column) => column.column_name)).not.toContain(
      "resume_token",
    );
    const issue = await createIssue(repository, "encrypted-session");
    const run = await repository.createRun({ issueId: issue.id });
    await expect(
      sql`INSERT INTO sessions (
        run_id, kind, resume_token_ciphertext, resume_token_nonce,
        resume_token_key_id
      ) VALUES (
        ${run.id}, 'agent', ${Buffer.alloc(16)}, NULL, 'key-1'
      )`,
    ).rejects.toThrow();
  });

  it("commits and rolls back repository transactions", async () => {
    const issue = await createIssue(repository, "transaction");
    const runId = RunIdSchema.parse(randomUUID());
    await expect(
      repository.transaction(async (transaction) => {
        await transaction.createRun({ id: runId, issueId: issue.id });
        await transaction.appendEvent({
          runId,
          type: "message.created",
          producer: "integration",
          payload: {
            messageId: randomUUID(),
            role: "assistant",
            content: "rolled back",
          },
        });
        throw new Error("rollback");
      }),
    ).rejects.toThrow("rollback");
    expect(await repository.getRun(runId)).toBeNull();

    const committed = await repository.transaction(async (transaction) => {
      const run = await transaction.createRun({ issueId: issue.id });
      const event = await transaction.appendEvent({
        runId: run.id,
        type: "message.created",
        producer: "integration",
        payload: {
          messageId: randomUUID(),
          role: "assistant",
          content: "committed",
        },
      });
      return { run, event };
    });
    expect(committed.event.sequence).toBe(1);
    expect(await repository.getRun(committed.run.id)).not.toBeNull();
  });

  it("allocates monotonic event sequences and replays from a cursor", async () => {
    const issue = await createIssue(repository, "events");
    const run = await repository.createRun({ issueId: issue.id });
    const events = await Promise.all(
      Array.from({ length: 12 }, (_, index) =>
        repository.appendEvent({
          runId: run.id,
          type: "log.appended",
          producer: "integration",
          payload: {
            stream: "stdout",
            content: String(index),
            redacted: false,
          },
        }),
      ),
    );
    expect(events.map((event) => event.sequence).sort((a, b) => a - b)).toEqual(
      Array.from({ length: 12 }, (_, index) => index + 1),
    );
    const replay = await repository.replayEvents(run.id, 7);
    expect(replay.map((event) => event.sequence)).toEqual([8, 9, 10, 11, 12]);
    for (const event of replay)
      expect(EventEnvelopeSchema.parse(event)).toEqual(event);
    await sql`
      UPDATE runs SET last_event_sequence = 9007199254740991
      WHERE id = ${run.id}
    `;
    await expect(
      repository.appendEvent({
        runId: run.id,
        type: "log.appended",
        producer: "integration",
        payload: { stream: "system", content: "max", redacted: false },
      }),
    ).rejects.toThrow();
    await expect(
      repository.replayEvents(run.id, Number.MAX_VALUE),
    ).rejects.toThrow("safe integer");
  });

  it("accepts exactly one prompt answer under concurrency", async () => {
    const issue = await createIssue(repository, "prompt");
    const run = await repository.createRun({ issueId: issue.id });
    const promptId = PromptIdSchema.parse(randomUUID());
    await sql`INSERT INTO prompts (
      id, run_id, kind, question, allow_free_text
    ) VALUES (${promptId}, ${run.id}, 'choice', 'Choose', false)`;
    await sql`INSERT INTO prompt_options (
      prompt_id, id, position, label
    ) VALUES (${promptId}, 'a', 0, 'A'), (${promptId}, 'b', 1, 'B')`;

    const answers = await Promise.all(
      ["a", "b"].map((optionId) =>
        repository.answerPrompt({
          promptId,
          idempotencyKey: randomUUID(),
          actor: optionId,
          source: "forge",
          optionIds: [optionId],
        }),
      ),
    );
    expect(answers.filter((answer) => answer.won)).toHaveLength(1);
    expect(
      new Set(answers.map((answer) => answer.answer?.id).filter(Boolean)).size,
    ).toBe(1);
    const [prompt] = await sql<{ status: string; answered_at: Date | null }[]>`
      SELECT status, answered_at FROM prompts WHERE id = ${promptId}
    `;
    expect(prompt?.status).toBe("answered");
    expect(prompt?.answered_at).toBeInstanceOf(Date);
  });

  it("does not persist answers for expired, cancelled, or nonpending prompts", async () => {
    const issue = await createIssue(repository, "ineligible-prompts");
    const run = await repository.createRun({ issueId: issue.id });
    const prompts = [
      {
        id: PromptIdSchema.parse(randomUUID()),
        status: "pending",
        expired: true,
      },
      {
        id: PromptIdSchema.parse(randomUUID()),
        status: "cancelled",
        expired: false,
      },
      {
        id: PromptIdSchema.parse(randomUUID()),
        status: "answered",
        expired: false,
      },
    ] as const;
    for (const prompt of prompts) {
      await sql`INSERT INTO prompts (
        id, run_id, kind, question, status, allow_free_text, expires_at
      ) VALUES (
        ${prompt.id}, ${run.id}, 'text', 'Question', ${prompt.status}, true,
        ${prompt.expired ? new Date(Date.now() - 1_000) : null}
      )`;
      const result = await repository.answerPrompt({
        promptId: prompt.id,
        idempotencyKey: randomUUID(),
        actor: "actor",
        source: "forge",
        optionIds: [],
        text: "answer",
      });
      expect(result).toEqual({ won: false, answer: null });
    }
    const [count] = await sql<{ count: number }[]>`
      SELECT count(*)::integer AS count
      FROM prompt_responses r
      JOIN prompts p ON p.id = r.prompt_id
      WHERE p.run_id = ${run.id}
    `;
    expect(count?.count).toBe(0);
    const [expired] = await sql<{ status: string }[]>`
      SELECT status FROM prompts WHERE id = ${prompts[0].id}
    `;
    expect(expired?.status).toBe("expired");
  });

  it("persists prompts, plan decisions, and one-time command approvals", async () => {
    const issue = await createIssue(repository, "decisions");
    const run = await repository.createRun({ issueId: issue.id });
    const promptId = PromptIdSchema.parse(randomUUID());
    const prompt = await decisions.createPrompt({
      id: promptId,
      runId: run.id,
      kind: "choice",
      question: "Choose a stack",
      options: [
        { id: "web", label: "Web" },
        { id: "worker", label: "Worker", description: "Cloudflare Worker" },
      ],
      allowFreeText: true,
    });
    expect(prompt.options.map(({ id }) => id)).toEqual(["web", "worker"]);
    await repository.answerPrompt({
      promptId,
      idempotencyKey: randomUUID(),
      actor: "user",
      source: "forge",
      optionIds: ["web"],
    });
    await expect(decisions.getPrompt(promptId)).resolves.toMatchObject({
      status: "answered",
    });

    const planId = PlanIdSchema.parse(randomUUID());
    await decisions.createPlan({
      id: planId,
      runId: run.id,
      version: 1,
      productBrief: "Build a Forge dashboard",
      selectedStack: "tanstack_start",
      steps: [
        {
          id: "step-1",
          title: "Build dashboard",
          description: "Implement the approved dashboard",
          dependsOn: [],
        },
      ],
    });
    const planKey = randomUUID();
    const planDecision = await decisions.decidePlan({
      planId,
      decision: "approve",
      actor: "user",
      expectedVersion: 1,
      idempotencyKey: planKey,
    });
    expect(planDecision.decision).toBe("approve");
    await expect(
      decisions.decidePlan({
        planId,
        decision: "approve",
        actor: "user",
        expectedVersion: 1,
        idempotencyKey: planKey,
      }),
    ).resolves.toEqual(planDecision);
    await expect(decisions.getLatestPlan(run.id)).resolves.toMatchObject({
      status: "approved",
    });

    const approvalId = ApprovalIdSchema.parse(randomUUID());
    await decisions.createCommandApproval({
      id: approvalId,
      runId: run.id,
      command: {
        executable: "pnpm",
        args: ["test"],
        cwd: "src",
        envKeys: ["NODE_ENV"],
        reason: "Run generated tests",
      },
    });
    const approvalKey = randomUUID();
    const approved = await decisions.decideCommandApproval({
      approvalId,
      decision: "approve",
      actor: "user",
      idempotencyKey: approvalKey,
    });
    expect(approved.status).toBe("approved");
    await expect(
      decisions.decideCommandApproval({
        approvalId,
        decision: "approve",
        actor: "user",
        idempotencyKey: approvalKey,
      }),
    ).resolves.toEqual(approved);
    await expect(
      decisions.consumeCommandApproval(approvalId),
    ).resolves.toMatchObject({
      status: "consumed",
    });
    await expect(decisions.consumeCommandApproval(approvalId)).rejects.toThrow(
      "cannot be consumed",
    );
  });

  it("paginates issues and runs with stable cursors", async () => {
    const newest = await createIssue(repository, "pagination-newest");
    await sql`UPDATE issues SET updated_at = now() + interval '1 hour' WHERE id = ${newest.id}`;
    const firstIssues = await repository.listIssues(undefined, 2);
    expect(firstIssues.items).toHaveLength(2);
    expect(firstIssues.nextCursor).not.toBeNull();
    const secondIssues = await repository.listIssues(
      IssueIdSchema.parse(firstIssues.nextCursor),
      2,
    );
    expect(secondIssues.items.map(({ id }) => id)).not.toContain(
      firstIssues.items[0]?.id,
    );
    await expect(repository.getIssue(newest.id)).resolves.toMatchObject({
      id: newest.id,
    });

    const firstRuns = await repository.listRuns(undefined, 1);
    expect(firstRuns.items).toHaveLength(1);
    expect(firstRuns.nextCursor).not.toBeNull();
    const secondRuns = await repository.listRuns(
      RunIdSchema.parse(firstRuns.nextCursor),
      1,
    );
    expect(secondRuns.items[0]?.id).not.toBe(firstRuns.items[0]?.id);
    await expect(repository.listIssues(undefined, 0)).rejects.toThrow(
      "Page limit",
    );
  });

  it("deduplicates provider operations and external results", async () => {
    const idempotencyKey = randomUUID();
    const first = await repository.beginProviderOperation({
      provider: "github",
      operation: "create_repository",
      idempotencyKey,
      request: redactedJson({ name: "forge" }),
    });
    const duplicate = await repository.beginProviderOperation({
      provider: "github",
      operation: "create_repository",
      idempotencyKey,
      request: redactedJson({ name: "ignored" }),
    });
    expect(first.created).toBe(true);
    expect(duplicate.created).toBe(false);
    expect(duplicate.operation.id).toBe(first.operation.id);
    expect(duplicate.operation.request).toEqual({ name: "forge" });

    const completed = await repository.completeProviderOperation(
      first.operation.id,
      "repo-1",
      redactedJson({ url: "https://example.com/repo-1" }),
    );
    expect(completed.status).toBe("succeeded");
    const second = await repository.beginProviderOperation({
      provider: "github",
      operation: "create_repository",
      idempotencyKey: randomUUID(),
      request: redactedJson({ name: "other" }),
    });
    await expect(
      repository.completeProviderOperation(
        second.operation.id,
        "repo-1",
        redactedJson({}),
      ),
    ).rejects.toThrow();
  });
});

const createIssue = async (
  repository: ForgeRepository,
  suffix: string,
  overrides: Partial<Parameters<ForgeRepository["createIssue"]>[0]> = {},
) => {
  const unique = `${suffix}-${randomUUID()}`;
  return repository.createIssue({
    id: IssueIdSchema.parse(randomUUID()),
    provider: "linear",
    externalId: unique,
    identifier: unique,
    title: `Issue ${suffix}`,
    description: "Integration test",
    kind: "new_repository",
    labels: [],
    blockedBy: [],
    state: "Todo",
    url: `https://example.com/${unique}`,
    providerUpdatedAt: new Date(),
    ...overrides,
  });
};

const migrationDirectory = async (
  files: Record<string, string>,
): Promise<string> => {
  const directory = await mkdtemp(join(tmpdir(), "forge-migrations-"));
  await Promise.all(
    Object.entries(files).map(([name, content]) =>
      writeFile(join(directory, name), content),
    ),
  );
  return directory;
};

const withDatabaseSchema = async (
  work: (sql: Sql) => Promise<void>,
): Promise<void> => {
  const temporarySchema = `forge_migration_${randomUUID().replaceAll("-", "")}`;
  const admin = postgres(databaseUrl as string, { max: 1 });
  await admin.unsafe(`CREATE SCHEMA "${temporarySchema}"`);
  await admin.end();
  const migrationSql = postgres(databaseUrl as string, {
    max: 10,
    connection: { search_path: temporarySchema },
  });
  try {
    await work(migrationSql);
  } finally {
    await migrationSql.end();
    const cleanup = postgres(databaseUrl as string, { max: 1 });
    await cleanup.unsafe(`DROP SCHEMA IF EXISTS "${temporarySchema}" CASCADE`);
    await cleanup.end();
  }
};
