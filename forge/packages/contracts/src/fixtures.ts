import type { z } from "zod";
import { IssueSchema, RunnerSchema, RunSchema } from "./api.js";
import { type EventEnvelope, EventEnvelopeSchema } from "./events.js";

export const FIXTURE_IDS = {
  issue: "00000000-0000-4000-8000-000000000001",
  run: "00000000-0000-4000-8000-000000000002",
  workspace: "00000000-0000-4000-8000-000000000003",
  event: "00000000-0000-4000-8000-000000000004",
  runner: "00000000-0000-4000-8000-000000000005",
  job: "00000000-0000-4000-8000-000000000006",
  prompt: "00000000-0000-4000-8000-000000000007",
  plan: "00000000-0000-4000-8000-000000000008",
  approval: "00000000-0000-4000-8000-000000000009",
  session: "00000000-0000-4000-8000-000000000010",
  preview: "00000000-0000-4000-8000-000000000011",
  artifact: "00000000-0000-4000-8000-000000000012",
  command: "00000000-0000-4000-8000-000000000013",
} as const;
export const FIXTURE_TIME = "2026-07-10T12:00:00.000Z";
export const FIXTURE_HASH =
  "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

type Issue = z.infer<typeof IssueSchema>;
type Run = z.infer<typeof RunSchema>;
type Runner = z.infer<typeof RunnerSchema>;

export const buildIssue = (overrides: Partial<Issue> = {}): Issue =>
  IssueSchema.parse({
    id: FIXTURE_IDS.issue,
    externalId: "linear-issue-1",
    identifier: "FORGE-1",
    title: "Build a todo app",
    description: "Create a deterministic todo app",
    kind: "new_repository",
    labels: ["forge"],
    blockedBy: [],
    state: "Todo",
    url: "https://linear.example/FORGE-1",
    createdAt: FIXTURE_TIME,
    updatedAt: FIXTURE_TIME,
    ...overrides,
  });

export const buildRun = (overrides: Partial<Run> = {}): Run =>
  RunSchema.parse({
    id: FIXTURE_IDS.run,
    issueId: FIXTURE_IDS.issue,
    workspaceId: null,
    state: "queued",
    attempt: 1,
    selectedStack: null,
    startedAt: null,
    finishedAt: null,
    retryAt: null,
    failureCode: null,
    createdAt: FIXTURE_TIME,
    updatedAt: FIXTURE_TIME,
    ...overrides,
  });

export const buildEvent = (
  overrides: Partial<EventEnvelope> = {},
): EventEnvelope =>
  EventEnvelopeSchema.parse({
    id: FIXTURE_IDS.event,
    runId: FIXTURE_IDS.run,
    sequence: 1,
    type: "summary.updated",
    occurredAt: FIXTURE_TIME,
    producer: "fixture",
    schemaVersion: 1,
    payload: { content: "Preparing" },
    ...overrides,
  });

export const buildRunner = (overrides: Partial<Runner> = {}): Runner =>
  RunnerSchema.parse({
    id: FIXTURE_IDS.runner,
    name: "fixture-mac",
    status: "online",
    platform: "darwin",
    architecture: "arm64",
    capabilities: [{ name: "node", version: "24.18.0", attributes: {} }],
    maxConcurrency: 2,
    activeJobs: 0,
    lastHeartbeatAt: FIXTURE_TIME,
    ...overrides,
  });
