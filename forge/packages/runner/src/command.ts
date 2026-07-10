import { type ChildProcess, spawn } from "node:child_process";
import { createHash, randomUUID } from "node:crypto";
import { constants } from "node:fs";
import { access, mkdir, open, realpath, rm, stat } from "node:fs/promises";
import { isAbsolute, join, relative } from "node:path";
import { StringDecoder } from "node:string_decoder";
import { safeResolve } from "./workspace.js";

export interface CommandRequest {
  executable: string;
  args: readonly string[];
  cwd: string;
  envKeys: readonly string[];
  reason: string;
}

export interface ResourceLimits {
  timeoutMs: number;
  maxOutputBytes: number;
  maxMemoryMb: number;
  maxCpuSeconds: number;
}

export interface CommandPolicy {
  allowExecutable(executable: string, args: readonly string[]): boolean;
  environment: Readonly<Record<string, string | undefined>>;
  secrets?: readonly string[];
  killGraceMs?: number;
}

export interface CommandLog {
  stream: "stdout" | "stderr";
  sequence: number;
  data: string;
  redacted: boolean;
}

export interface CommandResult {
  exitCode: number | null;
  signal: NodeJS.Signals | null;
  timedOut: boolean;
  outputTruncated: boolean;
}

export interface RunningCommand {
  pid: number;
  result: Promise<CommandResult>;
  cancel(): void;
}

export class ApprovalStore {
  private readonly approvals = new Map<string, string>();
  private readonly consumed = new Set<string>();

  approve(id: string, digest: string): void {
    validateApproval(id, digest);
    if (this.consumed.has(id)) throw new Error("approval already consumed");
    const existing = this.approvals.get(id);
    if (existing !== undefined && existing !== digest)
      throw new Error("approval already bound to another command");
    this.approvals.set(id, digest);
  }

  consume(id: string | undefined, digest: string): void {
    if (!id || this.consumed.has(id) || this.approvals.get(id) !== digest)
      throw new Error("valid approval for exact command required");
    this.approvals.delete(id);
    this.consumed.add(id);
  }
}

export class StreamingRedactor {
  private readonly decoder = new StringDecoder("utf8");
  private readonly secrets: readonly string[];
  private readonly retainedCharacters: number;
  private pending = "";

  constructor(secrets: readonly string[]) {
    this.secrets = [...new Set(secrets.filter(Boolean))].sort(
      (a, b) => b.length - a.length,
    );
    this.retainedCharacters = Math.max(
      0,
      ...this.secrets.map((secret) => secret.length - 1),
    );
  }

  write(chunk: Buffer): { data: string; redacted: boolean } {
    this.pending += this.decoder.write(chunk);
    let emitLength = Math.max(0, this.pending.length - this.retainedCharacters);
    let adjusted = true;
    while (adjusted) {
      adjusted = false;
      for (const secret of this.secrets) {
        const start = this.pending.lastIndexOf(secret, emitLength - 1);
        if (
          start >= 0 &&
          start < emitLength &&
          start + secret.length > emitLength
        ) {
          emitLength = start;
          adjusted = true;
        }
      }
    }
    const source = this.pending.slice(0, emitLength);
    this.pending = this.pending.slice(emitLength);
    return this.redact(source);
  }

  end(): { data: string; redacted: boolean } {
    const source = this.pending + this.decoder.end();
    this.pending = "";
    return this.redact(source);
  }

  private redact(source: string): { data: string; redacted: boolean } {
    const data = this.secrets.reduce(
      (result, secret) => result.split(secret).join("[REDACTED]"),
      source,
    );
    return { data, redacted: data !== source };
  }
}

export class CommandExecutor {
  private readonly running = new Map<string, ChildProcess>();

  constructor(
    private readonly workspaceRoot: string,
    private readonly policy: CommandPolicy,
    private readonly approvals: ApprovalStore,
  ) {}

