import { z } from "zod";

const brandedUuid = <T extends string>() => z.uuid().brand<T>();

export const IssueIdSchema = brandedUuid<"IssueId">();
export const RunIdSchema = brandedUuid<"RunId">();
export const AttemptIdSchema = brandedUuid<"AttemptId">();
export const WorkspaceIdSchema = brandedUuid<"WorkspaceId">();
export const SessionIdSchema = brandedUuid<"SessionId">();
export const EventIdSchema = brandedUuid<"EventId">();
export const PromptIdSchema = brandedUuid<"PromptId">();
export const PlanIdSchema = brandedUuid<"PlanId">();
export const ApprovalIdSchema = brandedUuid<"ApprovalId">();
export const RunnerIdSchema = brandedUuid<"RunnerId">();
export const JobIdSchema = brandedUuid<"JobId">();
export const PreviewIdSchema = brandedUuid<"PreviewId">();
export const ArtifactIdSchema = brandedUuid<"ArtifactId">();
export const WorkflowVersionIdSchema = brandedUuid<"WorkflowVersionId">();
export const CommandIdSchema = brandedUuid<"CommandId">();

export type IssueId = z.infer<typeof IssueIdSchema>;
export type RunId = z.infer<typeof RunIdSchema>;
export type AttemptId = z.infer<typeof AttemptIdSchema>;
export type WorkspaceId = z.infer<typeof WorkspaceIdSchema>;
export type SessionId = z.infer<typeof SessionIdSchema>;
export type EventId = z.infer<typeof EventIdSchema>;
export type PromptId = z.infer<typeof PromptIdSchema>;
export type PlanId = z.infer<typeof PlanIdSchema>;
export type ApprovalId = z.infer<typeof ApprovalIdSchema>;
export type RunnerId = z.infer<typeof RunnerIdSchema>;
export type JobId = z.infer<typeof JobIdSchema>;
export type PreviewId = z.infer<typeof PreviewIdSchema>;
export type ArtifactId = z.infer<typeof ArtifactIdSchema>;
export type WorkflowVersionId = z.infer<typeof WorkflowVersionIdSchema>;
export type CommandId = z.infer<typeof CommandIdSchema>;
