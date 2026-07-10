import {
  buildIssue,
  buildRun,
  buildRunner,
  CommandApprovalSchema,
  DEFAULT_WORKFLOW,
  FIXTURE_HASH,
  FIXTURE_IDS,
  FIXTURE_TIME,
  FileEntrySchema,
  MetricsSchema,
  PlanSchema,
  PreviewSchema,
  PromptSchema,
  RunnerIdSchema,
  WorkflowDocumentSchema,
  WorkspaceDiffSchema,
  WorkspaceIdSchema,
} from "../../../contracts/src/index.ts";

export const issue = buildIssue();
export const run = buildRun({
  state: "awaiting_plan_approval",
  workspaceId: WorkspaceIdSchema.parse(FIXTURE_IDS.workspace),
  selectedStack: "tanstack_start",
  startedAt: FIXTURE_TIME,
});
export const prompt = PromptSchema.parse({
  id: FIXTURE_IDS.prompt,
  runId: FIXTURE_IDS.run,
  kind: "choice",
  question: "Which persistence approach should the app use?",
  options: [
    { id: "sqlite", label: "SQLite", description: "Local-first and portable" },
    {
      id: "postgres",
      label: "PostgreSQL",
      description: "Hosted and collaborative",
    },
  ],
  status: "pending",
  allowFreeText: true,
  createdAt: FIXTURE_TIME,
  answeredAt: null,
});
export const plan = PlanSchema.parse({
  id: FIXTURE_IDS.plan,
  runId: FIXTURE_IDS.run,
  version: 1,
  status: "pending",
  productBrief:
    "A focused, keyboard-friendly todo application with durable storage.",
  selectedStack: "tanstack_start",
  steps: [
    {
      id: "model",
      title: "Model tasks",
      description: "Define task data and validation.",
      dependsOn: [],
    },
    {
      id: "ui",
      title: "Build the interface",
      description: "Add accessible task controls.",
      dependsOn: ["model"],
    },
    {
      id: "verify",
      title: "Verify behavior",
      description: "Run tests and production build.",
      dependsOn: ["ui"],
    },
  ],
  createdAt: FIXTURE_TIME,
});
export const approval = CommandApprovalSchema.parse({
  id: FIXTURE_IDS.approval,
  runId: FIXTURE_IDS.run,
  command: {
    executable: "pnpm",
    args: ["dlx", "create-start@latest"],
    cwd: ".",
    envKeys: [],
    reason: "The scaffolder package is outside the default allowlist.",
  },
  status: "pending",
  decidedBy: null,
  decidedAt: null,
  createdAt: FIXTURE_TIME,
});
export const files = [
  FileEntrySchema.parse({
    path: "src",
    kind: "directory",
    size: 0,
    sha256: null,
  }),
  FileEntrySchema.parse({
    path: "src/routes/index.tsx",
    kind: "file",
    size: 1482,
    sha256: FIXTURE_HASH,
  }),
  FileEntrySchema.parse({
    path: "package.json",
    kind: "file",
    size: 624,
    sha256: FIXTURE_HASH,
  }),
];
export const diff = WorkspaceDiffSchema.parse({
  workspaceId: FIXTURE_IDS.workspace,
  revision: "vuwxqkts",
  files: [
    {
      path: "src/routes/index.tsx",
      status: "added",
      patch: "+export function TodoApp() {\n+  return <main>Todo</main>;\n+}",
      additions: 3,
      deletions: 0,
      truncated: false,
    },
  ],
});
export const workflow = WorkflowDocumentSchema.parse({
  id: "00000000-0000-4000-8000-000000000014",
  version: 4,
  source: JSON.stringify(DEFAULT_WORKFLOW, null, 2),
  hash: FIXTURE_HASH,
  valid: true,
  createdAt: FIXTURE_TIME,
});
export const runners = [
  buildRunner(),
  buildRunner({
    id: RunnerIdSchema.parse("00000000-0000-4000-8000-000000000015"),
    name: "remote-studio",
    status: "busy",
    activeJobs: 1,
    capabilities: [{ name: "xcode", version: "18.0", attributes: {} }],
  }),
];
export const metrics = MetricsSchema.parse({
  windowStart: "2026-07-03T12:00:00.000Z",
  windowEnd: FIXTURE_TIME,
  runs: 12,
  succeeded: 9,
  failed: 2,
  averageDurationMs: 482000,
  retries: 3,
  inputTokens: 184000,
  outputTokens: 42000,
  costUsd: 6.84,
  byProvider: { openrouter: { requests: 34, tokens: 226000, costUsd: 6.84 } },
});
export const preview = PreviewSchema.parse({
  id: FIXTURE_IDS.preview,
  runId: FIXTURE_IDS.run,
  runnerId: FIXTURE_IDS.runner,
  status: "ready",
  path: `/preview/${FIXTURE_IDS.preview}/`,
  upstreamPort: 4173,
  createdAt: FIXTURE_TIME,
  expiresAt: null,
});
export const output = [
  {
    stream: "system",
    content: "Workspace prepared at workspaces/FORGE-1-todo-app",
  },
  { stream: "stdout", content: "Generated TanStack Start project" },
  { stream: "stdout", content: "Waiting for plan approval" },
] as const;
