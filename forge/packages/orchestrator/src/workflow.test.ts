import { mkdtemp, readFile, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import {
  discoverWorkflow,
  hashWorkflow,
  parseFrontMatter,
  renderWorkflow,
  validateWorkflow,
  type Workflow,
  WorkflowManager,
} from "./workflow.js";

const workflow: Workflow = {
  version: 1,
  polling: { intervalMs: 1000, maxConcurrentRuns: 2 },
  retries: {
    maxAttempts: 3,
    initialDelayMs: 100,
    maxDelayMs: 1000,
    multiplier: 2,
  },
  stacks: { allowed: ["tanstack_start"], default: "tanstack_start" },
  models: {
    allowed: ["openrouter/auto"],
    denied: [],
    requiredCapabilities: ["tools"],
    maxFallbacks: 2,
  },
  budgets: {
    maxInputTokens: 100,
    maxOutputTokens: 100,
    maxCostUsd: 1,
    maxDurationMs: 1000,
  },
  commands: {
    executables: ["jj"],
    packages: [],
    allowApprovalExceptions: true,
    maxArgs: 20,
  },
  hooks: [],
  features: {
    linearWrites: false,
    repositoryWrites: false,
    discord: true,
    honcho: false,
    remoteRunners: true,
    previews: true,
  },
};
const source = (value: unknown = workflow): string =>
  `---\n${JSON.stringify(value)}\n---\nBuild {{issue.title}}`;

describe("workflow", () => {
  it("parses, renders and hashes normalized sources", () => {
    const parsed = parseFrontMatter(source());
    expect(parsed.attributes).toEqual(workflow);
    expect(renderWorkflow(parsed.body, { "issue.title": "A thing" })).toBe(
      "Build A thing",
    );
    expect(hashWorkflow("a\r\n")).toBe(hashWorkflow("a\n"));
  });

  it("uses the frozen workflow contract and diagnostics", () => {
    const invalid = {
      ...workflow,
      retries: { ...workflow.retries, maxAttempts: 21 },
    };
    const result = validateWorkflow(invalid);
    expect(result.workflow).toBeUndefined();
    expect(result.diagnostics).toContainEqual(
      expect.objectContaining({ path: ["retries", "maxAttempts"] }),
    );
  });

  it("discovers, persists and atomically updates a workflow", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-workflow-"));
    const nested = join(root, "a", "b");
    await import("node:fs/promises").then(({ mkdir }) =>
      mkdir(nested, { recursive: true }),
    );
    const path = join(root, "WORKFLOW.md");
    await writeFile(path, source());
    expect(await discoverWorkflow(nested)).toBe(path);
    const saved: string[] = [];
    const manager = new WorkflowManager(path, {
      async save(value) {
        expect(await readFile(path, "utf8")).toBe(value.source);
        saved.push(value.hash);
      },
    });
    const initial = await manager.load();
    const updatedSource = source({
      ...workflow,
      polling: { intervalMs: 2000, maxConcurrentRuns: 2 },
    });
    const updated = await manager.update(updatedSource, initial.hash);
    expect(updated.workflow.polling.intervalMs).toBe(2000);
    expect(await readFile(path, "utf8")).toBe(updatedSource);
    expect(saved).toHaveLength(2);
    await expect(manager.update(source(), initial.hash)).rejects.toThrow(
      "WORKFLOW_CHANGED",
    );
  });

  it("serializes compare-and-swap updates before publication", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-workflow-cas-"));
    const path = join(root, "WORKFLOW.md");
    await writeFile(path, source());
    const manager = new WorkflowManager(path);
    const initial = await manager.load();
    const first = source({
      ...workflow,
      polling: { intervalMs: 2000, maxConcurrentRuns: 2 },
    });
    const second = source({
      ...workflow,
      polling: { intervalMs: 3000, maxConcurrentRuns: 2 },
    });
    const results = await Promise.allSettled([
      manager.update(first, initial.hash),
      manager.update(second, initial.hash),
    ]);
    expect(results.map(({ status }) => status).sort()).toEqual([
      "fulfilled",
      "rejected",
    ]);
    expect(await readFile(path, "utf8")).toBe(first);
    expect(manager.current?.source).toBe(first);
  });

  it("keeps the last valid workflow after an invalid reload", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-workflow-"));
    const path = join(root, "WORKFLOW.md");
    await writeFile(path, source());
    const manager = new WorkflowManager(path);
    const initial = await manager.load();
    await writeFile(path, source({ version: 1 }));
    expect(await manager.reload()).toBe(initial);
    expect(manager.lastInvalidDiagnostics.length).toBeGreaterThan(0);
  });
});
