import { getTableColumns, getTableName } from "drizzle-orm";
import type { Sql } from "postgres";
import {
  attempts,
  commandApprovals,
  events,
  issues,
  messages,
  notifications,
  planDecisions,
  plans,
  previews,
  promptOptions,
  promptResponses,
  prompts,
  providerOperations,
  remotes,
  runnerCapabilities,
  runnerJobs,
  runners,
  runs,
  sessions,
  workflowVersions,
  workspaces,
} from "./schema.js";

const tables = [
  workflowVersions,
  issues,
  workspaces,
  runs,
  attempts,
  sessions,
  events,
  messages,
  prompts,
  promptOptions,
  promptResponses,
  plans,
  planDecisions,
  commandApprovals,
  runners,
  runnerCapabilities,
  runnerJobs,
  previews,
  notifications,
  remotes,
  providerOperations,
] as const;

const constraintCounts: Record<string, number> = {
  workflow_versions: 12,
  issues: 19,
  workspaces: 9,
  runs: 18,
  attempts: 10,
  sessions: 10,
  events: 13,
  messages: 14,
  prompts: 10,
  prompt_options: 8,
  prompt_responses: 12,
  plans: 12,
  plan_decisions: 9,
  command_approvals: 10,
  runners: 17,
  runner_capabilities: 6,
  runner_jobs: 17,
  previews: 15,
  notifications: 15,
  remotes: 14,
  provider_operations: 14,
};

const nonConstraintIndexes = [
  "attempts_run_idx",
  "command_approvals_waiting_idx",
  "events_metrics_idx",
  "events_replay_idx",
  "issues_dashboard_idx",
  "issues_reconciliation_idx",
  "messages_transcript_idx",
  "notifications_delivery_idx",
  "plan_one_terminal_decision_idx",
  "plans_run_idx",
  "previews_dashboard_idx",
  "prompts_waiting_idx",
  "provider_operations_metrics_idx",
  "provider_operations_reconciliation_idx",
  "runner_capabilities_match_idx",
  "runner_jobs_dispatch_idx",
  "runner_jobs_one_live_claim_idx",
  "runner_jobs_reconciliation_idx",
  "runners_reconciliation_idx",
  "runs_dashboard_idx",
  "runs_metrics_idx",
  "runs_one_active_per_issue_idx",
  "runs_recovery_idx",
  "sessions_run_idx",
  "workspaces_issue_idx",
] as const;

const requiredChecks = [
  "version > 0",
  "hash ~",
  "kind <> 'existing_repository'",
  "jsonb_typeof(repository)",
  "last_event_sequence >= 0",
  "last_event_sequence <= '9007199254740991'",
  "retry_count >= 0",
  "claim_token is null",
  "last_event_sequence >= 0",
  "last_event_sequence <= '9007199254740991'",
  "sequence >= 1",
  "octet_length(resume_token_ciphertext) >= 16",
  "sequence >= 1",
  "sequence <= '9007199254740991'",
  "schema_version > 0",
  "input_tokens >= 0",
  "output_tokens >= 0",
  "cost_usd >=",
  '"position" >= 0',
  "jsonb_array_length(option_ids) > 0",
  "platform = 'darwin'",
  "architecture = any",
  "max_concurrency > 0",
  "protocol_version > 0",
  "result_key is null",
  "upstream_port >= 1",
  "upstream_port <= 65535",
  "attempts >= 0",
] as const;

export interface SchemaParityResult {
  tables: number;
  columns: number;
  constraints: number;
  indexes: number;
  checks: number;
}

export const validateSchemaParity = async (
  sql: Sql,
): Promise<SchemaParityResult> => {
  const expectedColumns = new Map(
    tables.map((table) => [
      getTableName(table),
      Object.values(getTableColumns(table))
        .map((column) => column.name)
        .sort(),
    ]),
  );
  const columnRows = await sql<{ table_name: string; column_name: string }[]>`
    SELECT table_name, column_name
    FROM information_schema.columns
    WHERE table_schema = current_schema()
      AND table_name <> 'forge_schema_migrations'
    ORDER BY table_name, column_name
  `;
  const actualColumns = new Map<string, string[]>();
  for (const row of columnRows) {
    const names = actualColumns.get(row.table_name) ?? [];
    names.push(row.column_name);
    actualColumns.set(row.table_name, names);
  }
  const expectedColumnEntries = [...expectedColumns].sort(([left], [right]) =>
    left.localeCompare(right),
  );
  const actualColumnEntries = [...actualColumns].sort(([left], [right]) =>
    left.localeCompare(right),
  );
  if (
    JSON.stringify(actualColumnEntries) !==
    JSON.stringify(expectedColumnEntries)
  ) {
    throw new Error("Drizzle columns diverge from migrated PostgreSQL columns");
  }

  const constraintRows = await sql<{ table_name: string; count: number }[]>`
    SELECT c.relname AS table_name, count(*)::integer AS count
    FROM pg_constraint k
    JOIN pg_class c ON c.oid = k.conrelid
    JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE n.nspname = current_schema()
      AND c.relname <> 'forge_schema_migrations'
    GROUP BY c.relname
    ORDER BY c.relname
  `;
  const actualConstraintCounts = Object.fromEntries(
    constraintRows.map((row) => [row.table_name, row.count]),
  );
  const sortedConstraintCounts = (value: Record<string, number>) =>
    Object.entries(value).sort(([left], [right]) => left.localeCompare(right));
  if (
    JSON.stringify(sortedConstraintCounts(actualConstraintCounts)) !==
    JSON.stringify(sortedConstraintCounts(constraintCounts))
  ) {
    throw new Error(
      `PostgreSQL constraints diverge from the schema manifest: ${JSON.stringify(actualConstraintCounts)}`,
    );
  }

  const checkRows = await sql<{ definition: string }[]>`
    SELECT pg_get_constraintdef(k.oid) AS definition
    FROM pg_constraint k
    JOIN pg_class c ON c.oid = k.conrelid
    JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE n.nspname = current_schema()
      AND k.contype = 'c'
    ORDER BY c.relname, k.conname
  `;

  const indexRows = await sql<{ index_name: string }[]>`
    SELECT i.relname AS index_name
    FROM pg_index x
    JOIN pg_class i ON i.oid = x.indexrelid
    JOIN pg_class t ON t.oid = x.indrelid
    JOIN pg_namespace n ON n.oid = t.relnamespace
    WHERE n.nspname = current_schema()
      AND NOT EXISTS (
        SELECT 1 FROM pg_constraint c WHERE c.conindid = i.oid
      )
    ORDER BY i.relname
  `;
  const actualIndexes = indexRows.map((row) => row.index_name);
  if (actualIndexes.length !== nonConstraintIndexes.length) {
    throw new Error("PostgreSQL indexes diverge from the schema manifest");
  }
  const definitions = checkRows
    .map((row) => row.definition.toLowerCase())
    .join("\n");
  for (const required of requiredChecks) {
    if (!definitions.includes(required)) {
      throw new Error(`PostgreSQL check constraint is missing: ${required}`);
    }
  }
  return {
    tables: actualColumns.size,
    columns: columnRows.length,
    constraints: constraintRows.reduce((sum, row) => sum + row.count, 0),
    indexes: indexRows.length,
    checks: checkRows.length,
  };
};
