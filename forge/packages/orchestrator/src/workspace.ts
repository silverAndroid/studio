import { spawn } from "node:child_process";
import { createHash } from "node:crypto";
import { mkdir, realpath, rename, rm, stat } from "node:fs/promises";
import { basename, isAbsolute, join, relative, resolve, sep } from "node:path";

export interface CommandResult {
  code: number;
  stdout: string;
  stderr: string;
  timedOut: boolean;
}

export interface CommandExecutor {
  run(
    executable: string,
    args: readonly string[],
    options: {
      cwd: string;
      timeoutMs: number;
      maxOutputBytes: number;
      signal?: AbortSignal;
      env?: NodeJS.ProcessEnv;
    },
  ): Promise<CommandResult>;
}

export class SpawnCommandExecutor implements CommandExecutor {
  async run(
    executable: string,
    args: readonly string[],
    options: {
      cwd: string;
      timeoutMs: number;
      maxOutputBytes: number;
      signal?: AbortSignal;
      env?: NodeJS.ProcessEnv;
    },
  ): Promise<CommandResult> {
    return new Promise((resolveResult, reject) => {
      const child = spawn(executable, args, {
        cwd: options.cwd,
        env: options.env,
        shell: false,
        stdio: ["ignore", "pipe", "pipe"],
      });
      let stdout: Buffer<ArrayBufferLike> = Buffer.alloc(0);
      let stderr: Buffer<ArrayBufferLike> = Buffer.alloc(0);
      let timedOut = false;
      const append = (
        current: Buffer<ArrayBufferLike>,
        chunk: Buffer<ArrayBufferLike>,
      ): Buffer<ArrayBufferLike> =>
        Buffer.concat([current, chunk]).subarray(0, options.maxOutputBytes);
      child.stdout.on("data", (chunk: Buffer) => {
        stdout = append(stdout, chunk);
      });
      child.stderr.on("data", (chunk: Buffer) => {
        stderr = append(stderr, chunk);
      });
      const terminate = () => child.kill("SIGTERM");
      options.signal?.addEventListener("abort", terminate, { once: true });
      const timer = setTimeout(() => {
        timedOut = true;
        terminate();
      }, options.timeoutMs);
      timer.unref();
      child.once("error", reject);
      child.once("close", (code) => {
        clearTimeout(timer);
        options.signal?.removeEventListener("abort", terminate);
        resolveResult({
          code: code ?? 1,
          stdout: stdout.toString("utf8"),
          stderr: stderr.toString("utf8"),
          timedOut,
        });
      });
    });
  }
}

export const sanitizeWorkspaceSegment = (value: string): string => {
  const result = value
    .normalize("NFKD")
    .toLowerCase()
    .replace(/[^a-z0-9._-]+/g, "-")
    .replace(/(?:\.\.)+/g, "-")
    .replace(/^[.-]+|[.-]+$/g, "")
    .replace(/-+/g, "-")
    .slice(0, 80);
  if (!result || result === "." || result === "..")
    throw new Error("Invalid workspace name");
  return result;
};

export const deterministicWorkspaceName = (
  identifier: string,
  externalId: string,
): string => {
  const prefix = sanitizeWorkspaceSegment(identifier);
  const suffix = createHash("sha256")
    .update(externalId)
    .digest("hex")
    .slice(0, 10);
  return `${prefix}-${suffix}`;
};

const inside = (root: string, candidate: string): boolean => {
  const path = relative(root, candidate);
  return (
    path === "" ||
    (!path.startsWith(`..${sep}`) && path !== ".." && !isAbsolute(path))
  );
};

export const confinedPath = (root: string, path = "."): string => {
  if (isAbsolute(path))
    throw new Error("Absolute workspace paths are forbidden");
  const candidate = resolve(root, path);
  if (!inside(resolve(root), candidate))
    throw new Error("Workspace path escapes root");
  return candidate;
};

export const assertNoSymlinkEscape = async (
  root: string,
  path = ".",
): Promise<string> => {
  const rootReal = await realpath(root);
  const candidate = confinedPath(root, path);
  let probe = candidate;
  for (;;) {
    try {
      const resolved = await realpath(probe);
      if (!inside(rootReal, resolved))
        throw new Error("Workspace symlink escapes root");
      return candidate;
    } catch (cause) {
      if ((cause as NodeJS.ErrnoException).code !== "ENOENT") throw cause;
      const parent = resolve(probe, "..");
      if (parent === probe) throw cause;
      probe = parent;
    }
  }
};

export interface ExistingRepository {
  cloneUrl: string;
  ref?: string;
}

export interface HookSpec {
  name: string;
  target: "orchestrator" | "local_macos" | "capability";
  capability?: string;
  command: string[];
  cwd: string;
  timeoutMs: number;
}

export class WorkspaceManager {
  readonly root: string;
  readonly archiveRoot: string;

  constructor(
    root: string,
    private readonly executor: CommandExecutor = new SpawnCommandExecutor(),
  ) {
    this.root = resolve(root);
    this.archiveRoot = join(this.root, ".archive");
  }

