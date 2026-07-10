import {
  mkdir,
  mkdtemp,
  readdir,
  readFile,
  symlink,
  writeFile,
} from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { createFixtureGenerator } from "./fixtures.js";
import { createManifest, validateRelativePath } from "./manifest.js";
import { GeneratorRegistry } from "./registry.js";
import { Scaffolder } from "./scaffolder.js";
import type { GeneratorDefinition } from "./types.js";

const temporaryRoot = () => mkdtemp(join(tmpdir(), "forge-scaffolder-"));

const fixture = (id: string, files: Readonly<Record<string, string>>) =>
  createFixtureGenerator({ id, stack: "tanstack_start", files });

describe("generator registry", () => {
  it("exposes typed metadata and evaluates stack and capabilities", () => {
    const registry = new GeneratorRegistry().register(
      createFixtureGenerator({
        id: "web",
        stack: "tanstack_start",
        files: { "app.ts": "export {};\n" },
        requiredCapabilities: [{ name: "node", version: "24" }],
      }),
    );
    expect(registry.list()[0]?.metadata.provenance.source).toBe(
      "forge:fixture",
    );
    expect(
      registry.applicability("web", {
        stack: "tanstack_start",
        options: {},
        capabilities: [],
      }),
    ).toMatchObject({
      applicable: false,
      missingCapabilities: [{ name: "node" }],
    });
    expect(
      registry.applicability("web", {
        stack: "tanstack_start",
        options: {},
        capabilities: [{ name: "node", version: "24" }],
      }).applicable,
    ).toBe(true);
  });

  it("reports deterministic capability diagnostics with versions and attributes", () => {
    const registry = new GeneratorRegistry().register(
      createFixtureGenerator({
        id: "web",
        stack: "tanstack_start",
        files: { "app.ts": "export {};\n" },
        requiredCapabilities: [
          {
            name: "runtime",
            version: "24",
            attributes: { platform: "darwin", architecture: "arm64" },
          },
          { name: "pnpm", version: "11.11.0" },
        ],
      }),
    );
    expect(
      registry.applicability("web", {
        stack: "tanstack_start",
        options: {},
        capabilities: [],
      }).reasons,
    ).toEqual([
      "Missing capabilities: runtime@24[architecture=arm64,platform=darwin], pnpm@11.11.0",
    ]);
  });

  it("rejects duplicate registrations and declared composition conflicts", () => {
    const registry = new GeneratorRegistry();
    registry.register(
      createFixtureGenerator({
        id: "one",
        stack: "tanstack_start",
        files: { "one.txt": "one" },
        conflictsWith: ["two"],
      }),
    );
    registry.register(fixture("two", { "two.txt": "two" }));
    expect(() => registry.register(fixture("one", {}))).toThrow(
      "already registered",
    );
    expect(() =>
      registry.resolveComposition(["one", "two"], {
        stack: "tanstack_start",
        options: {},
        capabilities: [],
      }),
    ).toThrow("conflict");
  });
});

