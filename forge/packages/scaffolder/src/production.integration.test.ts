import { type ChildProcess, execFile, spawn } from "node:child_process";
import { mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { promisify } from "node:util";
import { afterAll, beforeAll, describe, expect, it } from "vitest";
import {
  cloudflareWorkersGenerator,
  tanstackStartGenerator,
} from "./templates.js";
import type { GeneratorDefinition, PreviewMetadata } from "./types.js";

const execute = promisify(execFile);
const generatedAt = "2026-06-15T12:34:56.000Z";

const run = async (directory: string, ...args: string[]) => {
  try {
    return await execute("pnpm", args, {
      cwd: directory,
      env: {
        HOME: process.env.HOME,
        PATH: process.env.PATH,
        CI: "1",
      },
      timeout: 120_000,
      maxBuffer: 4 * 1024 * 1024,
    });
  } catch (error) {
    const failure = error as Error & { stderr?: string; stdout?: string };
    throw new Error(
      [`pnpm ${args.join(" ")} failed`, failure.stdout, failure.stderr]
        .filter(Boolean)
        .join("\n"),
      { cause: error },
    );
  }
};

const waitForPreview = async (
  child: ChildProcess,
  preview: PreviewMetadata,
): Promise<void> => {
  const pattern = preview.readyPattern ?? "";
  await new Promise<void>((resolve, reject) => {
    const timeout = setTimeout(
      () => reject(new Error(`Preview readiness timed out: ${pattern}`)),
      30_000,
    );
    const inspect = (chunk: Buffer | string) => {
      if (!chunk.toString().includes(pattern)) return;
      clearTimeout(timeout);
      resolve();
    };
    child.stdout?.on("data", inspect);
    child.stderr?.on("data", inspect);
    child.once("exit", (code, signal) => {
      clearTimeout(timeout);
      reject(new Error(`Preview exited before readiness: ${code ?? signal}`));
    });
    child.once("error", (error) => {
      clearTimeout(timeout);
      reject(error);
    });
  });
};

const stopPreview = async (child: ChildProcess): Promise<void> => {
  if (child.exitCode !== null || child.signalCode !== null) return;
  child.kill("SIGTERM");
  await new Promise<void>((resolve) => {
    const timeout = setTimeout(() => {
      child.kill("SIGKILL");
      resolve();
    }, 5_000);
    child.once("exit", () => {
      clearTimeout(timeout);
      resolve();
    });
  });
};

const productionTemplate = (generator: GeneratorDefinition) => {
  describe(generator.metadata.id, () => {
    let directory = "";

    beforeAll(async () => {
      const { stdout } = await execute("pnpm", ["--version"]);
      const actual = stdout.trim();
      if (actual !== "11.11.0")
        throw new Error(
          `Production scaffold capability mismatch: pnpm@11.11.0 required, found pnpm@${actual}`,
        );
      directory = await mkdtemp(
        join(tmpdir(), `forge-${generator.metadata.id}-`),
      );
      await generator.generate({
        stagingDirectory: directory,
        options: {},
        signal: new AbortController().signal,
        generatedAt,
      });
    });

    afterAll(async () => {
      if (directory) await rm(directory, { recursive: true, force: true });
    });

    it("installs from its captured lockfile", async () => {
      await expect(
        run(directory, "install", "--frozen-lockfile"),
      ).resolves.toBeDefined();
    }, 120_000);

    it.each([
      "typecheck",
      "test",
      "build",
    ])("passes %s validation", async (script) => {
      await expect(run(directory, script)).resolves.toBeDefined();
    }, 120_000);

    it("starts its declared preview and serves the health endpoint", async () => {
      const preview = generator.preview;
      expect(preview).toBeDefined();
      if (!preview) return;
      const child = spawn(
        preview.command.executable,
        [...preview.command.args],
        {
          cwd: directory,
          env: {
            HOME: process.env.HOME,
            PATH: process.env.PATH,
            ...preview.command.env,
          },
          stdio: ["ignore", "pipe", "pipe"],
        },
      );
      try {
        await waitForPreview(child, preview);
        const response = await fetch(
          `http://127.0.0.1:${preview.port}${preview.healthPath}`,
        );
        expect(response.ok).toBe(true);
      } finally {
        await stopPreview(child);
      }
    }, 60_000);
  });
};

productionTemplate(tanstackStartGenerator);
productionTemplate(cloudflareWorkersGenerator);