  path(identifier: string, externalId: string): string {
    return join(this.root, deterministicWorkspaceName(identifier, externalId));
  }

  async createOrReuse(
    identifier: string,
    externalId: string,
    repository?: ExistingRepository,
  ): Promise<{ path: string; reused: boolean }> {
    await mkdir(this.root, { recursive: true });
    const path = this.path(identifier, externalId);
    try {
      const metadata = await stat(path);
      if (!metadata.isDirectory())
        throw new Error(`Workspace collision at ${path}`);
      await assertNoSymlinkEscape(this.root, basename(path));
      return { path, reused: true };
    } catch (cause) {
      if ((cause as NodeJS.ErrnoException).code !== "ENOENT") throw cause;
    }
    await mkdir(path, { recursive: false, mode: 0o700 });
    try {
      if (repository) {
        await this.mustRun(
          "git",
          ["clone", "--no-checkout", "--", repository.cloneUrl, "."],
          path,
        );
        await this.mustRun(
          "git",
          ["fetch", "--prune", "origin", repository.ref ?? "HEAD"],
          path,
        );
        await this.mustRun("git", ["checkout", "--detach", "FETCH_HEAD"], path);
        await this.mustRun("jj", ["git", "init", "--colocate"], path);
      } else {
        await this.mustRun("git", ["init", "--initial-branch=main"], path);
        await this.mustRun("jj", ["git", "init", "--colocate"], path);
      }
      return { path, reused: false };
    } catch (cause) {
      await rm(path, { recursive: true, force: true });
      throw cause;
    }
  }

  async status(path: string): Promise<string> {
    return (await this.jj(path, ["status", "--color=never"])).stdout;
  }

  async diff(path: string): Promise<string> {
    return (await this.jj(path, ["diff", "--git", "--color=never"])).stdout;
  }

  async snapshot(path: string, message: string): Promise<void> {
    await this.jj(path, ["describe", "-m", message]);
    await this.jj(path, ["new"]);
  }

  async undo(path: string): Promise<void> {
    await this.jj(path, ["undo"]);
  }

  async bookmark(path: string, name: string, revision = "@"): Promise<void> {
    if (
      !/^[A-Za-z0-9][A-Za-z0-9._/-]{0,127}$/.test(name) ||
      name.includes("..")
    )
      throw new Error("Invalid bookmark name");
    await this.jj(path, ["bookmark", "set", name, "-r", revision]);
  }

  async push(path: string, bookmark: string, remote = "origin"): Promise<void> {
    if (!/^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$/.test(remote))
      throw new Error("Invalid remote name");
    await this.jj(path, [
      "git",
      "push",
      "--remote",
      remote,
      "--bookmark",
      bookmark,
    ]);
  }

  async runHook(
    workspace: string,
    hook: HookSpec,
    signal?: AbortSignal,
  ): Promise<CommandResult> {
    if (hook.target !== "orchestrator")
      throw new Error(
        `Hook ${hook.name} requires runner target ${hook.target}`,
      );
    if (hook.command.length === 0)
      throw new Error(`Hook ${hook.name} has no command`);
    const cwd = await assertNoSymlinkEscape(workspace, hook.cwd);
    const [executable, ...args] = hook.command;
    if (!executable) throw new Error(`Hook ${hook.name} has no executable`);
    const result = await this.executor.run(executable, args, {
      cwd,
      timeoutMs: hook.timeoutMs,
      maxOutputBytes: 1_048_576,
      signal,
    });
    if (result.timedOut) throw new Error(`Hook ${hook.name} timed out`);
    if (result.code !== 0)
      throw new Error(`Hook ${hook.name} failed: ${result.stderr}`);
    return result;
  }

  async archive(path: string): Promise<string> {
    const workspace = await assertNoSymlinkEscape(
      this.root,
      relative(this.root, path),
    );
    await mkdir(this.archiveRoot, { recursive: true });
    const destination = join(
      this.archiveRoot,
      `${basename(workspace)}-${Date.now()}`,
    );
    await rename(workspace, destination);
    return destination;
  }

  async delete(path: string, explicit: boolean): Promise<void> {
    if (!explicit)
      throw new Error("Explicit workspace deletion confirmation required");
    const candidate = await assertNoSymlinkEscape(
      this.root,
      relative(this.root, path),
    );
    if (candidate === this.root || candidate === this.archiveRoot)
      throw new Error("Refusing to delete workspace root");
    await rm(candidate, { recursive: true, force: false });
  }

  private async jj(path: string, args: string[]): Promise<CommandResult> {
    const cwd = await assertNoSymlinkEscape(
      this.root,
      relative(this.root, path),
    );
    return this.mustRun("jj", args, cwd);
  }

  private async mustRun(
    executable: string,
    args: string[],
    cwd: string,
  ): Promise<CommandResult> {
    const result = await this.executor.run(executable, args, {
      cwd,
      timeoutMs: 120_000,
      maxOutputBytes: 4_194_304,
    });
    if (result.timedOut) throw new Error(`${executable} timed out`);
    if (result.code !== 0)
      throw new Error(
        `${executable} failed (${result.code}): ${result.stderr}`,
      );
    return result;
  }
}
