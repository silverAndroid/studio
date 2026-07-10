import { createHash } from "node:crypto";
import { lstat, readdir, readFile } from "node:fs/promises";
import { isAbsolute, posix, relative, resolve, sep } from "node:path";
import type { GenerationManifest, ManifestEntry } from "./types.js";

export const validateRelativePath = (path: string): string => {
  if (
    path.length === 0 ||
    path.length > 4096 ||
    path.includes("\0") ||
    path.includes("\\") ||
    isAbsolute(path)
  )
    throw new Error(`Unsafe manifest path: ${path}`);
  const normalized = posix.normalize(path);
  if (
    normalized !== path ||
    normalized === "." ||
    normalized === ".." ||
    normalized.startsWith("../") ||
    path.split("/").some((part) => part === "" || part === "." || part === "..")
  )
    throw new Error(`Unsafe manifest path: ${path}`);
  return path;
};

export const confinedPath = (root: string, path: string): string => {
  validateRelativePath(path);
  const resolvedRoot = resolve(root);
  const candidate = resolve(resolvedRoot, path);
  const rel = relative(resolvedRoot, candidate);
  if (rel === ".." || rel.startsWith(`..${sep}`) || isAbsolute(rel))
    throw new Error(`Path escapes staging directory: ${path}`);
  return candidate;
};

const hashFile = async (path: string): Promise<string> =>
  createHash("sha256")
    .update(await readFile(path))
    .digest("hex");

export const createManifest = async (
  root: string,
  limits: { maxEntries?: number; maxTotalBytes?: number } = {},
): Promise<GenerationManifest> => {
  const maxEntries = limits.maxEntries ?? 100_000;
  const maxTotalBytes = limits.maxTotalBytes ?? 1_073_741_824;
  const entries: ManifestEntry[] = [];
  let totalBytes = 0;
  const visit = async (directory: string, prefix: string): Promise<void> => {
    const names = (await readdir(directory)).sort((a, b) => a.localeCompare(b));
    for (const name of names) {
      const path = prefix ? `${prefix}/${name}` : name;
      validateRelativePath(path);
      const absolute = confinedPath(root, path);
      const stat = await lstat(absolute);
      if (stat.isSymbolicLink())
        throw new Error(
          `Symbolic links are forbidden in generated output: ${path}`,
        );
      if (!stat.isFile() && !stat.isDirectory())
        throw new Error(`Unsupported generated entry: ${path}`);
      if (entries.length >= maxEntries)
        throw new Error(`Generated manifest exceeds ${maxEntries} entries`);
      if (stat.isDirectory()) {
        entries.push({
          path,
          kind: "directory",
          mode: stat.mode & 0o777,
          size: 0,
          sha256: null,
        });
        await visit(absolute, path);
      } else {
        totalBytes += stat.size;
        if (totalBytes > maxTotalBytes)
          throw new Error(`Generated output exceeds ${maxTotalBytes} bytes`);
        entries.push({
          path,
          kind: "file",
          mode: stat.mode & 0o777,
          size: stat.size,
          sha256: await hashFile(absolute),
        });
      }
    }
  };
  await visit(resolve(root), "");
  entries.sort((a, b) => a.path.localeCompare(b.path));
  const sha256 = createHash("sha256")
    .update(JSON.stringify(entries))
    .digest("hex");
  return { version: 1, entries, sha256 };
};

export const validateManifest = (manifest: GenerationManifest): void => {
  if (manifest.version !== 1) throw new Error("Unsupported manifest version");
  const paths = new Set<string>();
  const foldedPaths = new Set<string>();
  for (const entry of manifest.entries) {
    validateRelativePath(entry.path);
    if (paths.has(entry.path))
      throw new Error(`Duplicate manifest path: ${entry.path}`);
    const folded = entry.path.toLocaleLowerCase("en-US");
    if (foldedPaths.has(folded))
      throw new Error(
        `Case-insensitive manifest path collision: ${entry.path}`,
      );
    paths.add(entry.path);
    foldedPaths.add(folded);
    if (entry.kind === "file" && !/^[a-f0-9]{64}$/.test(entry.sha256 ?? ""))
      throw new Error(`Invalid file hash: ${entry.path}`);
    if (
      entry.kind === "directory" &&
      (entry.sha256 !== null || entry.size !== 0)
    )
      throw new Error(`Invalid directory entry: ${entry.path}`);
  }
  const hash = createHash("sha256")
    .update(JSON.stringify([...manifest.entries]))
    .digest("hex");
  if (hash !== manifest.sha256) throw new Error("Manifest hash mismatch");
};
