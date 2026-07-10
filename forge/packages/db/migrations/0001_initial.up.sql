CREATE TYPE run_state AS ENUM ('queued', 'preparing', 'brainstorming', 'awaiting_input', 'planning', 'awaiting_plan_approval', 'executing', 'verifying', 'succeeded', 'failed', 'stopping', 'stopped', 'retry_wait');
CREATE TYPE issue_kind AS ENUM ('new_repository', 'existing_repository');
CREATE TYPE stack AS ENUM ('tanstack_start', 'android', 'ios', 'kmp', 'ktor', 'cloudflare_workers');
CREATE TYPE prompt_kind AS ENUM ('choice', 'multi_choice', 'text');
CREATE TYPE prompt_status AS ENUM ('pending', 'answered', 'expired', 'cancelled');
CREATE TYPE plan_status AS ENUM ('draft', 'pending', 'approved', 'rejected', 'superseded', 'cancelled');
CREATE TYPE decision AS ENUM ('approve', 'reject', 'revise', 'cancel');
CREATE TYPE approval_status AS ENUM ('pending', 'approved', 'rejected', 'consumed', 'expired');
CREATE TYPE runner_status AS ENUM ('online', 'offline', 'busy', 'draining');
CREATE TYPE job_status AS ENUM ('queued', 'assigned', 'running', 'succeeded', 'failed', 'cancelled', 'lost');
CREATE TYPE preview_status AS ENUM ('starting', 'ready', 'stopping', 'stopped', 'failed');
CREATE TYPE notification_status AS ENUM ('pending', 'delivering', 'delivered', 'failed', 'cancelled');
CREATE TYPE provider_operation_status AS ENUM ('pending', 'running', 'succeeded', 'failed', 'uncertain');

