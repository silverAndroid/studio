import { mkdtemp, readFile, rm, symlink, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { afterEach, describe, expect, it } from "vitest";
import { ChunkStore, digest } from "./chunk-store.js";
import {
  safeResolve,
  WorkspaceConflictError,
  WorkspaceStore,
} from "./workspace.js";

const temporary: string[] = [];
afterEach(async () =>
  Promise.all(
    temporary
      .splice(0)
      .map((path) => rm(path, { recursive: true, force: true })),
  ),
);

async function temp(): Promise<string> {
  const path = await mkdtemp(join(tmpdir(), "forge-runner-"));
  temporary.push(path);
  return path;
}

describe("ChunkStore", () => {
  it("accepts ordered chunks only after validating the final digest", async () => {
    const root = await temp();
    const store = new ChunkStore(join(root, "chunks"));
    const content = Buffer.from("validated content");
    const hash = digest(content);
    await store.append(hash, 0, content.subarray(0, 5), false);
    await expect(
      store.append(hash, 4, content.subarray(5), true),
    ).rejects.toThrow("expected offset");
    await store.append(hash, 5, content.subarray(5), true);
    expect(await store.read(hash)).toEqual(content);
  });

  it("rejects corrupt content", async () => {
    const store = new ChunkStore(join(await temp(), "chunks"));
    await expect(
      store.append("0".repeat(64), 0, Buffer.from("bad"), true),
    ).rejects.toThrow("digest mismatch");
  });

  it("does not follow target or partial symlinks", async () => {
    const root = await temp();
    const chunks = join(root, "chunks");
    const store = new ChunkStore(chunks);
    await store.initialize();
    const victim = join(root, "victim");
    await writeFile(victim, "unchanged");
    const hash = digest(Buffer.from("content"));
    await symlink(victim, join(chunks, hash));
    await expect(store.has(hash)).rejects.toThrow("regular file");
    await rm(join(chunks, hash));
    await symlink(victim, join(chunks, `${hash}.partial`));
    await expect(
      store.append(hash, 1, Buffer.from("content"), true),
    ).rejects.toThrow();
    expect(await readFile(victim, "utf8")).toBe("unchanged");
  });

  it("enforces a bounded chunk size before digesting", async () => {
    const store = new ChunkStore(join(await temp(), "chunks"), 4);
    await expect(
      store.append(digest(Buffer.from("12345")), 0, Buffer.from("12345"), true),
    ).rejects.toThrow("size limit");
  });
});

describe("WorkspaceStore", () => {
  it("atomically applies validated files and detects base conflicts", async () => {
    const root = await temp();
    const chunks = new ChunkStore(join(root, "chunks"));
    const content = Buffer.from("hello");
    const hash = digest(content);
    await chunks.append(hash, 0, content, true);
    const workspace = new WorkspaceStore(join(root, "workspace"), chunks);
    const version = "1".repeat(64);
    await workspace.apply(null, version, [
      { path: "src", kind: "directory", size: 0, sha256: null, mode: 0o755 },
      {
        path: "src/index.ts",
        kind: "file",
        size: content.length,
        sha256: hash,
        mode: 0o644,
      },
    ]);
    expect(await readFile(join(root, "workspace/src/index.ts"), "utf8")).toBe(
      "hello",
    );
    await expect(
      workspace.apply(null, "2".repeat(64), []),
    ).rejects.toBeInstanceOf(WorkspaceConflictError);
  });

  it("rejects traversal, symlinks, and non-directory parents", async () => {
    const chunks = new ChunkStore(join(await temp(), "chunks"));
    const workspace = new WorkspaceStore(
      join(await temp(), "workspace"),
      chunks,
    );
    expect(() => safeResolve("/tmp/root", "../escape")).toThrow("unsafe");
    await expect(
      workspace.apply(null, "3".repeat(64), [
        { path: "link", kind: "symlink", size: 0, sha256: null, mode: 0o777 },
      ]),
    ).rejects.toThrow("symlink entries");
  });
});
