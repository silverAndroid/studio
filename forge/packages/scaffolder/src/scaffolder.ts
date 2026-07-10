import { randomUUID } from "node:crypto";
import {
  chmod,
  copyFile,
  cp,
  lstat,
  mkdir,
  mkdtemp,
  rename,
  rm,
} from "node:fs/promises";
import { basename, dirname, join, resolve } from "node:path";
import { confinedPath, createManifest, validateManifest } from "./manifest.js";
import type { GeneratorRegistry } from "./registry.js";
import type {
  Customizer,
  GenerationManifest,
  GenerationProvenance,
  GenerationRequest,
  GenerationResult,
  GeneratorDefinition,
} from "./types.js";

const abortError = (signal: AbortSignal): unknown =>
  signal.reason ?? new DOMException("Operation aborted", "AbortError");

const createOperationSignal = (
  parent: AbortSignal | undefined,
  timeoutMs: number,
): { signal: AbortSignal; dispose: () => void } => {
  if (!Number.isSafeInteger(timeoutMs) || timeoutMs <= 0)
    throw new Error("Generation timeout must be a positive integer");
  const controller = new AbortController();
  const abort = () => controller.abort(parent ? abortError(parent) : undefined);
  if (parent?.aborted) abort();
  else parent?.addEventListener("abort", abort, { once: true });
  const timer = setTimeout(
    () =>
      controller.abort(new Error(`Generation timed out after ${timeoutMs}ms`)),
    timeoutMs,
  );
  timer.unref();
  return {
    signal: controller.signal,
    dispose: () => {
      clearTimeout(timer);
      parent?.removeEventListener("abort", abort);
    },
  };
};

const executeGenerator = async (
  generator: GeneratorDefinition,
  stagingDirectory: string,
  options: Readonly<Record<string, unknown>>,
  signal: AbortSignal,
  generatedAt: string,
): Promise<GenerationManifest> => {
  if (signal.aborted) throw abortError(signal);
  const aborted = new Promise<never>((_resolve, reject) => {
    signal.addEventListener("abort", () => reject(abortError(signal)), {
      once: true,
    });
  });
  await Promise.race([
    generator.generate({ stagingDirectory, options, signal, generatedAt }),
    aborted,
  ]);
  if (signal.aborted) throw abortError(signal);
  const manifest = await createManifest(stagingDirectory);
  validateManifest(manifest);
  return manifest;
};

const mergeManifest = async (
  sourceRoot: string,
  targetRoot: string,
  source: GenerationManifest,
  target: Map<string, GenerationManifest["entries"][number]>,
): Promise<void> => {
  for (const entry of source.entries) {
    const existing = target.get(entry.path);
    if (existing) {
      const identical =
        existing.kind === entry.kind &&
        existing.sha256 === entry.sha256 &&
        existing.mode === entry.mode;
      if (!identical) throw new Error(`Generated path conflict: ${entry.path}`);
      continue;
    }
    const sourcePath = confinedPath(sourceRoot, entry.path);
    const targetPath = confinedPath(targetRoot, entry.path);
    if (entry.kind === "directory") {
      await mkdir(targetPath, { recursive: true, mode: entry.mode });
      await chmod(targetPath, entry.mode);
    } else {
      await mkdir(dirname(targetPath), { recursive: true });
      await copyFile(sourcePath, targetPath);
      await chmod(targetPath, entry.mode);
    }
    target.set(entry.path, entry);
  }
};

const assertOutputAbsent = async (output: string): Promise<void> => {
  try {
    await lstat(output);
    throw new Error(`Output already exists: ${output}`);
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code !== "ENOENT") throw error;
  }
};

const promoteCustomizedOutput = async (
  stagingDirectory: string,
  outputDirectory: string,
): Promise<void> => {
  const backupDirectory = join(
    dirname(outputDirectory),
    `.${basename(outputDirectory)}.forge-backup-${randomUUID()}`,
  );
  await rename(outputDirectory, backupDirectory);
  try {
    await rename(stagingDirectory, outputDirectory);
  } catch (error) {
    await rename(backupDirectory, outputDirectory);
    throw error;
  }
  await rm(backupDirectory, { recursive: true, force: true });
};

export class Scaffolder {
  constructor(
    readonly registry: GeneratorRegistry,
    readonly clock: () => Date = () => new Date(),
  ) {}

