import type { Stats } from "node:fs";

export type Stack =
  | "tanstack_start"
  | "android"
  | "ios"
  | "kmp"
  | "ktor"
  | "cloudflare_workers";

export interface CapabilityRequirement {
  readonly name: string;
  readonly version?: string;
  readonly attributes?: Readonly<Record<string, string>>;
}

export interface AvailableCapability extends CapabilityRequirement {}

export interface GeneratorProvenance {
  readonly source: string;
  readonly version: string;
  readonly integrity?: string;
  readonly revision?: string;
}

export interface GeneratorMetadata {
  readonly id: string;
  readonly displayName: string;
  readonly description: string;
  readonly version: string;
  readonly stacks: readonly Stack[];
  readonly requiredCapabilities: readonly CapabilityRequirement[];
  readonly conflictsWith?: readonly string[];
  readonly composesWith?: readonly string[];
  readonly provenance: GeneratorProvenance;
}

export interface ApplicabilityContext {
  readonly stack: Stack;
  readonly options: Readonly<Record<string, unknown>>;
  readonly capabilities: readonly AvailableCapability[];
}

export interface ApplicabilityResult {
  readonly applicable: boolean;
  readonly reasons: readonly string[];
  readonly missingCapabilities: readonly CapabilityRequirement[];
}

export interface GenerationContext {
  readonly stagingDirectory: string;
  readonly options: Readonly<Record<string, unknown>>;
  readonly signal: AbortSignal;
  readonly generatedAt: string;
}

export type ValidationCommand = Readonly<{
  name: string;
  executable: string;
  args: readonly string[];
  cwd?: string;
  env?: Readonly<Record<string, string>>;
  timeoutMs?: number;
}>;

export interface PreviewMetadata {
  readonly command: ValidationCommand;
  readonly port: number;
  readonly healthPath: string;
  readonly readyPattern?: string;
}

export interface GeneratorDefinition {
  readonly metadata: GeneratorMetadata;
  readonly isApplicable?: (
    context: ApplicabilityContext,
  ) => boolean | readonly string[];
  readonly generate: (context: GenerationContext) => Promise<void>;
  readonly validation?: readonly ValidationCommand[];
  readonly preview?: PreviewMetadata;
}

export interface ManifestEntry {
  readonly path: string;
  readonly kind: "file" | "directory";
  readonly mode: number;
  readonly size: number;
  readonly sha256: string | null;
}

export interface GenerationManifest {
  readonly version: 1;
  readonly entries: readonly ManifestEntry[];
  readonly sha256: string;
}

export interface GenerationProvenance {
  readonly generators: readonly GeneratorProvenanceRecord[];
  readonly generatedAt: string;
  readonly manifestSha256: string;
}

export interface GeneratorProvenanceRecord extends GeneratorProvenance {
  readonly generatorId: string;
}

export interface GenerationRequest {
  readonly generatorIds: readonly string[];
  readonly outputDirectory: string;
  readonly stack: Stack;
  readonly options?: Readonly<Record<string, unknown>>;
  readonly capabilities?: readonly AvailableCapability[];
  readonly dryRun?: boolean;
  readonly timeoutMs?: number;
  readonly signal?: AbortSignal;
  readonly generatedAt?: string;
}

export interface GenerationResult {
  readonly outputDirectory: string;
  readonly dryRun: boolean;
  readonly manifest: GenerationManifest;
  readonly provenance: GenerationProvenance;
  readonly validations: readonly ValidationCommand[];
  readonly previews: readonly PreviewMetadata[];
}

export interface CustomizationContext {
  readonly outputDirectory: string;
  readonly signal: AbortSignal;
  readonly manifest: GenerationManifest;
  readonly provenance: GenerationProvenance;
}

export type Customizer = (context: CustomizationContext) => Promise<void>;

export interface ValidationRunOptions {
  readonly rootDirectory: string;
  readonly signal?: AbortSignal;
  readonly defaultTimeoutMs?: number;
  readonly maxOutputBytes?: number;
}

export interface ValidationCommandResult {
  readonly command: ValidationCommand;
  readonly exitCode: number | null;
  readonly signal: NodeJS.Signals | null;
  readonly stdout: string;
  readonly stderr: string;
  readonly timedOut: boolean;
  readonly cancelled: boolean;
  readonly outputTruncated: boolean;
  readonly durationMs: number;
}

export interface ValidationRunner {
  run(
    command: ValidationCommand,
    options: ValidationRunOptions,
  ): Promise<ValidationCommandResult>;
}

export type FileStat = Pick<Stats, "isFile" | "isDirectory" | "isSymbolicLink">;
