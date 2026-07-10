import { randomUUID } from "node:crypto";
import {
  chmod,
  lstat,
  mkdir,
  readFile,
  rename,
  rm,
  writeFile,
} from "node:fs/promises";
import {
  dirname,
  isAbsolute,
  join,
  normalize,
  relative,
  resolve,
  sep,
} from "node:path";
import { type ChunkStore, digest, validateHash } from "./chunk-store.js";

export interface ManifestEntry {
  path: string;
  kind: "file" | "directory" | "symlink";
  size: number;
  sha256: string | null;
  mode: number;
}

const VERSION_FILE = ".forge-workspace-version";

export class WorkspaceStore {
  constructor(
    readonly root: string,
    private readonly chunks: ChunkStore,
  ) {}

  async currentVersion(): Promise<string | null> {
    try {
      return (await readFile(join(this.root, VERSION_FILE), "utf8")).trim();
    } catch (error) {
      if (isNotFound(error)) return null;
      throw error;
    }
  }

  async apply(
    baseVersion: string | null,
    targetVersion: string,
    manifest: readonly ManifestEntry[],
  ): Promise<void> {
    validateHash(targetVersion);
    if (baseVersion !== null) validateHash(baseVersion);
    const current = await this.currentVersion();
    if (current !== baseVersion)
      throw new WorkspaceConflictError(baseVersion, current);
    validateManifest(manifest);
    await assertNoSymlinksInPath(dirname(this.root), this.root);
    const parent = dirname(this.root);
    await mkdir(parent, { recursive: true });
    const staging = join(parent, `.${this.baseName()}.staging-${randomUUID()}`);
    const backup = join(parent, `.${this.baseName()}.backup-${randomUUID()}`);
    await mkdir(staging, { mode: 0o700 });
    try {
      for (const entry of [...manifest].sort(
        (a, b) => depth(a.path) - depth(b.path),
      )) {
        const destination = safeResolve(staging, entry.path);
        if (entry.kind === "symlink")
          throw new Error(`symlink entries are not permitted: ${entry.path}`);
        if (entry.kind === "directory") {
          await mkdir(destination, { recursive: true, mode: entry.mode });
          await chmod(destination, entry.mode);
          continue;
        }
        if (entry.sha256 === null)
          throw new Error(`file has no digest: ${entry.path}`);
        const data = await this.chunks.read(entry.sha256);
        if (data.byteLength !== entry.size)
          throw new Error(`size mismatch: ${entry.path}`);
        await mkdir(dirname(destination), { recursive: true, mode: 0o700 });
        await writeFile(destination, data, { mode: entry.mode, flag: "wx" });
      }
      await writeFile(join(staging, VERSION_FILE), `${targetVersion}\n`, {
        mode: 0o600,
        flag: "wx",
      });
      if (await exists(this.root)) await rename(this.root, backup);
      try {
        await rename(staging, this.root);
      } catch (error) {
        if (await exists(backup)) await rename(backup, this.root);
        throw error;
      }
      await rm(backup, { force: true, recursive: true });
    } catch (error) {
      await rm(staging, { force: true, recursive: true });
      throw error;
    }
  }

  async manifestVersion(entries: readonly ManifestEntry[]): Promise<string> {
    validateManifest(entries);
    const canonical = [...entries]
      .sort((a, b) => a.path.localeCompare(b.path))
      .map(
        ({ path, kind, size, sha256, mode }) =>
          `${path}\0${kind}\0${size}\0${sha256 ?? ""}\0${mode}\n`,
      )
      .join("");
    return digest(Buffer.from(canonical));
  }

  private baseName(): string {
    return this.root.slice(dirname(this.root).length + 1);
  }
}

export class WorkspaceConflictError extends Error {
  constructor(expected: string | null, actual: string | null) {
    super(
      `workspace base conflict: expected ${expected ?? "empty"}, found ${actual ?? "empty"}`,
    );
    this.name = "WorkspaceConflictError";
  }
}

export function safeResolve(root: string, path: string): string {
  if (!path || path.includes("\0") || isAbsolute(path) || path.includes("\\")) {
    throw new Error(`unsafe workspace path: ${path}`);
  }
  const normalized = normalize(path);
  if (normalized === ".." || normalized.startsWith(`..${sep}`)) {
    throw new Error(`unsafe workspace path: ${path}`);
  }
  const destination = resolve(root, normalized);
  const fromRoot = relative(resolve(root), destination);
  if (fromRoot.startsWith("..") || isAbsolute(fromRoot))
    throw new Error(`path escapes workspace: ${path}`);
  return destination;
}

function validateManifest(manifest: readonly ManifestEntry[]): void {
  const paths = new Set<string>();
  for (const entry of manifest) {
    safeResolve("/workspace", entry.path);
    if (normalize(entry.path) === ".")
      throw new Error("workspace root cannot be a manifest entry");
    if (paths.has(entry.path))
      throw new Error(`duplicate manifest path: ${entry.path}`);
    paths.add(entry.path);
    if (!Number.isSafeInteger(entry.size) || entry.size < 0)
      throw new Error(`invalid size: ${entry.path}`);
    if (!Number.isInteger(entry.mode) || entry.mode < 0 || entry.mode > 0o777)
      throw new Error(`invalid mode: ${entry.path}`);
    if (entry.kind === "file") {
      if (entry.sha256 === null)
        throw new Error(`file has no digest: ${entry.path}`);
      validateHash(entry.sha256);
    } else if (entry.sha256 !== null || entry.size !== 0) {
      throw new Error(`invalid non-file metadata: ${entry.path}`);
    }
    for (const ancestor of ancestors(entry.path)) {
      const parent = manifest.find(({ path }) => path === ancestor);
      if (parent && parent.kind !== "directory")
        throw new Error(`non-directory parent: ${ancestor}`);
    }
  }
}

async function assertNoSymlinksInPath(
  parent: string,
  target: string,
): Promise<void> {
  let cursor = resolve(parent);
  const end = resolve(target);
  while (cursor !== end) {
    const remainder = relative(cursor, end).split(sep)[0];
    if (!remainder) break;
    cursor = join(cursor, remainder);
    try {
      if ((await lstat(cursor)).isSymbolicLink())
        throw new Error(`symlink workspace path: ${cursor}`);
    } catch (error) {
      if (!isNotFound(error)) throw error;
      return;
    }
  }
}

function ancestors(path: string): string[] {
  const parts = path.split("/");
  return Array.from({ length: Math.max(0, parts.length - 1) }, (_, index) =>
    parts.slice(0, index + 1).join("/"),
  );
}

function depth(path: string): number {
  return path.split("/").length;
}

async function exists(path: string): Promise<boolean> {
  try {
    await lstat(path);
    return true;
  } catch (error) {
    if (isNotFound(error)) return false;
    throw error;
  }
}

function isNotFound(error: unknown): boolean {
  return error instanceof Error && "code" in error && error.code === "ENOENT";
}
