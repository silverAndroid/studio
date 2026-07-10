import {
  type EventEnvelope,
  IssueIdSchema,
  IssuePageSchema,
  IssueSchema,
  RunIdSchema,
  RunPageSchema,
  RunSchema,
} from "@forge/contracts";
import type { ForgeRepository, StoredIssue, StoredRun } from "@forge/db";
import type { OrchestratorApiRepository } from "./app.js";

const issueResponse = (issue: StoredIssue) =>
  IssueSchema.parse({
    id: issue.id,
    externalId: issue.externalId,
    identifier: issue.identifier,
    title: issue.title,
    description: issue.description,
    kind: issue.kind,
    ...(issue.stackOverride ? { stackOverride: issue.stackOverride } : {}),
    ...(issue.repository ? { repository: issue.repository } : {}),
    labels: issue.labels,
    blockedBy: issue.blockedBy,
    state: issue.state,
    url: issue.url,
    createdAt: issue.createdAt.toISOString(),
    updatedAt: issue.updatedAt.toISOString(),
  });

export const runResponse = (run: StoredRun) =>
  RunSchema.parse({
    id: run.id,
    issueId: run.issueId,
    workspaceId: run.workspaceId,
    state: run.state,
    attempt: run.retryCount + 1,
    selectedStack: run.selectedStack,
    startedAt: run.startedAt?.toISOString() ?? null,
    finishedAt: run.finishedAt?.toISOString() ?? null,
    retryAt: run.retryAt?.toISOString() ?? null,
    failureCode: run.failureCode,
    createdAt: run.createdAt.toISOString(),
    updatedAt: run.updatedAt.toISOString(),
  });

export class PostgresApiRepository implements OrchestratorApiRepository {
  constructor(private readonly repository: ForgeRepository) {}

  async listIssues(cursor?: string) {
    const result = await this.repository.listIssues(
      cursor === undefined ? undefined : IssueIdSchema.parse(cursor),
    );
    return IssuePageSchema.parse({
      items: result.items.map(issueResponse),
      nextCursor: result.nextCursor,
    });
  }

  async listRuns(cursor?: string) {
    const result = await this.repository.listRuns(
      cursor === undefined ? undefined : RunIdSchema.parse(cursor),
    );
    return RunPageSchema.parse({
      items: result.items.map(runResponse),
      nextCursor: result.nextCursor,
    });
  }

  async getRun(id: string) {
    const run = await this.repository.getRun(RunIdSchema.parse(id));
    return run ? runResponse(run) : null;
  }

  async replayEvents(
    runId: string,
    afterSequence: number,
  ): Promise<EventEnvelope[]> {
    return this.repository.replayEvents(
      RunIdSchema.parse(runId),
      afterSequence,
    );
  }
}