CREATE TABLE workflow_versions (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  version integer NOT NULL UNIQUE CHECK (version > 0),
  source text NOT NULL,
  hash text NOT NULL UNIQUE CHECK (hash ~ '^[a-f0-9]{64}$'),
  valid boolean NOT NULL,
  diagnostics jsonb NOT NULL DEFAULT '[]',
  config jsonb,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE issues (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  provider text NOT NULL,
  external_id text NOT NULL,
  identifier text NOT NULL,
  title text NOT NULL,
  description text NOT NULL DEFAULT '',
  kind issue_kind NOT NULL,
  stack_override stack,
  repository jsonb,
  labels jsonb NOT NULL DEFAULT '[]',
  blocked_by jsonb NOT NULL DEFAULT '[]',
  state text NOT NULL,
  url text NOT NULL,
  provider_updated_at timestamptz NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (provider, external_id),
  UNIQUE (provider, identifier),
  CHECK (kind <> 'existing_repository' OR repository IS NOT NULL),
  CHECK (repository IS NULL OR (
    jsonb_typeof(repository) = 'object'
    AND repository ?& ARRAY['provider', 'owner', 'name', 'cloneUrl']
    AND repository - ARRAY['provider', 'owner', 'name', 'cloneUrl', 'baseRef'] = '{}'::jsonb
    AND jsonb_typeof(repository->'provider') = 'string'
    AND jsonb_typeof(repository->'owner') = 'string'
    AND jsonb_typeof(repository->'name') = 'string'
    AND jsonb_typeof(repository->'cloneUrl') = 'string'
    AND repository->>'provider' IN ('github', 'gitea')
    AND length(btrim(repository->>'owner')) > 0
    AND length(btrim(repository->>'name')) > 0
    AND repository->>'cloneUrl' ~ '^[a-zA-Z][a-zA-Z0-9+.-]*://[^[:space:]]+$'
    AND (NOT repository ? 'baseRef' OR (jsonb_typeof(repository->'baseRef') = 'string' AND length(btrim(repository->>'baseRef')) > 0))
  ))
);

CREATE TABLE workspaces (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  issue_id uuid NOT NULL REFERENCES issues(id),
  path text NOT NULL UNIQUE,
  status text NOT NULL,
  repository_provider text,
  repository_owner text,
  repository_name text,
  base_ref text,
  jj_change_id text,
  revision text,
  content_hash text,
  archived_at timestamptz,
  deleted_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE runs (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  issue_id uuid NOT NULL REFERENCES issues(id),
  workspace_id uuid REFERENCES workspaces(id),
  workflow_version_id uuid REFERENCES workflow_versions(id),
  state run_state NOT NULL DEFAULT 'queued',
  selected_stack stack,
  last_event_sequence bigint NOT NULL DEFAULT 0 CHECK (last_event_sequence BETWEEN 0 AND 9007199254740991),
  retry_count integer NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
  retry_at timestamptz,
  retry_from_state run_state,
  recovery_state jsonb NOT NULL DEFAULT '{}',
  wait_reason text,
  claim_token uuid UNIQUE,
  claimed_by text,
  claimed_at timestamptz,
  claim_expires_at timestamptz,
  started_at timestamptz,
  finished_at timestamptz,
  failure_code text,
  failure_detail text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  CHECK ((claim_token IS NULL AND claimed_by IS NULL AND claimed_at IS NULL AND claim_expires_at IS NULL) OR (claim_token IS NOT NULL AND claimed_by IS NOT NULL AND claimed_at IS NOT NULL AND claim_expires_at IS NOT NULL)),
  CHECK (state <> 'retry_wait' OR (retry_at IS NOT NULL AND retry_from_state IS NOT NULL)),
  CHECK (state NOT IN ('awaiting_input', 'awaiting_plan_approval') OR wait_reason IS NOT NULL)
);

CREATE UNIQUE INDEX runs_one_active_per_issue_idx ON runs (issue_id) WHERE state NOT IN ('succeeded', 'failed', 'stopped');

CREATE TABLE attempts (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  number integer NOT NULL CHECK (number > 0),
  state run_state NOT NULL,
  resume_checkpoint jsonb NOT NULL DEFAULT '{}',
  retry_reason text,
  started_at timestamptz NOT NULL DEFAULT now(),
  finished_at timestamptz,
  UNIQUE (run_id, number)
);

CREATE TABLE sessions (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  attempt_id uuid REFERENCES attempts(id) ON DELETE SET NULL,
  kind text NOT NULL,
  provider text,
  model text,
  external_id text,
  resume_token_ciphertext bytea,
  resume_token_nonce bytea,
  resume_token_key_id text,
  state jsonb NOT NULL DEFAULT '{}',
  started_at timestamptz NOT NULL DEFAULT now(),
  ended_at timestamptz,
  UNIQUE (provider, external_id),
  CHECK ((resume_token_ciphertext IS NULL AND resume_token_nonce IS NULL AND resume_token_key_id IS NULL) OR (resume_token_ciphertext IS NOT NULL AND resume_token_nonce IS NOT NULL AND resume_token_key_id IS NOT NULL AND octet_length(resume_token_ciphertext) >= 16 AND octet_length(resume_token_nonce) >= 12 AND length(btrim(resume_token_key_id)) > 0))
);

CREATE TABLE events (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  sequence bigint NOT NULL CHECK (sequence BETWEEN 1 AND 9007199254740991),
  type text NOT NULL,
  occurred_at timestamptz NOT NULL DEFAULT now(),
  producer text NOT NULL,
  schema_version integer NOT NULL DEFAULT 1 CHECK (schema_version > 0),
  payload jsonb NOT NULL,
  UNIQUE (run_id, sequence)
);

CREATE TABLE messages (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  session_id uuid REFERENCES sessions(id) ON DELETE SET NULL,
  event_id uuid REFERENCES events(id) ON DELETE SET NULL,
  role text NOT NULL,
  kind text NOT NULL DEFAULT 'message',
  content jsonb NOT NULL,
  provider_message_id text,
  input_tokens integer CHECK (input_tokens >= 0),
  output_tokens integer CHECK (output_tokens >= 0),
  cost_usd numeric(18,8) CHECK (cost_usd >= 0),
  created_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (session_id, provider_message_id)
);

CREATE TABLE prompts (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  session_id uuid REFERENCES sessions(id) ON DELETE SET NULL,
  kind prompt_kind NOT NULL,
  question text NOT NULL,
  status prompt_status NOT NULL DEFAULT 'pending',
  allow_free_text boolean NOT NULL DEFAULT false,
  expires_at timestamptz,
  answered_at timestamptz,
  cancelled_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE prompt_options (
  prompt_id uuid NOT NULL REFERENCES prompts(id) ON DELETE CASCADE,
  id text NOT NULL,
  position integer NOT NULL CHECK (position >= 0),
  label text NOT NULL,
  description text,
  PRIMARY KEY (prompt_id, id),
  UNIQUE (prompt_id, position)
);

CREATE TABLE prompt_responses (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  prompt_id uuid NOT NULL UNIQUE REFERENCES prompts(id) ON DELETE CASCADE,
  idempotency_key uuid NOT NULL UNIQUE,
  actor text NOT NULL,
  source text NOT NULL,
  option_ids jsonb NOT NULL DEFAULT '[]',
  text text,
  created_at timestamptz NOT NULL DEFAULT now(),
  CHECK (jsonb_array_length(option_ids) > 0 OR text IS NOT NULL)
);

CREATE TABLE plans (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  version integer NOT NULL CHECK (version > 0),
  status plan_status NOT NULL,
  product_brief text NOT NULL,
  selected_stack stack NOT NULL,
  steps jsonb NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (run_id, version)
);

CREATE TABLE plan_decisions (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  plan_id uuid NOT NULL REFERENCES plans(id) ON DELETE CASCADE,
  decision decision NOT NULL,
  reason text,
  actor text NOT NULL,
  idempotency_key uuid NOT NULL UNIQUE,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX plan_one_terminal_decision_idx ON plan_decisions (plan_id) WHERE decision IN ('approve', 'reject', 'cancel');

CREATE TABLE command_approvals (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  command jsonb NOT NULL,
  command_fingerprint text NOT NULL,
  status approval_status NOT NULL DEFAULT 'pending',
  reason text,
  decision_idempotency_key uuid UNIQUE,
  decided_by text,
  decided_at timestamptz,
  consumed_at timestamptz,
  expires_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (run_id, command_fingerprint, status)
);

CREATE TABLE runners (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  name text NOT NULL,
  status runner_status NOT NULL,
  platform text NOT NULL CHECK (platform = 'darwin'),
  architecture text NOT NULL CHECK (architecture IN ('arm64', 'x64')),
  max_concurrency integer NOT NULL CHECK (max_concurrency > 0),
  protocol_version integer NOT NULL CHECK (protocol_version > 0),
  connection_id uuid UNIQUE,
  recovery_state jsonb NOT NULL DEFAULT '{}',
  last_heartbeat_at timestamptz NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE runner_capabilities (
  runner_id uuid NOT NULL REFERENCES runners(id) ON DELETE CASCADE,
  name text NOT NULL,
  version text,
  attributes jsonb NOT NULL DEFAULT '{}',
  observed_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (runner_id, name)
);

CREATE TABLE runner_jobs (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  runner_id uuid REFERENCES runners(id) ON DELETE SET NULL,
  status job_status NOT NULL DEFAULT 'queued',
  required_capabilities jsonb NOT NULL DEFAULT '[]',
  payload jsonb NOT NULL,
  idempotency_key uuid NOT NULL UNIQUE,
  claim_token uuid UNIQUE,
  claim_expires_at timestamptz,
  offered_at timestamptz,
  started_at timestamptz,
  finished_at timestamptz,
  result_key uuid UNIQUE,
  result jsonb,
  error text,
  recovery_state jsonb NOT NULL DEFAULT '{}',
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  CHECK ((claim_token IS NULL AND claim_expires_at IS NULL) OR (claim_token IS NOT NULL AND claim_expires_at IS NOT NULL)),
  CHECK ((result_key IS NULL AND result IS NULL) OR result_key IS NOT NULL)
);

CREATE UNIQUE INDEX runner_jobs_one_live_claim_idx ON runner_jobs (runner_id, claim_token) WHERE claim_token IS NOT NULL AND status IN ('assigned', 'running');

CREATE TABLE previews (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
  runner_id uuid NOT NULL REFERENCES runners(id),
  job_id uuid REFERENCES runner_jobs(id) ON DELETE SET NULL,
  status preview_status NOT NULL,
  path text NOT NULL,
  upstream_port integer NOT NULL CHECK (upstream_port BETWEEN 1 AND 65535),
  process_state jsonb NOT NULL DEFAULT '{}',
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  expires_at timestamptz,
  UNIQUE (run_id, path)
);

CREATE TABLE notifications (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid REFERENCES runs(id) ON DELETE CASCADE,
  channel text NOT NULL,
  kind text NOT NULL,
  recipient text NOT NULL,
  payload jsonb NOT NULL,
  status notification_status NOT NULL DEFAULT 'pending',
  idempotency_key uuid NOT NULL UNIQUE,
  attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  next_attempt_at timestamptz,
  last_error text,
  external_id text,
  delivered_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (channel, external_id)
);

CREATE TABLE remotes (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id uuid NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  provider text NOT NULL,
  owner text NOT NULL,
  name text NOT NULL,
  clone_url text NOT NULL,
  external_id text,
  default_branch text,
  visibility text NOT NULL,
  state jsonb NOT NULL DEFAULT '{}',
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (provider, owner, name),
  UNIQUE (provider, external_id)
);

CREATE TABLE provider_operations (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  run_id uuid REFERENCES runs(id) ON DELETE CASCADE,
  provider text NOT NULL,
  operation text NOT NULL,
  idempotency_key uuid NOT NULL,
  external_id text,
  status provider_operation_status NOT NULL DEFAULT 'pending',
  request jsonb NOT NULL,
  response jsonb,
  error text,
  attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  next_attempt_at timestamptz,
  reconciliation_after timestamptz,
  started_at timestamptz,
  completed_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (provider, idempotency_key),
  UNIQUE (provider, external_id)
);

CREATE INDEX issues_dashboard_idx ON issues (state, updated_at DESC);
CREATE INDEX issues_reconciliation_idx ON issues (provider, provider_updated_at);
CREATE INDEX workspaces_issue_idx ON workspaces (issue_id, updated_at DESC);
CREATE INDEX runs_dashboard_idx ON runs (state, updated_at DESC);
CREATE INDEX runs_recovery_idx ON runs (state, retry_at, claim_expires_at) WHERE state NOT IN ('succeeded', 'failed', 'stopped');
CREATE INDEX runs_metrics_idx ON runs (finished_at, state) INCLUDE (started_at, retry_count);
CREATE INDEX attempts_run_idx ON attempts (run_id, number DESC);
CREATE INDEX sessions_run_idx ON sessions (run_id, started_at);
CREATE INDEX events_replay_idx ON events (run_id, sequence);
CREATE INDEX events_metrics_idx ON events (type, occurred_at);
CREATE INDEX messages_transcript_idx ON messages (run_id, created_at, id);
CREATE INDEX prompts_waiting_idx ON prompts (status, expires_at) WHERE status = 'pending';
CREATE INDEX plans_run_idx ON plans (run_id, version DESC);
CREATE INDEX command_approvals_waiting_idx ON command_approvals (status, expires_at) WHERE status = 'pending';
CREATE INDEX runners_reconciliation_idx ON runners (status, last_heartbeat_at);
CREATE INDEX runner_capabilities_match_idx ON runner_capabilities (name, version, runner_id);
CREATE INDEX runner_jobs_dispatch_idx ON runner_jobs (status, created_at) WHERE status IN ('queued', 'assigned', 'running', 'lost');
CREATE INDEX runner_jobs_reconciliation_idx ON runner_jobs (status, claim_expires_at, updated_at);
CREATE INDEX previews_dashboard_idx ON previews (run_id, status, updated_at DESC);
CREATE INDEX notifications_delivery_idx ON notifications (status, next_attempt_at) WHERE status IN ('pending', 'failed');
CREATE INDEX provider_operations_reconciliation_idx ON provider_operations (status, reconciliation_after, next_attempt_at) WHERE status IN ('pending', 'running', 'failed', 'uncertain');
CREATE INDEX provider_operations_metrics_idx ON provider_operations (provider, operation, completed_at);
