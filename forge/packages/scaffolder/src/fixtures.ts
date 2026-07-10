import { createHash } from "node:crypto";
import { mkdir, writeFile } from "node:fs/promises";
import { dirname } from "node:path";
import { confinedPath, validateRelativePath } from "./manifest.js";
import type { GeneratorDefinition, Stack } from "./types.js";

export interface FixtureGeneratorOptions {
  readonly id: string;
  readonly stack: Stack;
  readonly files: Readonly<Record<string, string | Uint8Array>>;
  readonly directories?: readonly string[];
  readonly validation?: GeneratorDefinition["validation"];
  readonly preview?: GeneratorDefinition["preview"];
  readonly conflictsWith?: readonly string[];
  readonly composesWith?: readonly string[];
  readonly requiredCapabilities?: GeneratorDefinition["metadata"]["requiredCapabilities"];
}

export const createFixtureGenerator = (
  options: FixtureGeneratorOptions,
): GeneratorDefinition => {
  const digest = createHash("sha256");
  for (const path of Object.keys(options.files).sort()) {
    validateRelativePath(path);
    digest.update(path);
    digest.update(options.files[path] ?? "");
  }
  for (const path of [...(options.directories ?? [])].sort()) {
    validateRelativePath(path);
    digest.update(`directory:${path}`);
  }
  const integrity = `sha256-${digest.digest("base64")}`;
  return {
    metadata: {
      id: options.id,
      displayName: `Fixture ${options.id}`,
      description: `Deterministic fixture generator for ${options.stack}`,
      version: "1.0.0",
      stacks: [options.stack],
      requiredCapabilities: options.requiredCapabilities ?? [],
      conflictsWith: options.conflictsWith,
      composesWith: options.composesWith,
      provenance: {
        source: "forge:fixture",
        version: "1.0.0",
        integrity,
      },
    },
    async generate({ stagingDirectory, signal }) {
      for (const path of [...(options.directories ?? [])].sort()) {
        if (signal.aborted) throw signal.reason;
        await mkdir(confinedPath(stagingDirectory, path), { recursive: true });
      }
      for (const path of Object.keys(options.files).sort()) {
        if (signal.aborted) throw signal.reason;
        const target = confinedPath(stagingDirectory, path);
        await mkdir(dirname(target), { recursive: true });
        await writeFile(target, options.files[path] ?? "", { mode: 0o644 });
      }
    },
    validation: options.validation,
    preview: options.preview,
  };
};

export const createStandardFixtureGenerators =
  (): readonly GeneratorDefinition[] =>
    (
      [
        "tanstack_start",
        "android",
        "ios",
        "kmp",
        "ktor",
        "cloudflare_workers",
      ] as const
    ).map((stack) =>
      createFixtureGenerator({
        id: `fixture-${stack.replaceAll("_", "-")}`,
        stack,
        files: {
          "README.md": `# ${stack}\n`,
          "fixture.json": `${JSON.stringify({ stack }, null, 2)}\n`,
        },
      }),
    );
