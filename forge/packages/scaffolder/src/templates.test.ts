import { mkdtemp, readFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { createManifest } from "./manifest.js";
import {
  C3_VERSION,
  CREATE_START_VERSION,
  cloudflareWorkersGenerator,
  productionGenerators,
  tanstackStartGenerator,
} from "./templates.js";
import type { GeneratorDefinition } from "./types.js";

const generate = async (
  generator: GeneratorDefinition,
  options: Readonly<Record<string, unknown>> = {},
) => {
  const directory = await mkdtemp(join(tmpdir(), "forge-template-"));
  await generator.generate({
    stagingDirectory: directory,
    options,
    signal: new AbortController().signal,
  });
  return { directory, manifest: await createManifest(directory) };
};

const packageAt = async (directory: string) =>
  JSON.parse(await readFile(join(directory, "package.json"), "utf8")) as {
    scripts: Record<string, string>;
    dependencies?: Record<string, string>;
    devDependencies: Record<string, string>;
  };

const expectPinnedPackages = (packages: Record<string, string>) => {
  for (const version of Object.values(packages)) {
    expect(version).toMatch(/^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$/);
  }
};

describe("production templates", () => {
  it("exports stable stack metadata, provenance, validations, and previews", () => {
    expect(productionGenerators).toEqual([
      tanstackStartGenerator,
      cloudflareWorkersGenerator,
    ]);
    expect(tanstackStartGenerator.metadata).toMatchObject({
      id: "tanstack-start",
      stacks: ["tanstack_start"],
      provenance: { source: "npm:create-start", version: CREATE_START_VERSION },
    });
    expect(cloudflareWorkersGenerator.metadata).toMatchObject({
      id: "cloudflare-workers",
      stacks: ["cloudflare_workers"],
      provenance: { source: "npm:create-cloudflare", version: C3_VERSION },
    });
    for (const generator of productionGenerators) {
      expect(generator.validation?.map(({ name }) => name)).toEqual([
        "typecheck",
        "test",
        "build",
      ]);
      expect(generator.preview?.command.executable).toBe("pnpm");
      expect(generator.preview?.healthPath).toMatch(/^\//);
      expect(generator.preview?.port).toBeGreaterThan(0);
    }
  });

  it.each(
    productionGenerators,
  )("$metadata.id generates byte-for-byte deterministic output offline", async (generator) => {
    const first = await generate(generator);
    const second = await generate(generator);
    expect(first.manifest).toEqual(second.manifest);
    expect(first.manifest.entries.length).toBeGreaterThan(5);
  });

  it("generates a complete pinned TanStack Start project", async () => {
    const { directory, manifest } = await generate(tanstackStartGenerator);
    expect(manifest.entries.map(({ path }) => path)).toEqual(
      expect.arrayContaining([
        "package.json",
        "src/routeTree.tsx",
        "src/router.tsx",
        "src/styles.css",
        "tsconfig.json",
        "vite.config.ts",
      ]),
    );
    const manifestPackage = await packageAt(directory);
    expect(manifestPackage.scripts).toMatchObject({
      build: "vite build",
      dev: "vite dev --host 0.0.0.0 --port 3000",
      typecheck: "tsc --noEmit",
    });
    expectPinnedPackages(manifestPackage.dependencies ?? {});
    expectPinnedPackages(manifestPackage.devDependencies);
    expect(await readFile(join(directory, "vite.config.ts"), "utf8")).toContain(
      "tanstackStart()",
    );
  });

  it("generates a complete pinned Worker project with config, types, and tests", async () => {
    const { directory, manifest } = await generate(cloudflareWorkersGenerator);
    expect(manifest.entries.map(({ path }) => path)).toEqual(
      expect.arrayContaining([
        "package.json",
        "src/index.ts",
        "test/index.spec.ts",
        "test/tsconfig.json",
        "tsconfig.json",
        "vitest.config.ts",
        "worker-configuration.d.ts",
        "wrangler.jsonc",
      ]),
    );
    const manifestPackage = await packageAt(directory);
    expect(manifestPackage.scripts).toMatchObject({
      build: "wrangler deploy --dry-run --outdir dist",
      test: "vitest run",
      typecheck: "tsc --noEmit",
    });
    expectPinnedPackages(manifestPackage.devDependencies);
    expect(
      JSON.parse(await readFile(join(directory, "wrangler.jsonc"), "utf8")),
    ).toMatchObject({
      main: "src/index.ts",
      compatibility_date: "2026-07-10",
    });
  });

  it.each(
    productionGenerators,
  )("$metadata.id never copies options or secret values into output", async (generator) => {
    const secret = "super-secret-token-should-not-leak";
    const { directory, manifest } = await generate(generator, {
      apiKey: secret,
      env: { TOKEN: secret },
    });
    const files = manifest.entries.filter(({ kind }) => kind === "file");
    const contents = await Promise.all(
      files.map(({ path }) => readFile(join(directory, path), "utf8")),
    );
    expect(contents.join("\n")).not.toContain(secret);
    expect(files.map(({ path }) => path)).not.toEqual(
      expect.arrayContaining([".env", ".dev.vars"]),
    );
  });
});
