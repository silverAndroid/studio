import {
  buildEvent,
  buildIssue,
  buildRun,
  EventEnvelopeSchema,
  FIXTURE_IDS,
  IssueIdSchema,
  IssueSchema,
  PromptSchema,
  RelativePathSchema,
  RunSchema,
} from "@forge/contracts";
import { describe, expect, it } from "vitest";

describe("API runtime schemas", () => {
  it("round-trips issues, runs, and events through JSON", () => {
    for (const [schema, value] of [
      [IssueSchema, buildIssue()],
      [RunSchema, buildRun()],
      [EventEnvelopeSchema, buildEvent()],
    ] as const) {
      expect(schema.parse(JSON.parse(JSON.stringify(value)))).toEqual(value);
    }
  });

  it("rejects malformed and unbranded ID inputs at runtime", () => {
    expect(IssueIdSchema.safeParse("issue-1").success).toBe(false);
    expect(IssueIdSchema.safeParse(FIXTURE_IDS.issue).success).toBe(true);
  });

  it("rejects unknown object keys", () => {
    expect(
      IssueSchema.safeParse({ ...buildIssue(), secret: "leak" }).success,
    ).toBe(false);
  });

  it("requires repository details for existing repository issues", () => {
    expect(
      IssueSchema.safeParse({ ...buildIssue(), kind: "existing_repository" })
        .success,
    ).toBe(false);
  });

  it("confines workspace paths", () => {
    for (const invalid of [
      "../secret",
      "/etc/passwd",
      "src//file.ts",
      "src\\file.ts",
      "src/../file.ts",
    ]) {
      expect(RelativePathSchema.safeParse(invalid).success).toBe(false);
    }
    expect(RelativePathSchema.parse("src/file.ts")).toBe("src/file.ts");
  });

  it("enforces prompt shape by kind", () => {
    const base = {
      id: FIXTURE_IDS.prompt,
      runId: FIXTURE_IDS.run,
      question: "Choose a stack",
      status: "pending",
      allowFreeText: false,
      createdAt: "2026-07-10T12:00:00.000Z",
      answeredAt: null,
    };
    expect(
      PromptSchema.safeParse({ ...base, kind: "choice", options: [] }).success,
    ).toBe(false);
    expect(
      PromptSchema.safeParse({
        ...base,
        kind: "text",
        options: [{ id: "one", label: "One" }],
      }).success,
    ).toBe(false);
    expect(
      PromptSchema.safeParse({
        ...base,
        kind: "choice",
        options: [{ id: "one", label: "One" }],
      }).success,
    ).toBe(true);
  });
});
