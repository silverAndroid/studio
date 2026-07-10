import { randomUUID } from "node:crypto";
import {
  type AgentSessionEvent,
  type CreateAgentSessionOptions,
  createAgentSession,
  DefaultResourceLoader,
  getAgentDir,
  type ToolDefinition,
} from "@earendil-works/pi-coding-agent";
import { isJsonValue } from "./ipc.js";
import type { PiAgentAdapter, PiAgentEvent } from "./pi-adapter.js";
import type { JsonValue, ParentToChildIpc, RuntimeUsage } from "./types.js";

export type SafePiSessionOptions = Omit<
  CreateAgentSessionOptions,
  | "agentDir"
  | "cwd"
  | "customTools"
  | "excludeTools"
  | "noTools"
  | "resourceLoader"
  | "tools"
>;

export interface ForgePiTool {
  name: string;
  description: string;
  parameters: JsonValue;
}

export interface PiSdkSession {
  readonly isStreaming: boolean;
  readonly model?: { provider: string; id: string };
  subscribe(listener: (event: AgentSessionEvent) => void): () => void;
  prompt(
    text: string,
    options?: { expandPromptTemplates?: boolean },
  ): Promise<void>;
  steer(text: string): Promise<void>;
  followUp(text: string): Promise<void>;
  abort(): Promise<void>;
  dispose(): void;
}

export interface PiSdkSessionFactoryInput {
  cwd: string;
  agentDir: string;
  systemPrompt: string;
  sessionOptions: SafePiSessionOptions;
  customTools: ToolDefinition[];
  toolNames: string[];
}

export type PiSdkSessionFactory = (
  input: PiSdkSessionFactoryInput,
) => Promise<PiSdkSession>;

export interface PiCodingAgentAdapterOptions {
  cwd: string;
  agentDir?: string;
  session?: SafePiSessionOptions;
  tools?: readonly ForgePiTool[];
  createSession?: PiSdkSessionFactory;
}

interface ToolWaiter {
  resolve(message: Extract<ParentToChildIpc, { type: "tool.result" }>): void;
  reject(error: Error): void;
}

const createSdkSession: PiSdkSessionFactory = async (input) => {
  const resourceLoader = new DefaultResourceLoader({
    cwd: input.cwd,
    agentDir: input.agentDir,
    noExtensions: true,
    noSkills: true,
    noPromptTemplates: true,
    noThemes: true,
    noContextFiles: true,
    systemPrompt: input.systemPrompt,
  });
  await resourceLoader.reload();
  const { session } = await createAgentSession({
    ...input.sessionOptions,
    cwd: input.cwd,
    agentDir: input.agentDir,
    resourceLoader,
    noTools: "all",
    tools: input.toolNames,
    customTools: input.customTools,
  });
  session.setActiveToolsByName(input.toolNames);
  return session;
};

const textFromMessage = (message: unknown): string | undefined => {
  if (typeof message !== "object" || message === null) return undefined;
  const record = message as Record<string, unknown>;
  if (record.role !== "assistant" || !Array.isArray(record.content))
    return undefined;
  const text = record.content
    .flatMap((item) => {
      if (typeof item !== "object" || item === null) return [];
      const content = item as Record<string, unknown>;
      return content.type === "text" && typeof content.text === "string"
        ? [content.text]
        : [];
    })
    .join("");
  return text.length > 0 ? text : undefined;
};

const numberField = (value: unknown, key: string, fallback = 0): number => {
  if (typeof value !== "object" || value === null) return fallback;
  const field = (value as Record<string, unknown>)[key];
  return typeof field === "number" && Number.isFinite(field) && field >= 0
    ? field
    : fallback;
};

const usageFromMessage = (
  message: unknown,
  model: PiSdkSession["model"],
): RuntimeUsage | undefined => {
  if (typeof message !== "object" || message === null) return undefined;
  const usage = (message as Record<string, unknown>).usage;
  if (typeof usage !== "object" || usage === null) return undefined;
  const costValue = (usage as Record<string, unknown>).cost;
  const costUsd =
    typeof costValue === "number"
      ? costValue
      : numberField(costValue, "total", numberField(usage, "cost"));
  return {
    provider: model?.provider ?? "unknown",
    model: model?.id ?? "unknown",
    inputTokens:
      numberField(usage, "input") +
      numberField(usage, "cacheRead") +
      numberField(usage, "cacheWrite"),
    outputTokens: numberField(usage, "output"),
    costUsd,
  };
};

const summaryFromEvent = (event: AgentSessionEvent): string | undefined => {
  if (event.type !== "compaction_end" || !event.result) return undefined;
  const result = event.result as unknown as Record<string, unknown>;
  return typeof result.summary === "string" && result.summary.length > 0
    ? result.summary
    : undefined;
};

const formatAnswer = (
  message: Extract<ParentToChildIpc, { type: "session.answer" }>,
): string =>
  JSON.stringify({
    promptId: message.promptId,
    optionIds: message.optionIds,
    ...(message.text === undefined ? {} : { text: message.text }),
  });

export class PiCodingAgentAdapter implements PiAgentAdapter {
  private readonly createSession: PiSdkSessionFactory;

  constructor(private readonly options: PiCodingAgentAdapterOptions) {
    this.createSession = options.createSession ?? createSdkSession;
    const names = new Set<string>();
    for (const tool of options.tools ?? []) {
      if (!/^[a-zA-Z][a-zA-Z0-9_.-]*$/.test(tool.name))
        throw new Error(`Invalid Forge tool name: ${tool.name}`);
      if (names.has(tool.name))
        throw new Error(`Duplicate Forge tool: ${tool.name}`);
      if (!isJsonValue(tool.parameters))
        throw new Error(`Forge tool parameters must be JSON: ${tool.name}`);
      names.add(tool.name);
    }
  }