describe("scaffolder generation", () => {
  it("injects one clock value into generation and provenance", async () => {
    const root = await temporaryRoot();
    const observed: string[] = [];
    const generator: GeneratorDefinition = {
      ...fixture("clock", { "app.ts": "export {};\n" }),
      async generate(context) {
        observed.push(context.generatedAt);
        await fixture("inner", { "app.ts": "export {};\n" }).generate(context);
      },
    };
    const scaffolder = new Scaffolder(
      new GeneratorRegistry().register(generator),
      () => new Date("2026-06-15T12:34:56.000Z"),
    );
    const result = await scaffolder.generate({
      generatorIds: ["clock"],
      outputDirectory: join(root, "clock"),
      stack: "tanstack_start",
      dryRun: true,
    });
    expect(observed).toEqual(["2026-06-15T12:34:56.000Z"]);
    expect(result.provenance.generatedAt).toBe("2026-06-15T12:34:56.000Z");
  });

  it("generates deterministic manifests and captures preview and provenance", async () => {
    const root = await temporaryRoot();
    const generator = createFixtureGenerator({
      id: "web",
      stack: "tanstack_start",
      files: {
        "src/app.ts": "export const app = true;\n",
        "package.json": "{}\n",
      },
      validation: [
        {
          name: "typecheck",
          executable: "node",
          args: ["--check", "src/app.ts"],
        },
      ],
      preview: {
        command: { name: "dev", executable: "node", args: ["server.js"] },
        port: 3000,
        healthPath: "/health",
      },
    });
    const scaffolder = new Scaffolder(
      new GeneratorRegistry().register(generator),
    );
    const first = await scaffolder.generate({
      generatorIds: ["web"],
      outputDirectory: join(root, "first"),
      stack: "tanstack_start",
      dryRun: true,
      generatedAt: "2026-01-01T00:00:00.000Z",
    });
    const second = await scaffolder.generate({
      generatorIds: ["web"],
      outputDirectory: join(root, "second"),
      stack: "tanstack_start",
      dryRun: true,
      generatedAt: "2026-01-01T00:00:00.000Z",
    });
    expect(first.manifest).toEqual(second.manifest);
    expect(first.provenance.manifestSha256).toBe(first.manifest.sha256);
    expect(first.previews).toEqual([generator.preview]);
    expect(first.validations).toHaveLength(1);
  });

  it("atomically promotes composed output and handles identical and conflicting paths", async () => {
    const root = await temporaryRoot();
    const registry = new GeneratorRegistry()
      .register(fixture("base", { "shared.txt": "same", "base.txt": "base" }))
      .register(
        fixture("feature", { "shared.txt": "same", "feature.txt": "feature" }),
      )
      .register(fixture("bad", { "shared.txt": "different" }));
    const scaffolder = new Scaffolder(registry);
    const output = join(root, "app");
    await scaffolder.generate({
      generatorIds: ["base", "feature"],
      outputDirectory: output,
      stack: "tanstack_start",
    });
    expect(await readFile(join(output, "base.txt"), "utf8")).toBe("base");
    expect(await readFile(join(output, "feature.txt"), "utf8")).toBe("feature");
    await expect(
      scaffolder.generate({
        generatorIds: ["base", "bad"],
        outputDirectory: join(root, "conflict"),
        stack: "tanstack_start",
      }),
    ).rejects.toThrow("path conflict");
  });

  it("does not replace existing output", async () => {
    const root = await temporaryRoot();
    const output = join(root, "app");
    await mkdir(output);
    await writeFile(join(output, "keep.txt"), "keep");
    const scaffolder = new Scaffolder(
      new GeneratorRegistry().register(fixture("web", { "new.txt": "new" })),
    );
    await expect(
      scaffolder.generate({
        generatorIds: ["web"],
        outputDirectory: output,
        stack: "tanstack_start",
      }),
    ).rejects.toThrow("already exists");
    expect(await readFile(join(output, "keep.txt"), "utf8")).toBe("keep");
  });

  it("rejects unsafe paths and symlinks", async () => {
    expect(() => validateRelativePath("../secret")).toThrow("Unsafe");
    expect(() => validateRelativePath("a\\b")).toThrow("Unsafe");
    const root = await temporaryRoot();
    const outside = join(root, "outside");
    await writeFile(outside, "secret");
    const generator: GeneratorDefinition = {
      metadata: {
        id: "symlink",
        displayName: "Symlink",
        description: "unsafe fixture",
        version: "1",
        stacks: ["tanstack_start"],
        requiredCapabilities: [],
        provenance: { source: "test", version: "1" },
      },
      async generate({ stagingDirectory }) {
        await symlink(outside, join(stagingDirectory, "escape"));
      },
    };
    const scaffolder = new Scaffolder(
      new GeneratorRegistry().register(generator),
    );
    await expect(
      scaffolder.generate({
        generatorIds: ["symlink"],
        outputDirectory: join(root, "result"),
        stack: "tanstack_start",
      }),
    ).rejects.toThrow("Symbolic links are forbidden");
  });

  it("separates customization and detects changes to deterministic output", async () => {
    const root = await temporaryRoot();
    const scaffolder = new Scaffolder(
      new GeneratorRegistry().register(fixture("web", { "base.txt": "base" })),
    );
    const result = await scaffolder.generate({
      generatorIds: ["web"],
      outputDirectory: join(root, "app"),
      stack: "tanstack_start",
    });
    await scaffolder.customize(result, async ({ outputDirectory }) => {
      await writeFile(join(outputDirectory, "custom.txt"), "agent");
    });
    expect(await readFile(join(root, "app/custom.txt"), "utf8")).toBe("agent");
    await expect(scaffolder.customize(result, async () => {})).rejects.toThrow(
      "changed before customization",
    );
  });

  it("keeps timed-out and cancelled customizers isolated from promoted output", async () => {
    const root = await temporaryRoot();
    const scaffolder = new Scaffolder(
      new GeneratorRegistry().register(fixture("web", { "base.txt": "base" })),
    );
    const result = await scaffolder.generate({
      generatorIds: ["web"],
      outputDirectory: join(root, "app"),
      stack: "tanstack_start",
    });

    const runLateCustomizer = async (signal?: AbortSignal, timeoutMs = 10) => {
      let markStarted: () => void = () => {};
      const started = new Promise<void>((resolve) => {
        markStarted = resolve;
      });
      let finishLateMutation: () => void = () => {};
      const lateMutationFinished = new Promise<void>((resolve) => {
        finishLateMutation = resolve;
      });
      const customization = scaffolder.customize(
        result,
        async ({ outputDirectory, signal: operationSignal }) => {
          markStarted();
          await new Promise<void>((resolve) => {
            if (operationSignal.aborted) resolve();
            else
              operationSignal.addEventListener("abort", () => resolve(), {
                once: true,
              });
          });
          await new Promise((resolve) => setTimeout(resolve, 20));
          await mkdir(outputDirectory, { recursive: true });
          await writeFile(join(outputDirectory, "late.txt"), "late");
          finishLateMutation();
        },
        { signal, timeoutMs },
      );
      await started;
      return { customization, lateMutationFinished };
    };

    const timedOut = await runLateCustomizer();
    await expect(timedOut.customization).rejects.toThrow("timed out");
    await timedOut.lateMutationFinished;
    await expect(
      readFile(join(root, "app/late.txt"), "utf8"),
    ).rejects.toThrow();

    const controller = new AbortController();
    const cancelled = await runLateCustomizer(controller.signal, 1_000);
    controller.abort(new Error("customization cancelled"));
    await expect(cancelled.customization).rejects.toThrow(
      "customization cancelled",
    );
    await cancelled.lateMutationFinished;
    await expect(
      readFile(join(root, "app/late.txt"), "utf8"),
    ).rejects.toThrow();

    await new Promise((resolve) => setTimeout(resolve, 20));
    expect(
      (await readdir(root)).filter((entry) => entry.includes(".customize-")),
    ).toEqual([]);
    expect(await readFile(join(root, "app/base.txt"), "utf8")).toBe("base");
  });

  it("supports dry-run, timeout, and AbortSignal cancellation", async () => {
    const root = await temporaryRoot();
    const slow: GeneratorDefinition = {
      metadata: {
        id: "slow",
        displayName: "Slow",
        description: "waits",
        version: "1",
        stacks: ["tanstack_start"],
        requiredCapabilities: [],
        provenance: { source: "test", version: "1" },
      },
      async generate({ signal }) {
        await new Promise<void>((_resolve, reject) => {
          signal.addEventListener("abort", () => reject(signal.reason), {
            once: true,
          });
        });
      },
    };
    const scaffolder = new Scaffolder(new GeneratorRegistry().register(slow));
    await expect(
      scaffolder.generate({
        generatorIds: ["slow"],
        outputDirectory: join(root, "timeout"),
        stack: "tanstack_start",
        timeoutMs: 10,
      }),
    ).rejects.toThrow("timed out");
    const controller = new AbortController();
    controller.abort(new Error("cancelled by test"));
    await expect(
      scaffolder.generate({
        generatorIds: ["slow"],
        outputDirectory: join(root, "cancelled"),
        stack: "tanstack_start",
        signal: controller.signal,
      }),
    ).rejects.toThrow("cancelled by test");
  });

  it("validates manifest integrity", async () => {
    const root = await temporaryRoot();
    await writeFile(join(root, "a.txt"), "a");
    const manifest = await createManifest(root);
    expect(() =>
      validateRelativePath(manifest.entries[0]?.path ?? ""),
    ).not.toThrow();
  });
});
