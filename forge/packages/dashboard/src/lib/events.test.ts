import { afterEach, describe, expect, it, vi } from "vitest";
import { FIXTURE_IDS, FIXTURE_TIME } from "../../../contracts/src/index.ts";
import {
  initialLiveRunState,
  pendingActionCount,
  reduceRunEvent,
  streamRunEvents,
} from "./events";

const event = (
  sequence: number,
  type: string,
  payload: unknown,
  id = `00000000-0000-4000-8000-${String(sequence).padStart(12, "0")}`,
) => ({
  id,
  runId: FIXTURE_IDS.run,
  sequence,
  type,
  occurredAt: FIXTURE_TIME,
  producer: "test",
  schemaVersion: 1,
  payload,
});

afterEach(() => {
  vi.restoreAllMocks();
  vi.useRealTimers();
});

describe("run event reducer", () => {
  it("deduplicates replayed IDs and sequences", () => {
    const summary = event(1, "summary.updated", { content: "Planning" });
    const once = reduceRunEvent(initialLiveRunState, summary);
    expect(reduceRunEvent(once, summary)).toBe(once);
    expect(
      reduceRunEvent(once, {
        ...summary,
        id: "00000000-0000-4000-8000-000000000099",
      }),
    ).toBe(once);
  });

  it("tracks each pending action until its decision arrives", () => {
    const withPrompt = reduceRunEvent(
      initialLiveRunState,
      event(1, "prompt.created", {
        promptId: FIXTURE_IDS.prompt,
        kind: "choice",
        question: "Choose",
      }),
    );
    const withPlan = reduceRunEvent(
      withPrompt,
      event(2, "plan.created", { planId: FIXTURE_IDS.plan, version: 1 }),
    );
    const withCommand = reduceRunEvent(
      withPlan,
      event(3, "command.approval_requested", {
        approvalId: FIXTURE_IDS.approval,
        executable: "pnpm",
        reason: "Outside policy",
      }),
    );
    expect(pendingActionCount(withCommand)).toBe(3);
    const decided = reduceRunEvent(
      withCommand,
      event(4, "prompt.answered", {
        promptId: FIXTURE_IDS.prompt,
        source: "forge",
        actor: "owner",
      }),
    );
    expect(pendingActionCount(decided)).toBe(2);
  });

  it("keeps bounded log and event dedupe history while rejecting replay", () => {
    let state = initialLiveRunState;
    for (let sequence = 1; sequence <= 1005; sequence += 1) {
      state = reduceRunEvent(
        state,
        event(sequence, "log.appended", {
          stream: "stdout",
          content: String(sequence),
          redacted: false,
        }),
      );
    }
    expect(state.logs).toHaveLength(1000);
    expect(state.logs[0]?.content).toBe("6");
    expect(state.eventIds.size).toBe(1000);
    expect(
      reduceRunEvent(state, event(1, "summary.updated", { content: "old" })),
    ).toBe(state);
  });
});

describe("run event stream", () => {
  it("backs off before reconnecting after a clean finite EOF", async () => {
    vi.useFakeTimers();
    const fetchMock = vi
      .spyOn(globalThis, "fetch")
      .mockResolvedValue(new Response(""));
    const controller = new AbortController();
    const running = streamRunEvents(
      FIXTURE_IDS.run,
      () => 0,
      vi.fn(),
      controller.signal,
    );

    await vi.waitFor(() => expect(fetchMock).toHaveBeenCalledOnce());
    await vi.advanceTimersByTimeAsync(999);
    expect(fetchMock).toHaveBeenCalledOnce();
    await vi.advanceTimersByTimeAsync(1);
    await vi.waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(2));

    controller.abort("stop");
    await running;
  });
});
