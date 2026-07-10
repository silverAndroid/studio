import { createHash, randomUUID } from "node:crypto";
import { access, readFile, rename, writeFile } from "node:fs/promises";
import { dirname, join, resolve } from "node:path";
import {
  diagnoseWorkflow,
  type Workflow,
  type WorkflowDiagnostic,
  WorkflowSchema,
  type WorkflowVersionId,
} from "@forge/contracts";

export type { Workflow, WorkflowDiagnostic };

export interface LoadedWorkflow {
  id: WorkflowVersionId;
  version: number;
  source: string;
  body: string;
  workflow: Workflow;
  hash: string;
  path: string;
  createdAt: string;
  diagnostics: WorkflowDiagnostic[];
}

export interface WorkflowVersionStore {
  save(version: Omit<LoadedWorkflow, "path">): Promise<void>;
}

const scalar = (value: string): unknown => {
  const text = value.trim();
  if (text === "true") return true;
  if (text === "false") return false;
  if (text === "null") return null;
  if (/^-?\d+(\.\d+)?$/.test(text)) return Number(text);
  if (text.startsWith("[") || text.startsWith("{")) return JSON.parse(text);
  return text.replace(/^(['"])(.*)\1$/, "$2");
};

export const parseFrontMatter = (
  source: string,
): { attributes: unknown; body: string } => {
  if (!source.startsWith("---\n"))
    throw new Error("WORKFLOW.md must begin with front matter");
  const end = source.indexOf("\n---", 4);
  if (end < 0) throw new Error("WORKFLOW.md front matter is not terminated");
  const text = source.slice(4, end);
  if (text.trim().startsWith("{")) {
    return {
      attributes: JSON.parse(text),
      body: source.slice(end + 4).replace(/^\n/, ""),
    };
  }
  const root: Record<string, unknown> = {};
  const stack: Array<{ indent: number; value: Record<string, unknown> }> = [
    { indent: -1, value: root },
  ];
  for (const [index, line] of text.split("\n").entries()) {
    if (line.trim() === "" || line.trimStart().startsWith("#")) continue;
    const match = /^(\s*)([A-Za-z][A-Za-z0-9]*):(?:\s*(.*))?$/.exec(line);
    if (!match) throw new Error(`Invalid front matter at line ${index + 2}`);
    const indent = match[1]?.length ?? 0;
    const key = match[2] as string;
    const raw = match[3] ?? "";
    while ((stack.at(-1)?.indent ?? -1) >= indent) stack.pop();
    const parent = stack.at(-1)?.value;
    if (!parent) throw new Error(`Invalid indentation at line ${index + 2}`);
    if (raw === "") {
      const child: Record<string, unknown> = {};
      parent[key] = child;
      stack.push({ indent, value: child });
    } else parent[key] = scalar(raw);
  }
  return { attributes: root, body: source.slice(end + 4).replace(/^\n/, "") };
};

export const validateWorkflow = (
  input: unknown,
): { workflow?: Workflow; diagnostics: WorkflowDiagnostic[] } => {
  const diagnostics = diagnoseWorkflow(input);
  const result = WorkflowSchema.safeParse(input);
  return result.success
    ? { workflow: result.data, diagnostics }
    : { diagnostics };
};

export const renderWorkflow = (
  body: string,
  values: Record<string, string>,
): string =>
  body.replace(
    /\{\{\s*([A-Za-z][A-Za-z0-9_.-]*)\s*\}\}/g,
    (_all, key: string) => values[key] ?? "",
  );

export const hashWorkflow = (source: string): string =>
  createHash("sha256").update(source.replace(/\r\n/g, "\n")).digest("hex");

export const discoverWorkflow = async (start: string): Promise<string> => {
  let current = resolve(start);
  for (;;) {
    const candidate = join(current, "WORKFLOW.md");
    try {
      await access(candidate);
      return candidate;
    } catch {
      const parent = dirname(current);
      if (parent === current)
        throw new Error(`WORKFLOW.md not found from ${start}`);
      current = parent;
    }
  }
};

export class WorkflowManager {
  #current?: LoadedWorkflow;
  #lastInvalidDiagnostics: WorkflowDiagnostic[] = [];
  #updates = Promise.resolve();

  constructor(
    private readonly path: string,
    private readonly store?: WorkflowVersionStore,
  ) {}

  get current(): LoadedWorkflow | undefined {
    return this.#current;
  }

  get lastInvalidDiagnostics(): readonly WorkflowDiagnostic[] {
    return this.#lastInvalidDiagnostics;
  }

  async load(): Promise<LoadedWorkflow> {
    const source = await readFile(this.path, "utf8");
    const loaded = this.parseSource(source);
    return this.publish(loaded);
  }

  update(source: string, expectedHash: string): Promise<LoadedWorkflow> {
    const run = async (): Promise<LoadedWorkflow> => {
      if (this.#current && this.#current.hash !== expectedHash)
        throw new Error("WORKFLOW_CHANGED");
      const loaded = this.parseSource(source);
      const temporary = `${this.path}.${process.pid}.${Date.now()}.${randomUUID()}.tmp`;
      await writeFile(temporary, source, {
        encoding: "utf8",
        mode: 0o600,
        flag: "wx",
      });
      await rename(temporary, this.path);
      return this.publish(loaded);
    };
    const result = this.#updates.then(run, run);
    this.#updates = result.then(
      () => undefined,
      () => undefined,
    );
    return result;
  }

  async reload(): Promise<LoadedWorkflow> {
    const source = await readFile(this.path, "utf8");
    try {
      const loaded = this.parseSource(source);
      return await this.publish(loaded);
    } catch (cause) {
      if (!this.#current) throw cause;
      return this.#current;
    }
  }

  private parseSource(source: string): LoadedWorkflow {
    let parsed: { attributes: unknown; body: string };
    try {
      parsed = parseFrontMatter(source);
    } catch (cause) {
      this.#lastInvalidDiagnostics = [
        {
          severity: "error",
          code: "invalid_front_matter",
          message: cause instanceof Error ? cause.message : String(cause),
          path: [],
        },
      ];
      throw cause;
    }
    const result = validateWorkflow(parsed.attributes);
    this.#lastInvalidDiagnostics = result.diagnostics;
    if (!result.workflow)
      throw new Error(
        `Invalid workflow: ${result.diagnostics.map((item) => `${item.path.join(".")}: ${item.message}`).join("; ")}`,
      );
    return {
      id: randomUUID() as WorkflowVersionId,
      version: (this.#current?.version ?? 0) + 1,
      source,
      body: parsed.body,
      workflow: result.workflow,
      hash: hashWorkflow(source),
      path: this.path,
      createdAt: new Date().toISOString(),
      diagnostics: [],
    };
  }

  private async publish(loaded: LoadedWorkflow): Promise<LoadedWorkflow> {
    const { path: _path, ...version } = loaded;
    await this.store?.save(version);
    this.#current = loaded;
    this.#lastInvalidDiagnostics = [];
    return loaded;
  }
}
