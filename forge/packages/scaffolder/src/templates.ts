import { mkdir, writeFile } from "node:fs/promises";
import { dirname } from "node:path";
import { confinedPath } from "./manifest.js";
import type { GeneratorDefinition } from "./types.js";

export const CREATE_START_VERSION = "1.168.27";
export const C3_VERSION = "2.64.0";

const packageJson = (value: Readonly<Record<string, unknown>>): string =>
  `${JSON.stringify(value, null, 2)}\n`;

const writeTemplate = async (
  stagingDirectory: string,
  signal: AbortSignal,
  files: Readonly<Record<string, string>>,
): Promise<void> => {
  for (const path of Object.keys(files).sort()) {
    if (signal.aborted) throw signal.reason;
    const target = confinedPath(stagingDirectory, path);
    await mkdir(dirname(target), { recursive: true });
    await writeFile(target, files[path] ?? "", { mode: 0o644 });
  }
};

const tanstackFiles: Readonly<Record<string, string>> = {
  ".gitignore": "node_modules\ndist\n.output\n.env\n.env.*\n!.env.example\n",
  "package.json": packageJson({
    name: "forge-tanstack-start-app",
    version: "0.0.0",
    private: true,
    type: "module",
    packageManager: "pnpm@11.11.0",
    engines: { node: "24.18.0", pnpm: "11.11.0" },
    scripts: {
      build: "vite build",
      dev: "vite dev --host 0.0.0.0 --port 3000",
      start: "vite preview --host 0.0.0.0 --port 3000",
      test: "vitest run --passWithNoTests",
      typecheck: "tsc --noEmit",
    },
    dependencies: {
      "@tanstack/react-router": "1.170.17",
      "@tanstack/react-start": "1.168.27",
      react: "19.2.7",
      "react-dom": "19.2.7",
    },
    devDependencies: {
      "@types/node": "24.10.4",
      "@types/react": "19.2.17",
      "@types/react-dom": "19.2.3",
      "@vitejs/plugin-react": "6.0.3",
      typescript: "6.0.3",
      vite: "8.1.4",
      vitest: "4.1.10",
    },
  }),
  "src/router.tsx": `import { createRouter } from "@tanstack/react-router";
import { routeTree } from "./routeTree.js";

export const getRouter = () =>
  createRouter({ routeTree, defaultPreload: "intent", scrollRestoration: true });

declare module "@tanstack/react-router" {
  interface Register {
    router: ReturnType<typeof getRouter>;
  }
}
`,
  "src/routeTree.tsx": `import {
  createRootRoute,
  createRoute,
  HeadContent,
  Outlet,
  Scripts,
} from "@tanstack/react-router";
import type { ReactNode } from "react";
import "./styles.css";

const RootDocument = ({ children }: { children: ReactNode }) => (
  <html lang="en">
    <head>
      <HeadContent />
    </head>
    <body>
      {children}
      <Scripts />
    </body>
  </html>
);

const rootRoute = createRootRoute({
  head: () => ({
    meta: [
      { charSet: "utf-8" },
      { name: "viewport", content: "width=device-width, initial-scale=1" },
      { title: "TanStack Start" },
    ],
  }),
  component: Outlet,
  shellComponent: RootDocument,
});

const indexRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/",
  component: () => (
    <main>
      <p>TanStack Start</p>
      <h1>Ready to build.</h1>
    </main>
  ),
});

export const routeTree = rootRoute.addChildren([indexRoute]);
`,
  "src/styles.css": `:root {
  color: #172018;
  background: #f4f7f2;
  font-family: system-ui, sans-serif;
}

body {
  margin: 0;
}

main {
  max-width: 48rem;
  margin: 20vh auto;
  padding: 2rem;
}

h1 {
  font-size: clamp(2.5rem, 8vw, 5rem);
  margin: 0;
}
`,
  "tsconfig.json": packageJson({
    compilerOptions: {
      allowImportingTsExtensions: false,
      esModuleInterop: true,
      forceConsistentCasingInFileNames: true,
      isolatedModules: true,
      jsx: "react-jsx",
      lib: ["ES2023", "DOM", "DOM.Iterable"],
      module: "ESNext",
      moduleResolution: "Bundler",
      noEmit: true,
      noFallthroughCasesInSwitch: true,
      noUncheckedIndexedAccess: true,
      noUnusedLocals: true,
      noUnusedParameters: true,
      skipLibCheck: true,
      strict: true,
      target: "ES2023",
      types: ["vite/client"],
    },
    include: ["src", "vite.config.ts"],
  }),
  "vite.config.ts": `import { tanstackStart } from "@tanstack/react-start/plugin/vite";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [tanstackStart(), react()],
});
`,
};

