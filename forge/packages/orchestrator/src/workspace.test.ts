import { mkdir, mkdtemp, symlink } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import {
  assertNoSymlinkEscape,
  type CommandExecutor,
  type CommandResult,
  confinedPath,
  deterministicWorkspaceName,
  SpawnCommandExecutor,
  WorkspaceManager,
} from "./workspace.js";

class FakeExecutor implements CommandExecutor {
  readonly calls: Array<{
    executable: string;
    args: readonly string[];
    cwd: string;
  }> = [];
  result: CommandResult = {
    code: 0,
    stdout: "ok",
    stderr: "",
    timedOut: false,
  };
  async run(
    executable: string,
    args: readonly string[],
    options: { cwd: string },
  ): Promise<CommandResult> {
    this.calls.push({ executable, args, cwd: options.cwd });
    return this.result;
  }
}

describe("workspace manager", () => {
  it("builds stable sanitized collision-resistant paths", () => {
    expect(deterministicWorkspaceName("FOR-1 / App", "external-1")).toMatch(
      /^for-1-app-[a-f0-9]{10}$/,
    );
    expect(deterministicWorkspaceName("same", "one")).not.toBe(
      deterministicWorkspaceName("same", "two"),
    );
    expect(() => confinedPath("/tmp/root", "../escape")).toThrow(
      "escapes root",
    );
  });

  it("initializes and reuses colocated jj/git workspaces", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-workspaces-"));
    const executor = new FakeExecutor();
    const manager = new WorkspaceManager(root, executor);
    const created = await manager.createOrReuse("FOR-1", "id-1");
    expect(created.reused).toBe(false);
    expect(
      executor.calls.map(({ executable, args }) => [executable, ...args]),
    ).toEqual([
      ["git", "init", "--initial-branch=main"],
      ["jj", "git", "init", "--colocate"],
    ]);
    expect((await manager.createOrReuse("FOR-1", "id-1")).reused).toBe(true);
  });

  it("runs controlled jj operations and policy-bound hooks", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-workspaces-"));
    const executor = new FakeExecutor();
    const manager = new WorkspaceManager(root, executor);
    const { path } = await manager.createOrReuse("FOR-2", "id-2");
    executor.calls.length = 0;
    await manager.status(path);
    await manager.diff(path);
    await manager.snapshot(path, "checkpoint");
    await manager.undo(path);
    await manager.bookmark(path, "forge/run-2");
    await manager.push(path, "forge/run-2");
    await manager.runHook(path, {
      name: "check",
      target: "orchestrator",
      command: ["node", "check.js"],
      cwd: ".",
      timeoutMs: 1000,
    });
    expect(executor.calls.map(({ executable }) => executable)).toEqual([
      "jj",
      "jj",
      "jj",
      "jj",
      "jj",
      "jj",
      "jj",
      "node",
    ]);
    await expect(
      manager.runHook(path, {
        name: "remote",
        target: "capability",
        capability: "xcode",
        command: ["xcodebuild"],
        cwd: ".",
        timeoutMs: 1,
      }),
    ).rejects.toThrow("requires runner");
  });

  it("initializes and inspects a real colocated jj workspace", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-real-jj-"));
    const manager = new WorkspaceManager(root, new SpawnCommandExecutor());
    const { path } = await manager.createOrReuse("REAL-1", "real-id-1");
    await expect(manager.status(path)).resolves.toContain("working copy");
    await expect(manager.diff(path)).resolves.toBe("");
  });

  it("blocks symlink escape and requires explicit deletion", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-workspaces-"));
    const outside = await mkdtemp(join(tmpdir(), "forge-outside-"));
    const workspace = join(root, "workspace");
    await mkdir(workspace);
    await symlink(outside, join(workspace, "escape"));
    await expect(
      assertNoSymlinkEscape(workspace, "escape/file"),
    ).rejects.toThrow("symlink escapes");
    const manager = new WorkspaceManager(root, new FakeExecutor());
    await expect(manager.delete(workspace, false)).rejects.toThrow(
      "confirmation",
    );
    const archived = await manager.archive(workspace);
    expect(archived).toContain(".archive");
    await manager.delete(archived, true);
  });
});
