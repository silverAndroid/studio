import type { IssueId, RunId } from "@forge/contracts";
import {
  type ForgeTransaction,
  type PostgresDecisionRepository,
  type PostgresForgeRepository,
  type RedactedJson,
  redactedJson,
  type StoredProviderOperation,
  type StoredRun,
} from "@forge/db";
import { describe, expect, it, vi } from "vitest";
import { PostgresApiControls } from "./postgres-controls.js";

const runId = "10000000-0000-4000-8000-000000000001" as RunId;
const issueId = "20000000-0000-4000-8000-000000000001" as IssueId;
const baseRun: StoredRun = {
  id: runId,
  issueId,
  workspaceId: null,
  state: "queued",
  selectedStack: null,
  retryCount: 0,
  retryAt: null,
  retryFromState: null,
  recoveryState: redactedJson({}),
  waitReason: null,
  startedAt: null,
  finishedAt: null,
  failureCode: null,
  createdAt: new Date("2026-07-10T00:00:00.000Z"),
  updatedAt: new Date("2026-07-10T00:00:00.000Z"),
};

const operation = (response: RedactedJson | null): StoredProviderOperation => ({
  id: "operation-1",
  runId,
  provider: "forge",
  operation: "run_control",
  idempotencyKey: "30000000-0000-4000-8000-000000000001",
  externalId: null,
  status: response ? "succeeded" : "pending",
  request: redactedJson({}),
  response,
  attempts: 0,
  createdAt: new Date("2026-07-10T00:00:00.000Z"),
  updatedAt: new Date("2026-07-10T00:00:00.000Z"),
});

describe("PostgresApiControls", () => {
  it("persists a start transition before acknowledging and deduplicates retries", async () => {
    let run = structuredClone(baseRun);
    let storedResponse: RedactedJson | null = null;
    const appendEvent = vi.fn(async () => ({}) as never);
    const transaction = {
      async beginProviderOperation() {
        return {
          created: storedResponse === null,
          operation: operation(storedResponse),
        };
      },
      async completeProviderOperation(
        _id: string,
        _externalId: string,
        response: RedactedJson,
      ) {
        storedResponse = response;
        return operation(response);
      },
      async getRun() {
        return run;
      },
      async updateRunState(input: { state: StoredRun["state"] }) {
        run = { ...run, state: input.state };
        return run;
      },
      appendEvent,
    } as unknown as ForgeTransaction;
    const repository = {
      transaction: async <T>(work: (value: ForgeTransaction) => Promise<T>) =>
        work(transaction),
    } as PostgresForgeRepository;
    const controls = new PostgresApiControls(
      repository,
      {} as PostgresDecisionRepository,
    );
    const request = {
      action: "start",
      expectedState: "queued",
      idempotencyKey: "30000000-0000-4000-8000-000000000001",
    };

    await expect(controls.controlRun(runId, request)).resolves.toMatchObject({
      run: { state: "preparing" },
      accepted: true,
    });
    await expect(controls.controlRun(runId, request)).resolves.toMatchObject({
      run: { state: "preparing" },
      accepted: false,
    });
    expect(appendEvent).toHaveBeenCalledTimes(1);
  });

  it("delegates plan and command decisions with the configured actor", async () => {
    const decidePlan = vi.fn(async (input) => input);
    const decideCommandApproval = vi.fn(async (input) => input);
    const controls = new PostgresApiControls(
      {} as PostgresForgeRepository,
      {
        decidePlan,
        decideCommandApproval,
      } as unknown as PostgresDecisionRepository,
      "member@example.com",
    );
    await controls.decidePlan("40000000-0000-4000-8000-000000000001", {
      decision: "approve",
      expectedVersion: 1,
      idempotencyKey: "50000000-0000-4000-8000-000000000001",
    });
    await controls.decideCommandApproval(
      "60000000-0000-4000-8000-000000000001",
      {
        decision: "reject",
        idempotencyKey: "70000000-0000-4000-8000-000000000001",
      },
    );
    expect(decidePlan).toHaveBeenCalledWith(
      expect.objectContaining({ actor: "member@example.com" }),
    );
    expect(decideCommandApproval).toHaveBeenCalledWith(
      expect.objectContaining({ actor: "member@example.com" }),
    );
  });
});
