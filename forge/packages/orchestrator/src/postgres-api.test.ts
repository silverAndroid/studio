import type { IssueId, RunId } from "@forge/contracts";
import type { ForgeRepository, StoredIssue, StoredRun } from "@forge/db";
import { describe, expect, it } from "vitest";
import { PostgresApiRepository } from "./postgres-api.js";

const issue: StoredIssue = {
  id: "10000000-0000-4000-8000-000000000001" as IssueId,
  provider: "linear",
  externalId: "linear-1",
  identifier: "FOR-1",
  title: "Build Forge",
  description: "Ship the vertical slice",
  kind: "new_repository",
  labels: ["forge"],
  blockedBy: [],
  state: "Todo",
  url: "https://linear.example/FOR-1",
  providerUpdatedAt: new Date("2026-07-10T00:00:00.000Z"),
  createdAt: new Date("2026-07-10T00:00:00.000Z"),
  updatedAt: new Date("2026-07-10T00:00:01.000Z"),
};

const run: StoredRun = {
  id: "20000000-0000-4000-8000-000000000001" as RunId,
  issueId: issue.id,
  workspaceId: null,
  state: "queued",
  selectedStack: null,
  retryCount: 1,
  retryAt: null,
  retryFromState: null,
  recoveryState: {} as StoredRun["recoveryState"],
  waitReason: null,
  startedAt: null,
  finishedAt: null,
  failureCode: null,
  createdAt: new Date("2026-07-10T00:00:00.000Z"),
  updatedAt: new Date("2026-07-10T00:00:01.000Z"),
};

const repository = {
  async listIssues() {
    return { items: [issue], nextCursor: null };
  },
  async listRuns() {
    return { items: [run], nextCursor: null };
  },
  async getRun(id: RunId) {
    return id === run.id ? run : null;
  },
  async replayEvents() {
    return [];
  },
} as unknown as ForgeRepository;

describe("PostgresApiRepository", () => {
  it("maps stored issues and runs to strict API contracts", async () => {
    const api = new PostgresApiRepository(repository);
    await expect(api.listIssues()).resolves.toMatchObject({
      items: [{ id: issue.id, identifier: "FOR-1" }],
      nextCursor: null,
    });
    await expect(api.listRuns()).resolves.toMatchObject({
      items: [{ id: run.id, attempt: 2 }],
      nextCursor: null,
    });
    await expect(api.getRun(run.id)).resolves.toMatchObject({ id: run.id });
  });

  it("rejects malformed cursors and identifiers", async () => {
    const api = new PostgresApiRepository(repository);
    await expect(api.listIssues("invalid")).rejects.toThrow();
    await expect(api.listRuns("invalid")).rejects.toThrow();
    await expect(api.getRun("invalid")).rejects.toThrow();
  });
});