const workerFiles: Readonly<Record<string, string>> = {
  ".gitignore":
    "node_modules\ndist\n.wrangler\n.dev.vars\n.env\n.env.*\n!.env.example\n",
  "package.json": packageJson({
    name: "forge-cloudflare-worker",
    version: "0.0.0",
    private: true,
    type: "module",
    packageManager: "pnpm@11.11.0",
    engines: { node: "24.18.0", pnpm: "11.11.0" },
    scripts: {
      build: "wrangler deploy --dry-run --outdir dist",
      deploy: "wrangler deploy",
      dev: "wrangler dev --host 0.0.0.0 --port 8787",
      test: "vitest run",
      typecheck: "tsc --noEmit",
      types: "wrangler types --env-interface Env",
    },
    devDependencies: {
      "@cloudflare/vitest-pool-workers": "0.8.72",
      "@cloudflare/workers-types": "4.20250726.0",
      "@types/node": "24.10.4",
      typescript: "6.0.3",
      vitest: "4.1.10",
      wrangler: "4.35.0",
    },
  }),
  "src/index.ts": `export default {
  async fetch(request): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname === "/health") {
      return Response.json({ status: "ok" });
    }
    return new Response("Hello from Cloudflare Workers");
  },
} satisfies ExportedHandler<Env>;
`,
  "test/index.spec.ts": `import { env, SELF } from "cloudflare:test";
import { describe, expect, it } from "vitest";
import worker from "../src/index.js";

const IncomingRequest = Request<unknown, IncomingRequestCfProperties>;

describe("worker", () => {
  it("returns a response through the worker pool", async () => {
    const response = await SELF.fetch("https://example.com/");
    expect(await response.text()).toBe("Hello from Cloudflare Workers");
  });

  it("exposes a health response from the handler", async () => {
    const response = await worker.fetch(
      new IncomingRequest("https://example.com/health"),
      env,
      {} as ExecutionContext,
    );
    expect(await response.json()).toEqual({ status: "ok" });
  });
});
`,
  "test/tsconfig.json": packageJson({
    extends: "../tsconfig.json",
    compilerOptions: { types: ["@cloudflare/vitest-pool-workers"] },
    include: ["./**/*.ts", "../src/**/*.ts", "../worker-configuration.d.ts"],
  }),
  "tsconfig.json": packageJson({
    compilerOptions: {
      allowImportingTsExtensions: false,
      forceConsistentCasingInFileNames: true,
      isolatedModules: true,
      lib: ["ES2023", "WebWorker"],
      module: "ESNext",
      moduleResolution: "Bundler",
      noEmit: true,
      noFallthroughCasesInSwitch: true,
      noUncheckedIndexedAccess: true,
      noUnusedLocals: true,
      noUnusedParameters: true,
      skipLibCheck: true,
      strict: true,
      target: "ES2023",
      types: ["@cloudflare/workers-types/2023-07-01"],
    },
    include: ["src/**/*.ts", "worker-configuration.d.ts", "vitest.config.ts"],
  }),
  "vitest.config.ts": `import { defineWorkersConfig } from "@cloudflare/vitest-pool-workers/config";

export default defineWorkersConfig({
  test: {
    poolOptions: {
      workers: { wrangler: { configPath: "./wrangler.jsonc" } },
    },
  },
});
`,
  "worker-configuration.d.ts": `interface Env {}
`,
  "wrangler.jsonc": `${JSON.stringify(
    {
      $schema: "node_modules/wrangler/config-schema.json",
      name: "forge-cloudflare-worker",
      main: "src/index.ts",
      compatibility_date: "2026-07-10",
      observability: { enabled: true },
    },
    null,
    2,
  )}\n`,
};

export const tanstackStartGenerator: GeneratorDefinition = {
  metadata: {
    id: "tanstack-start",
    displayName: "TanStack Start",
    description: "Minimal strict-TypeScript TanStack Start application",
    version: "1.0.0",
    stacks: ["tanstack_start"],
    requiredCapabilities: [{ name: "node", version: "24" }],
    provenance: { source: "npm:create-start", version: CREATE_START_VERSION },
  },
  generate: ({ stagingDirectory, signal }) =>
    writeTemplate(stagingDirectory, signal, tanstackFiles),
  validation: [
    { name: "typecheck", executable: "pnpm", args: ["typecheck"] },
    { name: "test", executable: "pnpm", args: ["test"] },
    { name: "build", executable: "pnpm", args: ["build"] },
  ],
  preview: {
    command: {
      name: "dev",
      executable: "pnpm",
      args: ["dev"],
      env: { NODE_ENV: "development" },
    },
    port: 3000,
    healthPath: "/",
    readyPattern: "Local:",
  },
};

export const cloudflareWorkersGenerator: GeneratorDefinition = {
  metadata: {
    id: "cloudflare-workers",
    displayName: "Cloudflare Workers",
    description: "Minimal strict-TypeScript Cloudflare Worker with tests",
    version: "1.0.0",
    stacks: ["cloudflare_workers"],
    requiredCapabilities: [{ name: "node", version: "24" }],
    provenance: {
      source: "npm:create-cloudflare",
      version: C3_VERSION,
    },
  },
  generate: ({ stagingDirectory, signal }) =>
    writeTemplate(stagingDirectory, signal, workerFiles),
  validation: [
    { name: "typecheck", executable: "pnpm", args: ["typecheck"] },
    { name: "test", executable: "pnpm", args: ["test"] },
    { name: "build", executable: "pnpm", args: ["build"] },
  ],
  preview: {
    command: { name: "dev", executable: "pnpm", args: ["dev"] },
    port: 8787,
    healthPath: "/health",
    readyPattern: "Ready on",
  },
};

export const productionGenerators = [
  tanstackStartGenerator,
  cloudflareWorkersGenerator,
] as const satisfies readonly GeneratorDefinition[];
