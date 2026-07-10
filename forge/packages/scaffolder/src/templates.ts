import { mkdir, readFile, writeFile } from "node:fs/promises";
import { dirname } from "node:path";
import { confinedPath } from "./manifest.js";
import { GeneratorRegistry } from "./registry.js";
import type { GeneratorDefinition } from "./types.js";

export const CREATE_START_VERSION = "1.6.1";
export const CREATE_START_INTEGRITY =
  "sha512-n/RpMFMek1zxpL+yee4QFDxdz03ERgqhmAY6ulDqoEMVlmyiPzaCfZ69XDKKxUAkWBia2L/6AGdycccQ4WxQ0g==";
export const C3_VERSION = "2.64.0";
export const C3_INTEGRITY =
  "sha512-DCjA3I3HOw/UpwcIIedkhgiKo9shhM3DppaVnvrX+YJQfYpuoR5QvApoeDb6M7MjXGlvrOlEZ6NrCn1tX5B2Ag==";

const packageJson = (value: Readonly<Record<string, unknown>>): string =>
  `${JSON.stringify(value, null, 2)}\n`;

const capturedLockfile = (template: string): Promise<string> =>
  readFile(
    new URL(`../templates/${template}/pnpm-lock.yaml`, import.meta.url),
    "utf8",
  );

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
      dev: "vite dev --host 0.0.0.0 --port 3000 --strictPort",
      preview: "vite preview --host 0.0.0.0 --port 3000 --strictPort",
      test: "vitest run",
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
  "pnpm-workspace.yaml": `allowBuilds:
  esbuild: true
`,
  "src/app.test.ts": `import { describe, expect, it } from "vitest";
import { appTitle } from "./app.js";

describe("app", () => {
  it("exposes the production title", () => {
    expect(appTitle).toBe("TanStack Start");
  });
});
`,
  "src/app.ts": `export const appTitle = "TanStack Start";
`,
  "src/router.tsx": `import { createRouter } from "@tanstack/react-router";
import { routeTree } from "./routeTree.gen.js";

export const getRouter = () =>
  createRouter({ routeTree, defaultPreload: "intent", scrollRestoration: true });

declare module "@tanstack/react-router" {
  interface Register {
    router: ReturnType<typeof getRouter>;
  }
}
`,
  "src/routeTree.gen.ts": `import { Route as rootRouteImport } from "./routes/__root.js";
import { Route as indexRouteImport } from "./routes/index.js";

const IndexRoute = indexRouteImport.update({
  id: "/",
  path: "/",
  getParentRoute: () => rootRouteImport,
} as any);

declare module "@tanstack/react-router" {
  interface FileRoutesByPath {
    "/": {
      id: "/";
      path: "/";
      fullPath: "/";
      preLoaderRoute: typeof indexRouteImport;
      parentRoute: typeof rootRouteImport;
    };
  }
}

const rootRouteChildren = { IndexRoute };
export const routeTree = rootRouteImport
  ._addFileChildren(rootRouteChildren)
  ._addFileTypes();
`,
  "src/routes/__root.tsx": `import {
  createRootRoute,
  HeadContent,
  Outlet,
  Scripts,
} from "@tanstack/react-router";
import type { ReactNode } from "react";
import { appTitle } from "../app.js";
import "../styles.css";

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

export const Route = createRootRoute({
  head: () => ({
    meta: [
      { charSet: "utf-8" },
      { name: "viewport", content: "width=device-width, initial-scale=1" },
      { title: appTitle },
    ],
  }),
  component: Outlet,
  shellComponent: RootDocument,
});
`,
  "src/routes/index.tsx": `import { createFileRoute } from "@tanstack/react-router";

export const Route = createFileRoute("/")({
  component: () => (
    <main>
      <p>TanStack Start</p>
      <h1>Ready to build.</h1>
    </main>
  ),
});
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

const compatibilityDate = (generatedAt: string): string => {
  const date = new Date(generatedAt);
  if (Number.isNaN(date.valueOf()))
    throw new Error(`Invalid generation timestamp: ${generatedAt}`);
  return date.toISOString().slice(0, 10);
};

const workerFiles = (
  generatedAt: string,
): Readonly<Record<string, string>> => ({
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
      test: "pnpm types && vitest run",
      typecheck: "pnpm types && tsc --noEmit",
      types:
        "wrangler types worker-configuration.d.ts --env-interface CloudflareBindings",
    },
    devDependencies: {
      "@cloudflare/vitest-pool-workers": "0.18.4",
      "@types/node": "24.10.4",
      typescript: "6.0.3",
      vitest: "4.1.10",
      wrangler: "4.110.0",
    },
  }),
  "pnpm-workspace.yaml": `allowBuilds:
  esbuild: true
  sharp: true
  workerd: true
