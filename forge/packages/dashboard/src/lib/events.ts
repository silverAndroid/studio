import { EventEnvelopeSchema } from "../../../contracts/src/index.ts";
import type { EventEnvelope } from "./client";

export type LiveRunState = {
  lastSequence: number;
  eventIds: ReadonlySet<string>;
  summary: string;
  state: string | null;
  logs: readonly { stream: string; content: string; redacted: boolean }[];
  pendingPrompts: ReadonlySet<string>;
  pendingPlans: ReadonlySet<string>;
  pendingCommands: ReadonlySet<string>;
  reconnects: number;
};

export const initialLiveRunState: LiveRunState = {
  lastSequence: 0,
  eventIds: new Set(),
  summary: "",
  state: null,
  logs: [],
  pendingPrompts: new Set(),
  pendingPlans: new Set(),
  pendingCommands: new Set(),
  reconnects: 0,
};

const MAX_EVENT_IDS = 1000;
const MAX_PARTIAL_SSE_FRAME_LENGTH = 1024 * 1024;

const add = (values: ReadonlySet<string>, value: string) =>
  new Set([...values, value]);
const addEventId = (values: ReadonlySet<string>, value: string) => {
  const next = new Set(values);
  next.add(value);
  while (next.size > MAX_EVENT_IDS) {
    const oldest = next.values().next().value;
    if (oldest === undefined) break;
    next.delete(oldest);
  }
  return next;
};
const remove = (values: ReadonlySet<string>, value: string) => {
  const next = new Set(values);
  next.delete(value);
  return next;
};

export const reduceRunEvent = (
  current: LiveRunState,
  input: unknown,
): LiveRunState => {
  const event = EventEnvelopeSchema.parse(input) as EventEnvelope;
  if (current.eventIds.has(event.id) || event.sequence <= current.lastSequence)
    return current;
  const next: LiveRunState = {
    ...current,
    lastSequence: event.sequence,
    eventIds: addEventId(current.eventIds, event.id),
  };
  switch (event.type) {
    case "run.state_changed":
      return { ...next, state: event.payload.to };
    case "summary.updated":
      return { ...next, summary: event.payload.content };
    case "log.appended":
      return { ...next, logs: [...current.logs, event.payload].slice(-1000) };
    case "prompt.created":
      return {
        ...next,
        pendingPrompts: add(current.pendingPrompts, event.payload.promptId),
      };
    case "prompt.answered":
      return {
        ...next,
        pendingPrompts: remove(current.pendingPrompts, event.payload.promptId),
      };
    case "plan.created":
      return {
        ...next,
        pendingPlans: add(current.pendingPlans, event.payload.planId),
      };
    case "plan.decided":
      return {
        ...next,
        pendingPlans: remove(current.pendingPlans, event.payload.planId),
      };
    case "command.approval_requested":
      return {
        ...next,
        pendingCommands: add(current.pendingCommands, event.payload.approvalId),
      };
    case "command.approval_decided":
      return {
        ...next,
        pendingCommands: remove(
          current.pendingCommands,
          event.payload.approvalId,
        ),
      };
    default:
      return next;
  }
};

export const pendingActionCount = (state: LiveRunState) =>
  state.pendingPrompts.size +
  state.pendingPlans.size +
  state.pendingCommands.size;

const delay = (milliseconds: number, signal: AbortSignal) =>
  new Promise<void>((resolve, reject) => {
    const onAbort = () => {
      clearTimeout(timer);
      reject(signal.reason);
    };
    const timer = setTimeout(() => {
      signal.removeEventListener("abort", onAbort);
      resolve();
    }, milliseconds);
    if (signal.aborted) onAbort();
    else signal.addEventListener("abort", onAbort, { once: true });
  });

const consumeSse = async (
  response: Response,
  onEvent: (value: unknown) => void,
) => {
  if (!response.body) throw new Error("Event stream has no body");
  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer = "";
  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += value;
    const frames = buffer.split(/\r?\n\r?\n/);
    buffer = frames.pop() ?? "";
    if (buffer.length > MAX_PARTIAL_SSE_FRAME_LENGTH)
      throw new Error("Event stream frame exceeds maximum size");
    for (const frame of frames) {
      const data = frame
        .split(/\r?\n/)
        .filter((line) => line.startsWith("data:"))
        .map((line) => line.slice(5).trimStart())
        .join("\n");
      if (data) onEvent(JSON.parse(data));
    }
  }
};

export const streamRunEvents = async (
  runId: string,
  getLastSequence: () => number,
  onEvent: (value: unknown) => void,
  signal: AbortSignal,
) => {
  let attempt = 0;
  while (!signal.aborted) {
    try {
      const response = await fetch(`/events/${encodeURIComponent(runId)}`, {
        headers: {
          Accept: "text/event-stream",
          "Last-Event-ID": String(getLastSequence()),
        },
        signal,
      });
      if (!response.ok)
        throw new Error(`Event stream returned ${response.status}`);
      attempt = 0;
      await consumeSse(response, onEvent);
    } catch {
      if (signal.aborted) return;
    }
    attempt += 1;
    try {
      await delay(Math.min(30000, 500 * 2 ** Math.min(attempt, 6)), signal);
    } catch {
      if (signal.aborted) return;
      throw new Error("Event stream reconnect delay failed");
    }
  }
};
