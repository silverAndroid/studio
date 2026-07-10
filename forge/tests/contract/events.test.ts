import {
  assertMonotonicRunEvents,
  buildEvent,
  EventEnvelopeSchema,
  FIXTURE_IDS,
  FIXTURE_TIME,
  MAX_EVENT_SEQUENCE,
  parseLastEventId,
  RunIdSchema,
  selectReplayEvents,
  toSseEvent,
} from "@forge/contracts";
import { describe, expect, it } from "vitest";

const payloads = {
  "run.state_changed": { from: "queued", to: "preparing" },
  "message.created": {
    messageId: "00000000-0000-4000-8000-000000000030",
    role: "assistant",
    content: "Working",
  },
  "summary.updated": { content: "Preparing" },
  "prompt.created": {
    promptId: FIXTURE_IDS.prompt,
    kind: "choice",
    question: "Choose one",
  },
  "prompt.answered": {
    promptId: FIXTURE_IDS.prompt,
    source: "forge",
    actor: "user",
  },
  "plan.created": { planId: FIXTURE_IDS.plan, version: 1 },
  "plan.decided": {
    planId: FIXTURE_IDS.plan,
    decision: "approve",
    actor: "user",
  },
  "command.approval_requested": {
    approvalId: FIXTURE_IDS.approval,
    executable: "pnpm",
    reason: "Run build",
  },
  "command.approval_decided": {
    approvalId: FIXTURE_IDS.approval,
    decision: "approve",
    actor: "user",
  },
  "tool.started": {
    requestId: "00000000-0000-4000-8000-000000000031",
    name: "read_file",
  },
  "tool.completed": {
    requestId: "00000000-0000-4000-8000-000000000031",
    name: "read_file",
    ok: true,
  },
  "usage.recorded": {
    provider: "openrouter",
    model: "auto",
    inputTokens: 10,
    outputTokens: 5,
    costUsd: 0.01,
  },
  "runner.job_updated": {
    jobId: FIXTURE_IDS.job,
    status: "running",
    runnerId: FIXTURE_IDS.runner,
  },
  "preview.updated": {
    previewId: FIXTURE_IDS.preview,
    status: "ready",
    path: "/preview",
  },
  "log.appended": { stream: "stdout", content: "done", redacted: false },
} as const;

const envelope = (
  type: keyof typeof payloads,
  payload: unknown,
  sequence = 1,
  runId = FIXTURE_IDS.run,
) => ({
  id: FIXTURE_IDS.event,
  runId,
  sequence,
  type,
  occurredAt: FIXTURE_TIME,
  producer: "test",
  schemaVersion: 1,
  payload,
});

describe("typed event envelopes", () => {
  it.each(
    Object.entries(payloads),
  )("accepts the %s payload and rejects a mismatched payload", (type, payload) => {
    expect(
      EventEnvelopeSchema.safeParse(
        envelope(type as keyof typeof payloads, payload),
      ).success,
    ).toBe(true);
    expect(
      EventEnvelopeSchema.safeParse(
        envelope(type as keyof typeof payloads, { unexpected: true }),
      ).success,
    ).toBe(false);
  });

  it("rejects a valid payload belonging to a different event type", () => {
    expect(
      EventEnvelopeSchema.safeParse(
        envelope("summary.updated", payloads["usage.recorded"]),
      ).success,
    ).toBe(false);
  });

  it("rejects illegal state transition payloads", () => {
    expect(
      EventEnvelopeSchema.safeParse(
        envelope("run.state_changed", { from: "queued", to: "succeeded" }),
      ).success,
    ).toBe(false);
  });
});

describe("append-only event replay", () => {
  it("selects events strictly after Last-Event-ID in sequence order", () => {
    const events = [
      buildEvent({ sequence: 3 }),
      buildEvent({ sequence: 1 }),
      buildEvent({ sequence: 2 }),
    ];
    expect(
      selectReplayEvents(events, "1").map((event) => event.sequence),
    ).toEqual([2, 3]);
  });

  it("deduplicates replayed events by per-run sequence with last value winning", () => {
    const events = [
      buildEvent({ sequence: 2, payload: { content: "old" } }),
      buildEvent({ sequence: 2, payload: { content: "new" } }),
    ];
    expect(selectReplayEvents(events, null)).toEqual([
      buildEvent({ sequence: 2, payload: { content: "new" } }),
    ]);
  });

  it("rejects mixed-run replay input before sequence deduplication", () => {
    const otherRunId = RunIdSchema.parse(
      "00000000-0000-4000-8000-000000000099",
    );
    expect(() =>
      selectReplayEvents([
        buildEvent({ sequence: 1 }),
        buildEvent({ runId: otherRunId, sequence: 1 }),
      ]),
    ).toThrow("exactly one run");
  });

  it("rejects malformed and unsafe Last-Event-ID values", () => {
    expect(parseLastEventId(undefined)).toBe(0);
    expect(parseLastEventId("0")).toBe(0);
    expect(parseLastEventId(String(MAX_EVENT_SEQUENCE))).toBe(
      MAX_EVENT_SEQUENCE,
    );
    for (const invalid of [
      "-1",
      "1.5",
      "event-1",
      " 1",
      String(MAX_EVENT_SEQUENCE + 1),
    ])
      expect(() => parseLastEventId(invalid)).toThrow();
  });

  it("rejects unsafe event sequences at parse and SSE boundaries", () => {
    expect(
      EventEnvelopeSchema.safeParse(
        envelope(
          "summary.updated",
          payloads["summary.updated"],
          MAX_EVENT_SEQUENCE,
        ),
      ).success,
    ).toBe(true);
    const unsafe = { ...buildEvent(), sequence: MAX_EVENT_SEQUENCE + 1 };
    expect(EventEnvelopeSchema.safeParse(unsafe).success).toBe(false);
    expect(() => toSseEvent(unsafe as never)).toThrow();
  });

  it("enforces monotonic sequences independently per run", () => {
    expect(() =>
      assertMonotonicRunEvents([
        buildEvent({ sequence: 1 }),
        buildEvent({ sequence: 2 }),
      ]),
    ).not.toThrow();
    expect(() =>
      assertMonotonicRunEvents([
        buildEvent({ sequence: 2 }),
        buildEvent({ sequence: 2 }),
      ]),
    ).toThrow("Non-monotonic");
  });

  it("serializes an SSE record with sequence as id", () => {
    const event = buildEvent();
    const record = toSseEvent(event);
    expect(record.id).toBe("1");
    expect(record.event).toBe("summary.updated");
    expect(EventEnvelopeSchema.parse(JSON.parse(record.data))).toEqual(event);
  });
});
