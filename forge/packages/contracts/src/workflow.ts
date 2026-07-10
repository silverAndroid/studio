import { z } from "zod";
import { StackSchema } from "./api.js";
import { RelativePathSchema } from "./common.js";

export const WorkflowSchema = z
  .object({
    version: z.literal(1),
    polling: z
      .object({
        intervalMs: z.number().int().min(1000),
        maxConcurrentRuns: z.number().int().positive().max(100),
      })
      .strict(),
    retries: z
      .object({
        maxAttempts: z.number().int().min(1).max(20),
        initialDelayMs: z.number().int().positive(),
        maxDelayMs: z.number().int().positive(),
        multiplier: z.number().min(1).max(10),
      })
      .strict(),
    stacks: z
      .object({
        allowed: z.array(StackSchema).min(1),
        default: StackSchema.optional(),
      })
      .strict(),
    models: z
      .object({
        allowed: z.array(z.string().min(1)).min(1),
        denied: z.array(z.string().min(1)),
        requiredCapabilities: z.array(z.string().min(1)),
        maxFallbacks: z.number().int().min(0).max(10),
      })
      .strict(),
    budgets: z
      .object({
        maxInputTokens: z.number().int().positive(),
        maxOutputTokens: z.number().int().positive(),
        maxCostUsd: z.number().positive(),
        maxDurationMs: z.number().int().positive(),
      })
      .strict(),
    commands: z
      .object({
        executables: z.array(z.string().min(1)),
        packages: z.array(z.string().min(1)),
        allowApprovalExceptions: z.boolean(),
        maxArgs: z.number().int().positive().max(1024),
      })
      .strict(),
    hooks: z
      .array(
        z
          .object({
            name: z.string().min(1),
            target: z.enum(["orchestrator", "local_macos", "capability"]),
            capability: z.string().min(1).optional(),
            command: z.array(z.string().min(1)).min(1),
            cwd: RelativePathSchema,
            timeoutMs: z.number().int().positive(),
          })
          .strict(),
      )
      .max(100),
    features: z
      .object({
        linearWrites: z.boolean(),
        repositoryWrites: z.boolean(),
        discord: z.boolean(),
        honcho: z.boolean(),
        remoteRunners: z.boolean(),
        previews: z.boolean(),
      })
      .strict(),
  })
  .strict()
  .superRefine((workflow, context) => {
    if (workflow.retries.maxDelayMs < workflow.retries.initialDelayMs)
      context.addIssue({
        code: "custom",
        message: "maxDelayMs must be at least initialDelayMs",
        path: ["retries", "maxDelayMs"],
      });
    if (
      workflow.stacks.default !== undefined &&
      !workflow.stacks.allowed.includes(workflow.stacks.default)
    )
      context.addIssue({
        code: "custom",
        message: "Default stack must be allowed",
        path: ["stacks", "default"],
      });
    for (const [index, hook] of workflow.hooks.entries()) {
      if (hook.target === "capability" && hook.capability === undefined)
        context.addIssue({
          code: "custom",
          message: "Capability-targeted hooks require a capability",
          path: ["hooks", index, "capability"],
        });
      if (hook.target !== "capability" && hook.capability !== undefined)
        context.addIssue({
          code: "custom",
          message: "Only capability-targeted hooks may name a capability",
          path: ["hooks", index, "capability"],
        });
    }
  });

export type Workflow = z.infer<typeof WorkflowSchema>;

export const DEFAULT_WORKFLOW: Workflow = {
  version: 1,
  polling: { intervalMs: 30_000, maxConcurrentRuns: 2 },
  retries: {
    maxAttempts: 3,
    initialDelayMs: 5_000,
    maxDelayMs: 300_000,
    multiplier: 2,
  },
  stacks: {
    allowed: [
      "tanstack_start",
      "android",
      "ios",
      "kmp",
      "ktor",
      "cloudflare_workers",
    ],
  },
  models: {
    allowed: ["openrouter/auto"],
    denied: [],
    requiredCapabilities: ["tools"],
    maxFallbacks: 2,
  },
  budgets: {
    maxInputTokens: 500_000,
    maxOutputTokens: 100_000,
    maxCostUsd: 25,
    maxDurationMs: 7_200_000,
  },
  commands: {
    executables: ["git", "jj", "node", "pnpm"],
    packages: [],
    allowApprovalExceptions: true,
    maxArgs: 256,
  },
  hooks: [],
  features: {
    linearWrites: false,
    repositoryWrites: false,
    discord: false,
    honcho: false,
    remoteRunners: true,
    previews: true,
  },
};

export const WorkflowDiagnosticSchema = z
  .object({
    severity: z.enum(["error", "warning"]),
    code: z.string().min(1),
    message: z.string().min(1),
    path: z.array(z.union([z.string(), z.number()])),
  })
  .strict();
export type WorkflowDiagnostic = z.infer<typeof WorkflowDiagnosticSchema>;

export const diagnoseWorkflow = (input: unknown): WorkflowDiagnostic[] => {
  const result = WorkflowSchema.safeParse(input);
  if (result.success) return [];
  return result.error.issues.map((issue) => ({
    severity: "error",
    code: issue.code,
    message: issue.message,
    path: issue.path.filter(
      (segment): segment is string | number => typeof segment !== "symbol",
    ),
  }));
};
