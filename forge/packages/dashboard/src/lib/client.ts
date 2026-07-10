import {
  CommandApprovalSchema,
  type EventEnvelopeSchema,
  IssuePageSchema,
  MetricsSchema,
  PlanSchema,
  PreviewSchema,
  PromptSchema,
  RunControlResponseSchema,
  RunnerSchema,
  RunPageSchema,
  RunSchema,
  WorkflowDocumentSchema,
  WorkspaceDiffSchema,
} from "@forge/contracts";

type Schema<T> = { parse(value: unknown): T };
type Output<T> = T extends Schema<infer Value> ? Value : never;

export class ApiError extends Error {
  readonly status: number;

  constructor(status: number, message: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

const request = async <T>(
  path: string,
  schema: Schema<T>,
  init?: RequestInit,
): Promise<T> => {
  const response = await fetch(`/api${path}`, {
    ...init,
    headers: {
      Accept: "application/json",
      ...(init?.body === undefined
        ? {}
        : { "Content-Type": "application/json" }),
      ...init?.headers,
    },
  });
  if (!response.ok) {
    const body = await response.text();
    throw new ApiError(response.status, body || response.statusText);
  }
  return schema.parse(await response.json());
};

export const api = {
  issues: () => request("/issues", IssuePageSchema),
  runs: () => request("/runs", RunPageSchema),
  run: (runId: string) =>
    request(`/runs/${encodeURIComponent(runId)}`, RunSchema),
  prompts: (runId: string) =>
    request(`/runs/${encodeURIComponent(runId)}/prompts`, {
      parse: (value) => PromptSchema.array().parse(value),
    }),
  plans: (runId: string) =>
    request(`/runs/${encodeURIComponent(runId)}/plans`, {
      parse: (value) => PlanSchema.array().parse(value),
    }),
  approvals: (runId: string) =>
    request(`/runs/${encodeURIComponent(runId)}/command-approvals`, {
      parse: (value) => CommandApprovalSchema.array().parse(value),
    }),
  diff: (workspaceId: string) =>
    request(
      `/workspaces/${encodeURIComponent(workspaceId)}/diff`,
      WorkspaceDiffSchema,
    ),
  workflow: () => request("/workflow", WorkflowDocumentSchema),
  runners: () =>
    request("/runners", {
      parse: (value) => RunnerSchema.array().parse(value),
    }),
  metrics: () => request("/metrics", MetricsSchema),
  preview: (previewId: string) =>
    request(`/previews/${encodeURIComponent(previewId)}`, PreviewSchema),
  controlRun: (
    runId: string,
    body: {
      action: "start" | "stop" | "retry";
      expectedState?: Run["state"];
      idempotencyKey: string;
    },
  ) =>
    request(
      `/runs/${encodeURIComponent(runId)}/control`,
      RunControlResponseSchema,
      { method: "POST", body: JSON.stringify(body) },
    ),
  decide: (path: string, body: unknown) =>
    request(
      path,
      { parse: (value) => value },
      {
        method: "POST",
        body: JSON.stringify(body),
      },
    ),
};

export type Issue = Output<typeof IssuePageSchema>["items"][number];
export type Run = Output<typeof RunSchema>;
export type Prompt = Output<typeof PromptSchema>;
export type Plan = Output<typeof PlanSchema>;
export type CommandApproval = Output<typeof CommandApprovalSchema>;
export type Runner = Output<typeof RunnerSchema>;
export type EventEnvelope = Output<typeof EventEnvelopeSchema>;
