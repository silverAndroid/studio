export type JsonValue =
  | null
  | boolean
  | number
  | string
  | JsonValue[]
  | { [key: string]: JsonValue };

export interface RuntimeUsage {
  provider: string;
  model: string;
  inputTokens: number;
  outputTokens: number;
  costUsd: number;
}

export interface RuntimeBudgets {
  maxInputTokens: number;
  maxOutputTokens: number;
  maxCostUsd: number;
  maxDurationMs: number;
}

export interface ModelPolicy {
  allowed: readonly string[];
  denied: readonly string[];
  requiredCapabilities: readonly string[];
  maxFallbacks: number;
}

export interface ModelDescriptor {
  id: string;
  provider: string;
  capabilities: readonly string[];
  contextTokens: number;
  maxOutputTokens: number;
}

export interface PromptOption {
  id: string;
  label: string;
  description?: string;
}

export interface RuntimePrompt {
  id: string;
  runId: string;
  kind: "choice" | "multi_choice" | "text";
  question: string;
  options: PromptOption[];
  status: "pending" | "answered" | "expired" | "cancelled";
  allowFreeText: boolean;
  createdAt: string;
  answeredAt: string | null;
}

export interface RuntimePlanStep {
  id: string;
  title: string;
  description: string;
  dependsOn: string[];
}

export interface RuntimePlan {
  id: string;
  runId: string;
  version: number;
  status:
    | "draft"
    | "pending"
    | "approved"
    | "rejected"
    | "superseded"
    | "cancelled";
  productBrief: string;
  selectedStack:
    | "tanstack_start"
    | "android"
    | "ios"
    | "kmp"
    | "ktor"
    | "cloudflare_workers";
  steps: RuntimePlanStep[];
  createdAt: string;
}

interface IpcBase {
  protocolVersion: 1;
  messageId: string;
  runId: string;
  sentAt: string;
}

export type ParentToChildIpc =
  | (IpcBase & {
      type: "session.start";
      sessionId: string;
      systemPrompt: string;
      input: string;
      resume: boolean;
    })
  | (IpcBase & {
      type: "session.answer";
      promptId: string;
      optionIds: string[];
      text?: string;
    })
  | (IpcBase & {
      type: "tool.result";
      requestId: string;
      ok: boolean;
      result?: JsonValue;
      error?: string;
    })
  | (IpcBase & { type: "session.cancel"; reason: string })
  | (IpcBase & { type: "session.shutdown" });

export type ChildToParentIpc =
  | (IpcBase & { type: "session.ready"; sessionId: string })
  | (IpcBase & {
      type: "session.message";
      role: "assistant" | "tool";
      content: string;
    })
  | (IpcBase & { type: "session.summary"; content: string })
  | (IpcBase & { type: "session.prompt"; prompt: RuntimePrompt })
  | (IpcBase & { type: "session.plan"; plan: RuntimePlan })
  | (IpcBase & {
      type: "tool.request";
      requestId: string;
      name: string;
      input: JsonValue;
    })
  | (IpcBase & {
      type: "command.request";
      commandId: string;
      command: {
        executable: string;
        args: string[];
        cwd: string;
        envKeys: string[];
        reason: string;
      };
    })
  | (IpcBase & { type: "usage" } & RuntimeUsage)
  | (IpcBase & {
      type: "session.completed";
      outcome: "completed" | "cancelled" | "failed";
      error?: string;
    });

export interface TranscriptMessage {
  id: string;
  role: "user" | "assistant" | "tool" | "system";
  content: string;
  createdAt: string;
}
