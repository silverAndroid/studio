import { randomUUID } from "node:crypto";
import { parseChildIpc, parseParentIpc } from "./ipc.js";
import type {
  ChildToParentIpc,
  ParentToChildIpc,
  RuntimePlan,
  RuntimePrompt,
  RuntimeUsage,
} from "./types.js";

export type PiAgentEvent =
  | { type: "message"; role: "assistant" | "tool"; content: string }
  | { type: "summary"; content: string }
  | { type: "prompt"; prompt: RuntimePrompt }
  | { type: "plan"; plan: RuntimePlan }
  | {
      type: "tool";
      requestId: string;
      name: string;
      input: import("./types.js").JsonValue;
    }
  | { type: "usage"; usage: RuntimeUsage };

export interface PiAgentAdapter {
  run(context: {
    start: Extract<ParentToChildIpc, { type: "session.start" }>;
    messages: AsyncIterable<ParentToChildIpc>;
    emit(event: PiAgentEvent): void;
    signal: AbortSignal;
  }): Promise<void>;
}

export interface IpcChannel {
  on(event: "message", listener: (message: unknown) => void): unknown;
  send?(message: unknown, callback?: (error: Error | null) => void): boolean;
  disconnect?(): void;
}

class AsyncMessageQueue implements AsyncIterable<ParentToChildIpc> {
  private readonly values: ParentToChildIpc[] = [];
  private readonly waiters: Array<
    (result: IteratorResult<ParentToChildIpc>) => void
  > = [];
  private ended = false;

  push(value: ParentToChildIpc): void {
    const waiter = this.waiters.shift();
    if (waiter) waiter({ value, done: false });
    else this.values.push(value);
  }

  end(): void {
    this.ended = true;
    for (const waiter of this.waiters.splice(0))
      waiter({ value: undefined, done: true });
  }

  [Symbol.asyncIterator](): AsyncIterator<ParentToChildIpc> {
    return {
      next: () => {
        const value = this.values.shift();
        if (value) return Promise.resolve({ value, done: false });
        if (this.ended)
          return Promise.resolve({ value: undefined, done: true });
        return new Promise((resolve) => this.waiters.push(resolve));
      },
    };
  }
}

const processChannel: IpcChannel = {
  on: (event, listener) => process.on(event, listener),
  send: (message, callback) => {
    if (!process.send) return false;
    return process.send(message, undefined, undefined, callback);
  },
  disconnect: () => process.disconnect(),
};

export const runAgentChild = (
  adapter: PiAgentAdapter,
  channel: IpcChannel = processChannel,
): void => {
  const queue = new AsyncMessageQueue();
  const abortController = new AbortController();
  let started = false;
  let runId = "";

  const send = (message: ChildToParentIpc): void => {
    const parsed = parseChildIpc(message);
    if (!channel.send) throw new Error("Agent child requires an IPC channel");
    channel.send(parsed, (error) => {
      if (error) abortController.abort(error);
    });
  };
  const base = () => ({
    protocolVersion: 1 as const,
    messageId: randomUUID(),
    runId,
    sentAt: new Date().toISOString(),
  });
  const emit = (event: PiAgentEvent): void => {
    switch (event.type) {
      case "message":
        send({
          ...base(),
          type: "session.message",
          role: event.role,
          content: event.content,
        });
        break;
      case "summary":
        send({ ...base(), type: "session.summary", content: event.content });
        break;
      case "prompt":
        send({ ...base(), type: "session.prompt", prompt: event.prompt });
        break;
      case "plan":
        send({ ...base(), type: "session.plan", plan: event.plan });
        break;
      case "tool":
        send({
          ...base(),
          type: "tool.request",
          requestId: event.requestId,
          name: event.name,
          input: event.input,
        });
        break;
      case "usage":
        send({ ...base(), type: "usage", ...event.usage });
        break;
    }
  };

  channel.on("message", (raw) => {
    let message: ParentToChildIpc;
    try {
      message = parseParentIpc(raw);
      if (started && message.runId !== runId)
        throw new Error("Parent IPC runId changed after session start");
      if (message.type === "session.start") {
        if (started)
          throw new Error("Agent child received duplicate session.start");
        started = true;
        runId = message.runId;
        send({
          ...base(),
          type: "session.ready",
          sessionId: message.sessionId,
        });
        void adapter
          .run({
            start: message,
            messages: queue,
            emit,
            signal: abortController.signal,
          })
          .then(() => {
            send({
              ...base(),
              type: "session.completed",
              outcome: abortController.signal.aborted
                ? "cancelled"
                : "completed",
            });
            queue.end();
            channel.disconnect?.();
          })
          .catch((error: unknown) => {
            send({
              ...base(),
              type: "session.completed",
              outcome: abortController.signal.aborted ? "cancelled" : "failed",
              ...(abortController.signal.aborted
                ? {}
                : {
                    error:
                      error instanceof Error ? error.message : String(error),
                  }),
            });
            queue.end();
            channel.disconnect?.();
          });
        return;
      }
      if (!started) throw new Error("Agent child requires session.start first");
      if (
        message.type === "session.cancel" ||
        message.type === "session.shutdown"
      )
        abortController.abort(
          message.type === "session.cancel"
            ? message.reason
            : "Session shutdown",
        );
      queue.push(message);
    } catch (error) {
      if (started)
        send({
          ...base(),
          type: "session.completed",
          outcome: "failed",
          error: error instanceof Error ? error.message : String(error),
        });
      queue.end();
      abortController.abort(error);
      channel.disconnect?.();
    }
  });
};
