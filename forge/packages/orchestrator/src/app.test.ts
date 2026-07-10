import { mkdtemp, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { EventEnvelopeSchema, WorkflowDocumentSchema } from "@forge/contracts";
import { describe, expect, it } from "vitest";
import {
  type ApiEvent,
  app,
  createApp,
  type OrchestratorApiControls,
  type OrchestratorApiRepository,
  RunnerSocketHub,
} from "./app.js";
import { type Workflow, WorkflowManager } from "./workflow.js";

const event: ApiEvent = EventEnvelopeSchema.parse({
  id: "00000000-0000-4000-8000-000000000001",
  runId: "00000000-0000-4000-8000-000000000002",
  sequence: 2,
  type: "log.appended",
  occurredAt: "2026-01-01T00:00:00.000Z",
  producer: "orchestrator",
  schemaVersion: 1,
  payload: {
    stream: "stdout",
    content: "hello",
    redacted: false,
  },
});

const repository: OrchestratorApiRepository = {
  async listIssues(cursor) {
    return { items: [{ id: "issue-1" }], nextCursor: cursor ?? null };
  },
  async listRuns() {
    return { items: [{ id: "run-1" }], nextCursor: null };
  },
  async getRun(id) {
    return id === "run-1" ? { id } : null;
  },
  async replayEvents(_runId, after) {
    return after < 2 ? [event] : [];
  },
};

describe("orchestrator API", () => {
  it("reports healthy", async () => {
    const response = await app.request("/health");
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual({
      status: "healthy",
      service: "orchestrator",
    });
  });

  it("serves REST resources and not-found responses", async () => {
    const api = createApp({ repository });
    await expect(
      (await api.request("/api/issues?cursor=abc")).json(),
    ).resolves.toEqual({ items: [{ id: "issue-1" }], nextCursor: "abc" });
    expect((await api.request("/api/runs/missing")).status).toBe(404);
    expect((await api.request("/api/runs/run-1")).status).toBe(200);
  });

  it("validates and delegates mutating REST controls", async () => {
    const received: unknown[] = [];
    const controls: OrchestratorApiControls = {
      async controlRun(_runId, request) {
        received.push(request);
        return {
          run: {
            id: "00000000-0000-4000-8000-000000000002",
            issueId: "00000000-0000-4000-8000-000000000003",
            workspaceId: null,
            state: "queued",
            attempt: 1,
            selectedStack: null,
            startedAt: null,
            finishedAt: null,
            retryAt: null,
            failureCode: null,
            createdAt: "2026-01-01T00:00:00.000Z",
            updatedAt: "2026-01-01T00:00:00.000Z",
          },
          accepted: true,
        };
      },
      async answerPrompt(_promptId, request) {
        received.push(request);
        return { accepted: true };
      },
      async decidePlan(_planId, request) {
        received.push(request);
        return { accepted: true };
      },
      async decideCommandApproval(_approvalId, request) {
        received.push(request);
        return { accepted: true };
      },
    };
    const api = createApp({ controls });
    const response = await api.request("/api/runs/run-1/control", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({
        action: "start",
        idempotencyKey: "00000000-0000-4000-8000-000000000004",
      }),
    });
    expect(response.status).toBe(200);
    expect(received).toHaveLength(1);
    expect(
      (
        await api.request("/api/runs/run-1/control", {
          method: "POST",
          headers: { "content-type": "application/json" },
          body: JSON.stringify({ action: "invalid" }),
        })
      ).status,
    ).toBe(400);
    expect(
      (await createApp().request("/api/runs/run-1/control", { method: "POST" }))
        .status,
    ).toBe(503);
  });

  it("replays SSE after Last-Event-ID", async () => {
    const api = createApp({ repository });
    const response = await api.request("/api/runs/run-1/events", {
      headers: { "Last-Event-ID": "1" },
    });
    expect(response.headers.get("content-type")).toContain("text/event-stream");
    const body = await response.text();
    expect(body).toContain("id: 2");
    expect(body).toContain("event: log.appended");
    expect(
      (
        await api.request("/api/runs/run-1/events", {
          headers: { "Last-Event-ID": "bad" },
        })
      ).status,
    ).toBe(400);
  });

  it("validates replayed events with the canonical envelope", async () => {
    const invalidRepository: OrchestratorApiRepository = {
      ...repository,
      async replayEvents() {
        return [{ ...event, producer: "" } as ApiEvent];
      },
    };
    const response = await createApp({ repository: invalidRepository }).request(
      "/api/runs/run-1/events",
    );
    expect(response.status).toBe(400);
  });

  it("returns a canonical workflow document", async () => {
    const workflow: Workflow = {
      version: 1,
      polling: { intervalMs: 1000, maxConcurrentRuns: 1 },
      retries: {
        maxAttempts: 1,
        initialDelayMs: 1,
        maxDelayMs: 1,
        multiplier: 1,
      },
      stacks: { allowed: ["tanstack_start"] },
      models: {
        allowed: ["openrouter/auto"],
        denied: [],
        requiredCapabilities: [],
        maxFallbacks: 0,
      },
      budgets: {
        maxInputTokens: 1,
        maxOutputTokens: 1,
        maxCostUsd: 1,
        maxDurationMs: 1,
      },
      commands: {
        executables: [],
        packages: [],
        allowApprovalExceptions: false,
        maxArgs: 1,
      },
      hooks: [],
      features: {
        linearWrites: false,
        repositoryWrites: false,
        discord: false,
        honcho: false,
        remoteRunners: false,
        previews: false,
      },
    };
    const root = await mkdtemp(join(tmpdir(), "forge-app-workflow-"));
    const path = join(root, "WORKFLOW.md");
    await writeFile(path, `---\n${JSON.stringify(workflow)}\n---\nRun`);
    const manager = new WorkflowManager(path);
    await manager.load();
    const response = await createApp({ workflow: manager }).request(
      "/api/workflow",
    );
    expect(response.status).toBe(200);
    expect(
      WorkflowDocumentSchema.safeParse(await response.json()).success,
    ).toBe(true);
  });

  it("exposes a WebSocket upgrade shell and socket replacement hub", async () => {
    const api = createApp();
    const response = await api.request("/api/runner/ws");
    expect(response.status).toBe(426);
    expect(response.headers.get("upgrade")).toBe("websocket");
    const closed: number[] = [];
    const sent: string[] = [];
    const hub = new RunnerSocketHub();
    hub.connect({
      id: "runner",
      send() {},
      close(code) {
        closed.push(code);
      },
    });
    hub.connect({
      id: "runner",
      send(message) {
        sent.push(String(message));
      },
      close() {},
    });
    expect(closed).toEqual([4001]);
    expect(hub.send("runner", "job")).toBe(true);
    expect(sent).toEqual(["job"]);
  });
});