  async run(context: {
    start: Extract<ParentToChildIpc, { type: "session.start" }>;
    messages: AsyncIterable<ParentToChildIpc>;
    emit(event: PiAgentEvent): void;
    signal: AbortSignal;
  }): Promise<void> {
    const waiters = new Map<string, ToolWaiter>();
    let active = true;
    let session: PiSdkSession | undefined;
    const customTools = (this.options.tools ?? []).map((tool) =>
      this.createTool(tool, waiters, context.emit, context.signal),
    );
    session = await this.createSession({
      cwd: this.options.cwd,
      agentDir: this.options.agentDir ?? getAgentDir(),
      systemPrompt: context.start.systemPrompt,
      sessionOptions: this.options.session ?? {},
      customTools,
      toolNames: (this.options.tools ?? []).map((tool) => tool.name),
    });
    const pumpController = new AbortController();
    let finishCancellation!: () => void;
    const cancellation = new Promise<void>((resolve) => {
      finishCancellation = resolve;
    });
    const onAbort = (): void => {
      pumpController.abort(context.signal.reason);
      void session
        ?.abort()
        .catch(() => undefined)
        .then(finishCancellation);
    };
    context.signal.addEventListener("abort", onAbort, { once: true });
    const unsubscribe = session.subscribe((event) => {
      if (event.type === "message_end") {
        const content = textFromMessage(event.message);
        if (content)
          context.emit({ type: "message", role: "assistant", content });
        const usage = usageFromMessage(event.message, session?.model);
        if (usage) context.emit({ type: "usage", usage });
      }
      const summary = summaryFromEvent(event);
      if (summary) context.emit({ type: "summary", content: summary });
    });
    const messagePump = this.pumpMessages(
      context.messages,
      waiters,
      () => session,
      () => active,
      pumpController.signal,
    );
    const pumpFailure = messagePump.then(() => new Promise<never>(() => {}));
    try {
      if (context.signal.aborted) await session.abort();
      else {
        const prompt = session.prompt(context.start.input, {
          expandPromptTemplates: false,
        });
        await Promise.race([prompt, pumpFailure, cancellation]);
      }
    } catch (error) {
      if (!context.signal.aborted) {
        await session.abort().catch(() => undefined);
        throw error;
      }
    } finally {
      active = false;
      pumpController.abort("Pi session ended");
      context.signal.removeEventListener("abort", onAbort);
      unsubscribe();
      for (const waiter of waiters.values())
        waiter.reject(new Error("Pi session ended before tool result"));
      waiters.clear();
      session.dispose();
      await messagePump;
    }
  }

  private createTool(
    tool: ForgePiTool,
    waiters: Map<string, ToolWaiter>,
    emit: (event: PiAgentEvent) => void,
    sessionSignal: AbortSignal,
  ): ToolDefinition {
    return {
      name: tool.name,
      label: tool.name,
      description: tool.description,
      parameters: tool.parameters as ToolDefinition["parameters"],
      execute: async (_toolCallId, params, signal) => {
        if (!isJsonValue(params))
          throw new Error("Pi emitted non-JSON tool input");
        const requestId = randomUUID();
        const result = new Promise<
          Extract<ParentToChildIpc, { type: "tool.result" }>
        >((resolve, reject) => waiters.set(requestId, { resolve, reject }));
        const abort = (): void => {
          const waiter = waiters.get(requestId);
          if (waiter) waiter.reject(new Error("Forge tool request cancelled"));
          waiters.delete(requestId);
        };
        signal?.addEventListener("abort", abort, { once: true });
        sessionSignal.addEventListener("abort", abort, { once: true });
        emit({ type: "tool", requestId, name: tool.name, input: params });
        try {
          const response = await result;
          if (!response.ok)
            throw new Error(response.error ?? "Forge tool failed");
          return {
            content: [
              {
                type: "text" as const,
                text: JSON.stringify(response.result ?? null),
              },
            ],
            details: {},
          };
        } finally {
          waiters.delete(requestId);
          signal?.removeEventListener("abort", abort);
          sessionSignal.removeEventListener("abort", abort);
        }
      },
    } as ToolDefinition;
  }

  private async pumpMessages(
    messages: AsyncIterable<ParentToChildIpc>,
    waiters: Map<string, ToolWaiter>,
    getSession: () => PiSdkSession | undefined,
    isActive: () => boolean,
    signal: AbortSignal,
  ): Promise<void> {
    const iterator = messages[Symbol.asyncIterator]();
    try {
      while (isActive() && !signal.aborted) {
        const result = await new Promise<IteratorResult<ParentToChildIpc>>(
          (resolve, reject) => {
            const onAbort = () =>
              resolve({
                value: undefined,
                done: true,
              } as IteratorReturnResult<undefined>);
            signal.addEventListener("abort", onAbort, { once: true });
            iterator
              .next()
              .then(resolve, reject)
              .finally(() => {
                signal.removeEventListener("abort", onAbort);
              });
          },
        );
        if (result.done || !isActive() || signal.aborted) return;
        const message = result.value;
        if (message.type === "tool.result") {
          const waiter = waiters.get(message.requestId);
          if (waiter) waiter.resolve(message);
          continue;
        }
        const session = getSession();
        if (!session) continue;
        if (message.type === "session.answer") {
          const answer = formatAnswer(message);
          if (session.isStreaming) await session.steer(answer);
          else await session.followUp(answer);
        } else if (
          message.type === "session.cancel" ||
          message.type === "session.shutdown"
        ) {
          if (!signal.aborted) await session.abort();
        }
      }
    } catch (error) {
      if (!signal.aborted) throw error;
    } finally {
      if (signal.aborted) await iterator.return?.();
    }
  }
}
