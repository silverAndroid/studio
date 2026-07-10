import { spawn } from "node:child_process";
import { realpath } from "node:fs/promises";
import { isAbsolute, relative, sep } from "node:path";
import { confinedPath } from "./manifest.js";
import type {
  ValidationCommand,
  ValidationCommandResult,
  ValidationRunner,
  ValidationRunOptions,
} from "./types.js";

const inheritedEnvironmentKeys =
  process.platform === "win32"
    ? ["PATH", "PATHEXT", "SystemRoot", "WINDIR", "COMSPEC"]
    : ["PATH"];

const validationEnvironment = (
  commandEnvironment: Readonly<Record<string, string>> | undefined,
): NodeJS.ProcessEnv => {
  const environment: NodeJS.ProcessEnv = {};
  for (const key of inheritedEnvironmentKeys) {
    const value = process.env[key];
    if (value !== undefined) environment[key] = value;
  }
  return { ...environment, ...commandEnvironment };
};

const assertRealPathConfined = async (
  rootDirectory: string,
  relativeDirectory: string,
): Promise<string> => {
  const root = await realpath(rootDirectory);
  const candidate = await realpath(
    relativeDirectory === "."
      ? rootDirectory
      : confinedPath(rootDirectory, relativeDirectory),
  );
  const rel = relative(root, candidate);
  if (rel === ".." || rel.startsWith(`..${sep}`) || isAbsolute(rel))
    throw new Error(`Validation cwd escapes output: ${relativeDirectory}`);
  return candidate;
};

export class SpawnValidationRunner implements ValidationRunner {
  async run(
    command: ValidationCommand,
    options: ValidationRunOptions,
  ): Promise<ValidationCommandResult> {
    if (!command.name.trim() || !command.executable.trim())
      throw new Error("Validation command name and executable are required");
    if (command.args.some((arg) => arg.includes("\0")))
      throw new Error("Validation arguments cannot contain NUL bytes");
    const cwd = await assertRealPathConfined(
      options.rootDirectory,
      command.cwd ?? ".",
    );
    const timeoutMs = command.timeoutMs ?? options.defaultTimeoutMs ?? 120_000;
    const maxOutputBytes = options.maxOutputBytes ?? 4_194_304;
    if (!Number.isSafeInteger(timeoutMs) || timeoutMs <= 0)
      throw new Error("Validation timeout must be a positive integer");
    if (!Number.isSafeInteger(maxOutputBytes) || maxOutputBytes <= 0)
      throw new Error("Validation output limit must be a positive integer");
    if (options.signal?.aborted) throw options.signal.reason;

    return new Promise((resolveResult, reject) => {
      const startedAt = Date.now();
      const child = spawn(command.executable, [...command.args], {
        cwd,
        env: validationEnvironment(command.env),
        shell: false,
        stdio: ["ignore", "pipe", "pipe"],
      });
      let stdout: Buffer<ArrayBufferLike> = Buffer.alloc(0);
      let stderr: Buffer<ArrayBufferLike> = Buffer.alloc(0);
      let capturedBytes = 0;
      let outputTruncated = false;
      let timedOut = false;
      let cancelled = false;
      const append = (
        current: Buffer<ArrayBufferLike>,
        chunk: Buffer<ArrayBufferLike>,
      ): Buffer<ArrayBufferLike> => {
        const remaining = Math.max(0, maxOutputBytes - capturedBytes);
        const captured = chunk.subarray(0, remaining);
        capturedBytes += captured.length;
        if (captured.length < chunk.length) outputTruncated = true;
        return Buffer.concat([current, captured]);
      };
      child.stdout.on("data", (chunk: Buffer) => {
        stdout = append(stdout, chunk);
      });
      child.stderr.on("data", (chunk: Buffer) => {
        stderr = append(stderr, chunk);
      });
      const cancel = () => {
        cancelled = true;
        child.kill("SIGTERM");
      };
      options.signal?.addEventListener("abort", cancel, { once: true });
      const timer = setTimeout(() => {
        timedOut = true;
        child.kill("SIGTERM");
      }, timeoutMs);
      timer.unref();
      child.once("error", (error) => {
        clearTimeout(timer);
        options.signal?.removeEventListener("abort", cancel);
        reject(error);
      });
      child.once("close", (exitCode, signal) => {
        clearTimeout(timer);
        options.signal?.removeEventListener("abort", cancel);
        resolveResult({
          command,
          exitCode,
          signal,
          stdout: stdout.toString("utf8"),
          stderr: stderr.toString("utf8"),
          timedOut,
          cancelled,
          outputTruncated,
          durationMs: Date.now() - startedAt,
        });
      });
    });
  }
}

export const runValidations = async (
  runner: ValidationRunner,
  commands: readonly ValidationCommand[],
  options: ValidationRunOptions,
): Promise<readonly ValidationCommandResult[]> => {
  const results: ValidationCommandResult[] = [];
  for (const command of commands) {
    if (options.signal?.aborted) throw options.signal.reason;
    const result = await runner.run(command, options);
    results.push(result);
    if (result.exitCode !== 0 || result.timedOut || result.cancelled) break;
  }
  return results;
};