  async execute(
    commandId: string,
    request: CommandRequest,
    limits: ResourceLimits,
    approvalId: string | undefined,
    onLog: (log: CommandLog) => void,
  ): Promise<RunningCommand> {
    validateRequest(request, limits);
    if (this.running.has(commandId))
      throw new Error(`command already running: ${commandId}`);
    const executable = await validateExecutable(request.executable);
    const policyException = !this.policy.allowExecutable(executable, request.args);
    const requestedCwd = safeResolve(this.workspaceRoot, request.cwd);
    const root = await realpath(this.workspaceRoot);
    const cwd = await realpath(requestedCwd);
    const fromRoot = relative(root, cwd);
    if (fromRoot.startsWith("..") || isAbsolute(fromRoot))
      throw new Error("command cwd escapes workspace");
    if (process.platform !== "darwin")
      throw new Error("enforceable command confinement is unsupported");
    if (policyException)
      this.approvals.consume(approvalId, commandDigest(request, limits));
    const env: NodeJS.ProcessEnv = {};
    for (const key of new Set(request.envKeys)) {
      const value = this.policy.environment[key];
      if (value !== undefined) env[key] = value;
    }
    const ioRoot = join(root, ".forge-runner-io");
    await mkdir(ioRoot, { recursive: true, mode: 0o700 });
    const nonce = randomUUID();
    const stdoutPath = join(ioRoot, `${nonce}.stdout`);
    const stderrPath = join(ioRoot, `${nonce}.stderr`);
    const stdoutFile = await open(
      stdoutPath,
      constants.O_CREAT |
        constants.O_EXCL |
        constants.O_WRONLY |
        constants.O_NOFOLLOW,
      0o600,
    );
    const stderrFile = await open(
      stderrPath,
      constants.O_CREAT |
        constants.O_EXCL |
        constants.O_WRONLY |
        constants.O_NOFOLLOW,
      0o600,
    );
    const profile = sandboxProfile();
    let child: ChildProcess;
    try {
      child = spawn(
        "/usr/bin/sandbox-exec",
        [
          "-p",
          profile,
          "-D",
          `WORKSPACE=${root}`,
          executable,
          ...request.args,
        ],
        {
          cwd,
          env,
          shell: false,
          stdio: ["ignore", stdoutFile.fd, stderrFile.fd],
          windowsHide: true,
        },
      );
    } catch (error) {
      await Promise.all([stdoutFile.close(), stderrFile.close()]);
      await rm(stdoutPath, { force: true });
      await rm(stderrPath, { force: true });
      throw error;
    }
    await Promise.all([stdoutFile.close(), stderrFile.close()]);
    this.running.set(commandId, child);
    const pid = child.pid;
    if (!pid) {
      this.running.delete(commandId);
      await rm(stdoutPath, { force: true });
      await rm(stderrPath, { force: true });
      throw new Error("command failed to start");
    }
    let sequence = 0;
    let outputBytes = 0;
    let outputTruncated = false;
    let timedOut = false;
    const positions = { stdout: 0, stderr: 0 };
    const redactors = {
      stdout: new StreamingRedactor(this.policy.secrets ?? []),
      stderr: new StreamingRedactor(this.policy.secrets ?? []),
    };
    const emit = (
      stream: "stdout" | "stderr",
      value: { data: string; redacted: boolean },
    ): void => {
      if (value.data.length === 0) return;
      onLog({ stream, sequence: ++sequence, ...value });
    };
    const drain = async (stream: "stdout" | "stderr"): Promise<void> => {
      if (outputTruncated) return;
      const path = stream === "stdout" ? stdoutPath : stderrPath;
      const file = await open(path, constants.O_RDONLY | constants.O_NOFOLLOW);
      try {
        const info = await file.stat();
        if (!info.isFile())
          throw new Error("command output is not a regular file");
        while (positions[stream] < info.size && !outputTruncated) {
          const remaining = limits.maxOutputBytes - outputBytes;
          if (remaining <= 0) {
            outputTruncated = true;
            break;
          }
          const buffer = Buffer.allocUnsafe(
            Math.min(64 * 1024, remaining, info.size - positions[stream]),
          );
          const { bytesRead } = await file.read(
            buffer,
            0,
            buffer.length,
            positions[stream],
          );
          if (bytesRead === 0) break;
          positions[stream] += bytesRead;
          outputBytes += bytesRead;
          emit(stream, redactors[stream].write(buffer.subarray(0, bytesRead)));
          if (
            outputBytes === limits.maxOutputBytes &&
            positions[stream] < info.size
          )
            outputTruncated = true;
        }
      } finally {
        await file.close();
      }
    };
    let draining = Promise.resolve();
    const poll = setInterval(() => {
      draining = draining.then(async () => {
        await drain("stdout");
        await drain("stderr");
      });
    }, 10);
    poll.unref();
    const terminate = (): void => {
      if (child.exitCode !== null || child.signalCode !== null) return;
      child.kill("SIGTERM");
      setTimeout(
        () => child.kill("SIGKILL"),
        this.policy.killGraceMs ?? 2_000,
      ).unref();
    };
    const timeout = setTimeout(() => {
      timedOut = true;
      terminate();
    }, limits.timeoutMs);
    timeout.unref();
    const result = new Promise<CommandResult>((resolveResult, reject) => {
      child.once("error", (error) => {
        clearTimeout(timeout);
        clearInterval(poll);
        this.running.delete(commandId);
        void cleanupOutput(stdoutPath, stderrPath).then(
          () => reject(error),
          reject,
        );
      });
      child.once("close", (exitCode, signal) => {
        clearTimeout(timeout);
        clearInterval(poll);
        this.running.delete(commandId);
        void draining
          .then(async () => {
            await drain("stdout");
            await drain("stderr");
            emit("stdout", redactors.stdout.end());
            emit("stderr", redactors.stderr.end());
            await cleanupOutput(stdoutPath, stderrPath);
            resolveResult({ exitCode, signal, timedOut, outputTruncated });
          })
          .catch(reject);
      });
    });
    return { pid, result, cancel: terminate };
  }

