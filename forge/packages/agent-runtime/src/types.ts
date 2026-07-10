export type { ChildToParentIpc, ParentToChildIpc } from "@forge/contracts";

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

export interface TranscriptMessage {
  id: string;
  role: "user" | "assistant" | "tool" | "system";
  content: string;
  createdAt: string;
}
