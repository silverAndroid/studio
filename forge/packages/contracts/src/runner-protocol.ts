import { z } from "zod";
import { CommandRequestSchema, RunnerCapabilitySchema } from "./api.js";
import {
  JsonValueSchema,
  RelativePathSchema,
  Sha256Schema,
  TimestampSchema,
} from "./common.js";
import {
  ArtifactIdSchema,
  JobIdSchema,
  PreviewIdSchema,
  RunnerIdSchema,
} from "./ids.js";

export const RUNNER_PROTOCOL_VERSION = 1 as const;
const FrameBaseSchema = z.object({
  protocolVersion: z.literal(RUNNER_PROTOCOL_VERSION),
  frameId: z.uuid(),
  sentAt: TimestampSchema,
});

export const SyncManifestEntrySchema = z
  .object({
    path: RelativePathSchema,
    kind: z.enum(["file", "directory", "symlink"]),
    size: z.number().int().nonnegative(),
    sha256: Sha256Schema.nullable(),
    mode: z.number().int().min(0).max(0o777),
  })
  .strict();
export const ResourceLimitsSchema = z
  .object({
    timeoutMs: z.number().int().positive().max(86_400_000),
    maxOutputBytes: z.number().int().positive(),
    maxMemoryMb: z.number().int().positive(),
    maxCpuSeconds: z.number().int().positive(),
  })
  .strict();

export const OrchestratorRunnerFrameSchema = z.discriminatedUnion("type", [
  FrameBaseSchema.extend({
    type: z.literal("hello.accept"),
    heartbeatIntervalMs: z.number().int().min(1000),
    maxFrameBytes: z.number().int().positive(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("job.offer"),
    jobId: JobIdSchema,
    requiredCapabilities: z.array(z.string()),
    workspaceVersion: Sha256Schema,
    payload: JsonValueSchema,
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("job.cancel"),
    jobId: JobIdSchema,
    reason: z.string().min(1),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("sync.manifest_request"),
    jobId: JobIdSchema,
    baseVersion: Sha256Schema.nullable(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("sync.chunk"),
    jobId: JobIdSchema,
    sha256: Sha256Schema,
    offset: z.number().int().nonnegative(),
    data: z.base64(),
    final: z.boolean(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("sync.apply"),
    jobId: JobIdSchema,
    baseVersion: Sha256Schema.nullable(),
    targetVersion: Sha256Schema,
    manifest: z.array(SyncManifestEntrySchema),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("command.execute"),
    jobId: JobIdSchema,
    command: CommandRequestSchema,
    limits: ResourceLimitsSchema,
    approvalId: z.uuid().optional(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("command.cancel"),
    jobId: JobIdSchema,
    commandId: z.uuid(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("artifact.request"),
    jobId: JobIdSchema,
    artifactId: ArtifactIdSchema,
    path: RelativePathSchema,
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("preview.start"),
    jobId: JobIdSchema,
    previewId: PreviewIdSchema,
    command: CommandRequestSchema,
    port: z.number().int().min(1).max(65535),
    idleTimeoutMs: z.number().int().positive(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("preview.stop"),
    previewId: PreviewIdSchema,
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("preview.tunnel_request"),
    previewId: PreviewIdSchema,
    streamId: z.uuid(),
    method: z.string().min(1),
    path: z.string().startsWith("/"),
    headers: z.record(z.string(), z.string()),
    body: z.base64().optional(),
    websocket: z.boolean(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("preview.tunnel_data"),
    previewId: PreviewIdSchema,
    streamId: z.uuid(),
    data: z.base64(),
    end: z.boolean(),
  }).strict(),
]);

export const RunnerOrchestratorFrameSchema = z.discriminatedUnion("type", [
  FrameBaseSchema.extend({
    type: z.literal("hello"),
    runnerId: RunnerIdSchema,
    name: z.string().min(1),
    platform: z.literal("darwin"),
    architecture: z.enum(["arm64", "x64"]),
    capabilities: z.array(RunnerCapabilitySchema),
    maxConcurrency: z.number().int().positive(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("heartbeat"),
    runnerId: RunnerIdSchema,
    activeJobIds: z.array(JobIdSchema),
    load: z
      .object({
        cpu: z.number().min(0).max(1),
        memory: z.number().min(0).max(1),
      })
      .strict(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("job.accept"),
    jobId: JobIdSchema,
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("job.reject"),
    jobId: JobIdSchema,
    reason: z.string().min(1),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("job.result"),
    jobId: JobIdSchema,
    status: z.enum(["succeeded", "failed", "cancelled"]),
    result: JsonValueSchema.optional(),
    error: z.string().optional(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("sync.manifest"),
    jobId: JobIdSchema,
    baseVersion: Sha256Schema.nullable(),
    targetVersion: Sha256Schema,
    entries: z.array(SyncManifestEntrySchema),
    missingChunks: z.array(Sha256Schema),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("sync.chunk_request"),
    jobId: JobIdSchema,
    sha256: Sha256Schema,
    offset: z.number().int().nonnegative(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("sync.result"),
    jobId: JobIdSchema,
    status: z.enum(["applied", "conflict", "corrupt", "failed"]),
    version: Sha256Schema.optional(),
    error: z.string().optional(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("command.started"),
    jobId: JobIdSchema,
    commandId: z.uuid(),
    pid: z.number().int().positive(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("command.log"),
    jobId: JobIdSchema,
    commandId: z.uuid(),
    stream: z.enum(["stdout", "stderr"]),
    sequence: z.number().int().positive(),
    data: z.string(),
    redacted: z.boolean(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("command.result"),
    jobId: JobIdSchema,
    commandId: z.uuid(),
    exitCode: z.number().int().nullable(),
    signal: z.string().nullable(),
    timedOut: z.boolean(),
    outputTruncated: z.boolean(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("artifact.metadata"),
    jobId: JobIdSchema,
    artifactId: ArtifactIdSchema,
    name: z.string().min(1),
    size: z.number().int().nonnegative(),
    sha256: Sha256Schema,
    mediaType: z.string().min(1),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("artifact.chunk"),
    artifactId: ArtifactIdSchema,
    offset: z.number().int().nonnegative(),
    data: z.base64(),
    final: z.boolean(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("preview.ready"),
    previewId: PreviewIdSchema,
    port: z.number().int().min(1).max(65535),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("preview.stopped"),
    previewId: PreviewIdSchema,
    reason: z.string().min(1),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("preview.tunnel_response"),
    previewId: PreviewIdSchema,
    streamId: z.uuid(),
    status: z.number().int().min(100).max(599),
    headers: z.record(z.string(), z.string()),
    websocketAccepted: z.boolean(),
  }).strict(),
  FrameBaseSchema.extend({
    type: z.literal("preview.tunnel_data"),
    previewId: PreviewIdSchema,
    streamId: z.uuid(),
    data: z.base64(),
    end: z.boolean(),
  }).strict(),
]);

export type OrchestratorRunnerFrame = z.infer<
  typeof OrchestratorRunnerFrameSchema
>;
export type RunnerOrchestratorFrame = z.infer<
  typeof RunnerOrchestratorFrameSchema
>;
