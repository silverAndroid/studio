import { mkdir, mkdtemp, symlink } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { createStandardFixtureGenerators } from "./fixtures.js";
import { runValidations, SpawnValidationRunner } from "./validation.js";

describe("fixture generators", () => {
  it("provides all frozen stack fixtures with pinned provenance", () => {
    const generators = createStandardFixtureGenerators();
    expect(generators.map(({ metadata }) => metadata.stacks[0])).toEqual([
      "tanstack_start",
      "android",
      "ios",
      "kmp",
      "ktor",
      "cloudflare_workers",
    ]);
    expect(
      generators.every(({ metadata }) =>
        metadata.provenance.integrity?.startsWith("sha256-"),
      ),
    ).toBe(true);
  });
});

describe("validation runner", () => {
  it("runs commands without a shell and captures bounded output", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-validation-"));
    const runner = new SpawnValidationRunner();
    const result = await runner.run(
      {
        name: "node",
        executable: process.execPath,
        args: ["-e", "process.stdout.write('1234567890')"],
      },
      { rootDirectory: root, maxOutputBytes: 5 },
    );
    expect(result).toMatchObject({
      exitCode: 0,
      stdout: "12345",
      outputTruncated: true,
      timedOut: false,
    });
  });

  it("passes only allowlisted and explicitly declared environment variables", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-validation-"));
    const runner = new SpawnValidationRunner();
    const secretKey = "FORGE_VALIDATION_PARENT_SECRET";
    const previousSecret = process.env[secretKey];
    process.env[secretKey] = "must-not-leak";
    try {
      const result = await runner.run(
        {
          name: "environment",
          executable: "node",
          args: [
            "-e",
            `process.stdout.write(JSON.stringify({ secret: process.env.${secretKey}, explicit: process.env.FORGE_EXPLICIT_ENV }))`,
          ],
          env: { FORGE_EXPLICIT_ENV: "available" },
        },
        { rootDirectory: root },
      );
      expect(result.exitCode).toBe(0);
      expect(JSON.parse(result.stdout)).toEqual({ explicit: "available" });
    } finally {
      if (previousSecret === undefined) delete process.env[secretKey];
      else process.env[secretKey] = previousSecret;
    }
  });

  it("supports timeout and cancellation", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-validation-"));
    const runner = new SpawnValidationRunner();
    const timedOut = await runner.run(
      {
        name: "timeout",
        executable: process.execPath,
        args: ["-e", "setInterval(() => {}, 1000)"],
        timeoutMs: 10,
      },
      { rootDirectory: root },
    );
    expect(timedOut.timedOut).toBe(true);
    const controller = new AbortController();
    setTimeout(() => controller.abort(), 10);
    const cancelled = await runner.run(
      {
        name: "cancel",
        executable: process.execPath,
        args: ["-e", "setInterval(() => {}, 1000)"],
      },
      { rootDirectory: root, signal: controller.signal },
    );
    expect(cancelled.cancelled).toBe(true);
  });

  it("stops a validation sequence after failure", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-validation-"));
    const results = await runValidations(
      new SpawnValidationRunner(),
      [
        {
          name: "fail",
          executable: process.execPath,
          args: ["-e", "process.exit(2)"],
        },
        {
          name: "skip",
          executable: process.execPath,
          args: ["-e", "process.exit(0)"],
        },
      ],
      { rootDirectory: root },
    );
    expect(results).toHaveLength(1);
    expect(results[0]?.exitCode).toBe(2);
  });

  it("rejects symlink cwd escapes", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-validation-"));
    const outside = await mkdtemp(join(tmpdir(), "forge-validation-outside-"));
    await mkdir(join(root, "inside"));
    await symlink(outside, join(root, "inside/escape"));
    const runner = new SpawnValidationRunner();
    await expect(
      runner.run(
        {
          name: "escape",
          executable: process.execPath,
          args: ["-v"],
          cwd: "inside/escape",
        },
        { rootDirectory: root },
      ),
    ).rejects.toThrow("escapes output");
  });
});
