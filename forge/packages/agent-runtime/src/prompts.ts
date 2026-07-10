import type { RuntimePlan, RuntimePrompt, TranscriptMessage } from "./types.js";

export interface AgentTraits {
  precision: "strict" | "balanced";
  initiative: "conservative" | "proactive";
  communication: "concise" | "explanatory";
  verification: "targeted" | "thorough";
}

export interface PromptLayers {
  foundation: string;
  workflow: string;
  workspace: string;
  task: string;
  continuation?: string;
  traits?: Partial<AgentTraits>;
}

const DEFAULT_TRAITS: AgentTraits = {
  precision: "strict",
  initiative: "conservative",
  communication: "concise",
  verification: "thorough",
};

const cleanLayer = (value: string): string => value.trim().replace(/\0/g, "");

export const buildSystemPrompt = (layers: PromptLayers): string => {
  const traits = { ...DEFAULT_TRAITS, ...layers.traits };
  const sections: Array<[string, string]> = [
    ["Foundation", layers.foundation],
    [
      "Traits",
      `Precision: ${traits.precision}. Initiative: ${traits.initiative}. Communication: ${traits.communication}. Verification: ${traits.verification}.`,
    ],
    ["Workflow policy", layers.workflow],
    ["Workspace context", layers.workspace],
    ["Task", layers.task],
  ];
  if (layers.continuation)
    sections.push(["Continuation context", layers.continuation]);
  return sections
    .map(([title, content]) => `## ${title}\n${cleanLayer(content)}`)
    .join("\n\n");
};

export type SessionPhase =
  | "brainstorming"
  | "awaiting_input"
  | "planning"
  | "awaiting_plan_approval"
  | "executing"
  | "completed";

export class SessionMechanics {
  private phaseValue: SessionPhase;
  private pendingPromptValue: RuntimePrompt | undefined;
  private planValue: RuntimePlan | undefined;

  constructor(
    readonly runId: string,
    continuation?: {
      phase: SessionPhase;
      prompt?: RuntimePrompt;
      plan?: RuntimePlan;
    },
  ) {
    this.phaseValue = continuation?.phase ?? "brainstorming";
    this.pendingPromptValue = continuation?.prompt;
    this.planValue = continuation?.plan;
  }

  get phase(): SessionPhase {
    return this.phaseValue;
  }

  get pendingPrompt(): RuntimePrompt | undefined {
    return this.pendingPromptValue;
  }

  get plan(): RuntimePlan | undefined {
    return this.planValue;
  }

  requestInput(prompt: RuntimePrompt): void {
    if (this.phaseValue !== "brainstorming")
      throw new Error(
        `Cannot request brainstorm input during ${this.phaseValue}`,
      );
    if (prompt.runId !== this.runId || prompt.status !== "pending")
      throw new Error("Prompt does not belong to this pending run");
    this.pendingPromptValue = prompt;
    this.phaseValue = "awaiting_input";
  }

  answer(promptId: string): void {
    if (
      this.phaseValue !== "awaiting_input" ||
      this.pendingPromptValue?.id !== promptId
    )
      throw new Error("No matching prompt is awaiting an answer");
    this.pendingPromptValue = undefined;
    this.phaseValue = "planning";
  }

  proposePlan(plan: RuntimePlan): void {
    if (this.phaseValue !== "planning")
      throw new Error(`Cannot propose a plan during ${this.phaseValue}`);
    if (plan.runId !== this.runId || plan.status !== "pending")
      throw new Error("Plan does not belong to this pending run");
    this.planValue = plan;
    this.phaseValue = "awaiting_plan_approval";
  }

  decidePlan(decision: "approve" | "reject" | "revise" | "cancel"): void {
    if (this.phaseValue !== "awaiting_plan_approval" || !this.planValue)
      throw new Error("No plan is awaiting a decision");
    if (decision === "approve") this.phaseValue = "executing";
    else if (decision === "revise") this.phaseValue = "planning";
    else this.phaseValue = "completed";
  }

  complete(): void {
    if (this.phaseValue !== "executing")
      throw new Error(`Cannot complete during ${this.phaseValue}`);
    this.phaseValue = "completed";
  }

  snapshot(): {
    phase: SessionPhase;
    prompt?: RuntimePrompt;
    plan?: RuntimePlan;
  } {
    return {
      phase: this.phaseValue,
      ...(this.pendingPromptValue ? { prompt: this.pendingPromptValue } : {}),
      ...(this.planValue ? { plan: this.planValue } : {}),
    };
  }
}

export const buildContinuationContext = (
  summary: string | undefined,
  messages: readonly TranscriptMessage[],
  maxCharacters = 50_000,
): string => {
  if (!Number.isInteger(maxCharacters) || maxCharacters <= 0)
    throw new Error("maxCharacters must be a positive integer");
  const entries = messages.map(
    (message) => `[${message.createdAt}] ${message.role}: ${message.content}`,
  );
  const prefix = summary ? `Prior summary: ${summary}\n` : "";
  const available = Math.max(0, maxCharacters - prefix.length);
  let transcript = "";
  for (let index = entries.length - 1; index >= 0; index -= 1) {
    const entry = entries[index];
    if (entry === undefined) continue;
    const next = transcript.length === 0 ? entry : `${entry}\n${transcript}`;
    if (next.length > available) break;
    transcript = next;
  }
  return `${prefix}${transcript}`.slice(0, maxCharacters);
};
