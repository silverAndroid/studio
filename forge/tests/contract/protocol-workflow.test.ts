import {
  ChildToParentIpcSchema,
  DEFAULT_WORKFLOW,
  diagnoseWorkflow,
  FIXTURE_HASH,
  FIXTURE_IDS,
  FIXTURE_TIME,
  OrchestratorRunnerFrameSchema,
  ParentToChildIpcSchema,
  RUNNER_PROTOCOL_VERSION,
  RunnerOrchestratorFrameSchema,
  WorkflowSchema,
} from "@forge/contracts";
import { describe, expect, it } from "vitest";

const frameBase = {
  protocolVersion: RUNNER_PROTOCOL_VERSION,
  frameId: "00000000-0000-4000-8000-000000000020",
  sentAt: FIXTURE_TIME,
};
const ipcBase = {
  protocolVersion: 1,
  messageId: "00000000-0000-4000-8000-000000000021",
  runId: FIXTURE_IDS.run,
  sentAt: FIXTURE_TIME,
};

describe("process and runner protocols", () => {
  it("round-trips typed child process IPC", () => {
    const outgoing = {
      ...ipcBase,
      type: "session.cancel",
      reason: "User requested stop",
    };
    const incoming = {
      ...ipcBase,
      type: "usage",
      provider: "openrouter",
      model: "auto",
      inputTokens: 10,
      outputTokens: 5,
      costUsd: 0.01,
    };
    expect(
      ParentToChildIpcSchema.parse(JSON.parse(JSON.stringify(outgoing))),
    ).toEqual(outgoing);
    expect(
      ChildToParentIpcSchema.parse(JSON.parse(JSON.stringify(incoming))),
    ).toEqual(incoming);
  });

  it("rejects unsupported IPC and runner protocol versions", () => {
    expect(
      ParentToChildIpcSchema.safeParse({
        ...ipcBase,
        protocolVersion: 2,
        type: "session.shutdown",
      }).success,
    ).toBe(false);
    expect(
      OrchestratorRunnerFrameSchema.safeParse({
        ...frameBase,
        protocolVersion: 2,
        type: "job.cancel",
        jobId: FIXTURE_IDS.job,
        reason: "stop",
      }).success,
    ).toBe(false);
  });

  it("validates runner capabilities and heartbeat frames", () => {
    const hello = {
      ...frameBase,
      type: "hello",
      runnerId: FIXTURE_IDS.runner,
      name: "mac-mini",
      platform: "darwin",
      architecture: "arm64",
      capabilities: [{ name: "xcode", version: "18", attributes: {} }],
      maxConcurrency: 2,
    };
    expect(RunnerOrchestratorFrameSchema.parse(hello)).toEqual(hello);
    expect(
      RunnerOrchestratorFrameSchema.safeParse({ ...hello, platform: "linux" })
        .success,
    ).toBe(false);
  });

  it("validates sync hashes, command limits, and preview tunnels", () => {
    const sync = {
      ...frameBase,
      type: "sync.chunk",
      jobId: FIXTURE_IDS.job,
      sha256: FIXTURE_HASH,
      offset: 0,
      data: "Zm9v",
      final: true,
    };
    const tunnel = {
      ...frameBase,
      type: "preview.tunnel_data",
      previewId: FIXTURE_IDS.preview,
      streamId: "00000000-0000-4000-8000-000000000022",
      data: "Zm9v",
      end: true,
    };
    expect(OrchestratorRunnerFrameSchema.safeParse(sync).success).toBe(true);
    expect(
      OrchestratorRunnerFrameSchema.safeParse({ ...sync, sha256: "bad" })
        .success,
    ).toBe(false);
    expect(RunnerOrchestratorFrameSchema.safeParse(tunnel).success).toBe(true);
  });
});

describe("WORKFLOW contracts", () => {
  it("keeps runtime-valid defaults and round-trips JSON", () => {
    expect(
      WorkflowSchema.parse(JSON.parse(JSON.stringify(DEFAULT_WORKFLOW))),
    ).toEqual(DEFAULT_WORKFLOW);
  });

  it("returns path-aware diagnostics", () => {
    const diagnostics = diagnoseWorkflow({
      ...DEFAULT_WORKFLOW,
      retries: {
        ...DEFAULT_WORKFLOW.retries,
        initialDelayMs: 1000,
        maxDelayMs: 10,
      },
    });
    expect(diagnostics).toContainEqual(
      expect.objectContaining({
        severity: "error",
        path: ["retries", "maxDelayMs"],
      }),
    );
  });

  it("requires capability names only for capability hooks", () => {
    const hook = {
      name: "build",
      target: "capability",
      command: ["pnpm", "build"],
      cwd: ".",
      timeoutMs: 1000,
    };
    expect(
      WorkflowSchema.safeParse({ ...DEFAULT_WORKFLOW, hooks: [hook] }).success,
    ).toBe(false);
    expect(
      WorkflowSchema.safeParse({
        ...DEFAULT_WORKFLOW,
        hooks: [{ ...hook, capability: "node" }],
      }).success,
    ).toBe(true);
  });
});