`,
  "src/index.ts": `export default {
  async fetch(request, env): Promise<Response> {
    const url = new URL(request.url);
    console.log(JSON.stringify({
      event: "request",
      environment: env.ENVIRONMENT,
      method: request.method,
      path: url.pathname,
    }));
    if (url.pathname === "/health") {
      return Response.json({ status: "ok" });
    }
    return new Response("Hello from Cloudflare Workers");
  },
} satisfies ExportedHandler<CloudflareBindings>;
`,
  "test/index.spec.ts": `import { env } from "cloudflare:workers";
import {
  createExecutionContext,
  waitOnExecutionContext,
} from "cloudflare:test";
import { describe, expect, it } from "vitest";
import worker from "../src/index.js";

const IncomingRequest = Request<unknown, IncomingRequestCfProperties>;

const request = async (path: string) => {
  const context = createExecutionContext();
  const response = await worker.fetch(
    new IncomingRequest("https://example.com" + path),
    env,
    context,
  );
  await waitOnExecutionContext(context);
  return response;
};

describe("worker", () => {
  it("returns a response through the worker pool", async () => {
    expect(await (await request("/")).text()).toBe(
      "Hello from Cloudflare Workers",
    );
  });

  it("exposes a health response from the handler", async () => {
    expect(await (await request("/health")).json()).toEqual({ status: "ok" });
  });
});
`,
  "test/tsconfig.json": packageJson({
    extends: "../tsconfig.json",
    compilerOptions: { types: ["@cloudflare/vitest-pool-workers/types"] },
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
      types: ["./worker-configuration.d.ts"],
    },
    include: ["src/**/*.ts", "worker-configuration.d.ts", "vitest.config.ts"],
  }),
  "vitest.config.ts": `import { cloudflareTest } from "@cloudflare/vitest-pool-workers";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [
    cloudflareTest({
      wrangler: { configPath: "./wrangler.jsonc" },
    }),
  ],
});
`,
  "wrangler.jsonc": `${JSON.stringify(
    {
      $schema: "node_modules/wrangler/config-schema.json",
      name: "forge-cloudflare-worker",
      main: "src/index.ts",
      compatibility_date: compatibilityDate(generatedAt),
      compatibility_flags: ["nodejs_compat"],
      observability: {
        enabled: true,
        logs: { head_sampling_rate: 1 },
        traces: { enabled: true, head_sampling_rate: 0.01 },
      },
      vars: { ENVIRONMENT: "development" },
    },
    null,
    2,
  )}\n`,
});

export const tanstackStartGenerator: GeneratorDefinition = {
  metadata: {
    id: "tanstack-start",
    displayName: "TanStack Start",
    description: "Minimal strict-TypeScript TanStack Start application",
    version: "1.0.0",
    stacks: ["tanstack_start"],
    requiredCapabilities: [
      { name: "node", version: "24" },
      { name: "pnpm", version: "11.11.0" },
    ],
    provenance: {
      source: "npm:create-start",
      version: CREATE_START_VERSION,
      integrity: CREATE_START_INTEGRITY,
    },
  },
  async generate({ stagingDirectory, signal }) {
    await writeTemplate(stagingDirectory, signal, {
      ...tanstackFiles,
      "pnpm-lock.yaml": await capturedLockfile("tanstack-start"),
    });
  },
  validation: [
    {
      name: "install",
      executable: "pnpm",
      args: ["install", "--frozen-lockfile"],
    },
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
    requiredCapabilities: [
      { name: "node", version: "24" },
      { name: "pnpm", version: "11.11.0" },
    ],
    provenance: {
      source: "npm:create-cloudflare",
      version: C3_VERSION,
      integrity: C3_INTEGRITY,
    },
  },
  async generate({ stagingDirectory, signal, generatedAt }) {
    await writeTemplate(stagingDirectory, signal, {
      ...workerFiles(generatedAt),
      "pnpm-lock.yaml": await capturedLockfile("cloudflare-workers"),
    });
  },
  validation: [
    {
      name: "install",
      executable: "pnpm",
      args: ["install", "--frozen-lockfile"],
    },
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

export const createProductionRegistry = (): GeneratorRegistry => {
  const registry = new GeneratorRegistry();
  for (const generator of productionGenerators) registry.register(generator);
  return registry;
};