  cancel(commandId: string): boolean {
    const child = this.running.get(commandId);
    if (!child) return false;
    child.kill("SIGTERM");
    return true;
  }
}

export function commandDigest(
  request: CommandRequest,
  limits: ResourceLimits,
): string {
  return createHash("sha256")
    .update(JSON.stringify({ request, limits }))
    .digest("hex");
}

export function createRedactor(
  secrets: readonly string[],
): (value: string) => string {
  const ordered = [...new Set(secrets.filter(Boolean))].sort(
    (a, b) => b.length - a.length,
  );
  return (value) =>
    ordered.reduce(
      (result, secret) => result.split(secret).join("[REDACTED]"),
      value,
    );
}

export async function validateExecutable(executable: string): Promise<string> {
  if (!isAbsolute(executable) || executable.includes("\0"))
    throw new Error("executable must be an absolute path");
  const resolved = await realpath(executable);
  const info = await stat(resolved);
  if (!info.isFile()) throw new Error("executable must be a regular file");
  await access(resolved, constants.X_OK);
  return resolved;
}

function sandboxProfile(): string {
  return `(version 1)\n(deny default)\n(allow process*)\n(allow file-read*)\n(deny file-read* (subpath "/Users"))\n(allow file-read* (subpath (param "WORKSPACE")))\n(allow sysctl-read)\n(allow mach-lookup)\n(allow network*)\n(allow file-write* (subpath (param "WORKSPACE")))`;
}

async function cleanupOutput(...paths: string[]): Promise<void> {
  await Promise.all(paths.map((path) => rm(path, { force: true })));
}

function validateApproval(id: string, digest: string): void {
  if (!id || !/^[a-f0-9]{64}$/.test(digest))
    throw new Error("invalid approval binding");
}

function validateRequest(
  request: CommandRequest,
  limits: ResourceLimits,
): void {
  if (!request.executable || request.executable.includes("\0"))
    throw new Error("invalid executable");
  if (
    request.args.length > 256 ||
    request.args.some((arg) => arg.length > 4096 || arg.includes("\0"))
  ) {
    throw new Error("invalid command arguments");
  }
  if (!request.reason.trim()) throw new Error("command reason required");
  if (request.envKeys.some((key) => !/^[A-Z_][A-Z0-9_]*$/.test(key)))
    throw new Error("invalid environment key");
  for (const [name, value] of Object.entries(limits)) {
    if (!Number.isSafeInteger(value) || value <= 0)
      throw new Error(`invalid resource limit: ${name}`);
  }
  if (limits.timeoutMs > 86_400_000)
    throw new Error("timeout exceeds policy maximum");
}