  async generate(request: GenerationRequest): Promise<GenerationResult> {
    const outputDirectory = resolve(request.outputDirectory);
    const generatedAt = request.generatedAt ?? this.clock().toISOString();
    if (outputDirectory === resolve(dirname(outputDirectory)))
      throw new Error("Refusing to generate into a filesystem root");
    const options = request.options ?? {};
    const generators = this.registry.resolveComposition(request.generatorIds, {
      stack: request.stack,
      options,
      capabilities: request.capabilities ?? [],
    });
    const operation = createOperationSignal(
      request.signal,
      request.timeoutMs ?? 120_000,
    );
    const parent = dirname(outputDirectory);
    await mkdir(parent, { recursive: true });
    if (!request.dryRun) await assertOutputAbsent(outputDirectory);
    const staging = await mkdtemp(
      join(parent, `.${basename(outputDirectory)}.forge-${randomUUID()}-`),
    );
    const mergedEntries = new Map<
      string,
      GenerationManifest["entries"][number]
    >();
    try {
      for (const generator of generators) {
        if (operation.signal.aborted) throw abortError(operation.signal);
        const generatorStage = await mkdtemp(join(staging, ".generator-"));
        const manifest = await executeGenerator(
          generator,
          generatorStage,
          options,
          operation.signal,
          generatedAt,
        );
        await mergeManifest(generatorStage, staging, manifest, mergedEntries);
        await rm(generatorStage, { recursive: true, force: true });
      }
      const manifest = await createManifest(staging);
      validateManifest(manifest);
      const provenance: GenerationProvenance = {
        generators: generators.map(({ metadata }) => ({
          generatorId: metadata.id,
          ...metadata.provenance,
        })),
        generatedAt,
        manifestSha256: manifest.sha256,
      };
      const result: GenerationResult = {
        outputDirectory,
        dryRun: request.dryRun ?? false,
        manifest,
        provenance,
        validations: generators.flatMap(
          (generator) => generator.validation ?? [],
        ),
        previews: generators.flatMap((generator) =>
          generator.preview ? [generator.preview] : [],
        ),
      };
      if (!request.dryRun) {
        if (operation.signal.aborted) throw abortError(operation.signal);
        await assertOutputAbsent(outputDirectory);
        await rename(staging, outputDirectory);
      }
      return result;
    } finally {
      operation.dispose();
      await rm(staging, { recursive: true, force: true });
    }
  }

  async customize(
    result: GenerationResult,
    customizer: Customizer,
    options: { signal?: AbortSignal; timeoutMs?: number } = {},
  ): Promise<void> {
    if (result.dryRun) throw new Error("Cannot customize a dry-run result");
    const currentManifest = await createManifest(result.outputDirectory);
    validateManifest(currentManifest);
    if (currentManifest.sha256 !== result.manifest.sha256)
      throw new Error("Generated output changed before customization");
    const operation = createOperationSignal(
      options.signal,
      options.timeoutMs ?? 120_000,
    );
    const parent = dirname(result.outputDirectory);
    let staging: string | undefined;
    let removeAbortListener = () => {};
    let customization: Promise<void> | undefined;
    try {
      staging = await mkdtemp(
        join(
          parent,
          `.${basename(result.outputDirectory)}.customize-${randomUUID()}-`,
        ),
      );
      const customizationDirectory = staging;
      if (operation.signal.aborted) throw abortError(operation.signal);
      await cp(result.outputDirectory, customizationDirectory, {
        recursive: true,
        preserveTimestamps: true,
      });
      if (operation.signal.aborted) throw abortError(operation.signal);
      const stagingManifest = await createManifest(customizationDirectory);
      validateManifest(stagingManifest);
      if (stagingManifest.sha256 !== result.manifest.sha256)
        throw new Error("Generated output changed during customization setup");

      customization = Promise.resolve().then(() =>
        customizer({
          outputDirectory: customizationDirectory,
          signal: operation.signal,
          manifest: result.manifest,
          provenance: result.provenance,
        }),
      );
      const cancelled = new Promise<never>((_resolve, reject) => {
        const abort = () => reject(abortError(operation.signal));
        operation.signal.addEventListener("abort", abort, { once: true });
        removeAbortListener = () =>
          operation.signal.removeEventListener("abort", abort);
      });
      await Promise.race([customization, cancelled]);
      if (operation.signal.aborted) throw abortError(operation.signal);
      removeAbortListener();
      await promoteCustomizedOutput(
        customizationDirectory,
        result.outputDirectory,
      );
    } catch (error) {
      if (customization && staging) {
        const abandonedStaging = staging;
        void customization
          .finally(() => rm(abandonedStaging, { recursive: true, force: true }))
          .catch(() => undefined);
      }
      throw error;
    } finally {
      removeAbortListener();
      operation.dispose();
      if (staging) await rm(staging, { recursive: true, force: true });
    }
  }
}
