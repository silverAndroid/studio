import {
  ChildToParentIpcSchema,
  ParentToChildIpcSchema,
} from "@forge/contracts";
import { describe, expect, it } from "vitest";
import { parseChildIpc, parseParentIpc } from "./ipc.js";

const base = {
  protocolVersion: 1 as const,
  messageId: "11111111-1111-4111-8111-111111111111",
  runId: "22222222-2222-4222-8222-222222222222",
  sentAt: "2026-07-10T12:00:00.000Z",
};

describe("IPC parsers", () => {
  it("parses parent messages with the canonical schema", () => {
    const message = {
      ...base,
      type: "session.start" as const,
      sessionId: "33333333-3333-4333-8333-333333333333",
      systemPrompt: "system",
      input: "build",
      resume: false,
    };

    expect(parseParentIpc(message)).toEqual(
      ParentToChildIpcSchema.parse(message),
    );
  });

  it("parses child messages with the canonical schema", () => {
    const message = {
      ...base,
      type: "tool.request" as const,
      requestId: "44444444-4444-4444-8444-444444444444",
      name: "workspace.read",
      input: { path: "src/index.ts" },
    };

    expect(parseChildIpc(message)).toEqual(
      ChildToParentIpcSchema.parse(message),
    );
  });

  it("retains parser-specific errors for canonical validation failures", () => {
    expect(() =>
      parseParentIpc({
        ...base,
        type: "session.shutdown",
        extra: true,
      }),
    ).toThrow("Invalid parent IPC message");
    expect(() =>
      parseChildIpc({
        ...base,
        type: "usage",
        provider: "openrouter",
        model: "model-a",
        inputTokens: -1,
        outputTokens: 0,
        costUsd: 0,
      }),
    ).toThrow("Invalid child IPC message");
  });
});
