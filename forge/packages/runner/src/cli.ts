#!/usr/bin/env node
import { mkdir } from "node:fs/promises";
import { homedir } from "node:os";
import { dirname, isAbsolute, join } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import { collectDiagnostics, type DiagnosticCheck } from "./diagnostics.js";
import { LaunchctlService } from "./service.js";

interface CliPaths {
  workspaceRoot: string;
  chunkRoot: string;
  plistPath: string;
  stdoutPath: string;
  stderrPath: string;
}

interface CliOptions extends CliPaths {
  intervalMs: number;
}

export async function runCli(
  args: readonly string[],
  output: (value: string) => void = console.log,
): Promise<number> {
  const [command, ...optionArgs] = args;
  if (!command || command === "help" || command === "--help") {
    output(usage());
    return command ? 0 : 2;
  }
  const options = parseOptions(optionArgs);
  const service = new LaunchctlService();
  if (command === "diagnostics") return printDiagnostics(options, output);
  if (command === "foreground") {
    const initial = await printDiagnostics(options, output);
    if (initial !== 0) return initial;
    await runForeground(options, output);
    return 0;
  }
  if (command === "install") {
    await preparePaths(options);
    await service.install(options.plistPath, {
      label: "dev.forge.runner",
      program: process.execPath,
      args: [
        fileURLToPath(import.meta.url),
        "foreground",
        "--workspace-root",
        options.workspaceRoot,
        "--chunk-root",
        options.chunkRoot,
        "--interval-ms",
        String(options.intervalMs),
      ],
      workingDirectory: options.workspaceRoot,
      stdoutPath: options.stdoutPath,
      stderrPath: options.stderrPath,
    });
    output(`installed ${options.plistPath}`);
    return 0;
  }
  if (command === "uninstall") {
    await service.uninstall(options.plistPath);
    output(`uninstalled ${options.plistPath}`);
    return 0;
  }
  if (command === "status") {
    const running = await service.status(options.plistPath);
    output(running ? "running" : "not installed");
    return running ? 0 : 1;
  }
  throw new Error(`unknown command: ${command}`);
}

async function runForeground(
  options: CliOptions,
  output: (value: string) => void,
): Promise<void> {
  let stopping = false;
  await new Promise<void>((resolve) => {
    const stop = (): void => {
      if (stopping) return;
      stopping = true;
      clearInterval(timer);
      process.off("SIGINT", stop);
      process.off("SIGTERM", stop);
      resolve();
    };
    const timer = setInterval(
      () => void printDiagnostics(options, output),
      options.intervalMs,
    );
    process.once("SIGINT", stop);
    process.once("SIGTERM", stop);
  });
}

async function printDiagnostics(
  options: CliOptions,
  output: (value: string) => void,
): Promise<number> {
  await preparePaths(options);
  const checks = await collectDiagnostics({
    workspaceRoot: options.workspaceRoot,
    chunkRoot: options.chunkRoot,
  });
  for (const check of checks) output(formatCheck(check));
  return checks.every(({ ok }) => ok) ? 0 : 1;
}

function formatCheck(check: DiagnosticCheck): string {
  return `${check.ok ? "ok" : "failed"}\t${check.name}\t${check.detail}`;
}

function parseOptions(args: readonly string[]): CliOptions {
  const defaults = defaultPaths();
  const values = new Map<string, string>();
  for (let index = 0; index < args.length; index += 2) {
    const name = args[index];
    const value = args[index + 1];
    if (!name?.startsWith("--") || value === undefined)
      throw new Error(`invalid option: ${name ?? ""}`);
    if (values.has(name)) throw new Error(`duplicate option: ${name}`);
    values.set(name, value);
  }
  const known = new Set([
    "--workspace-root",
    "--chunk-root",
    "--plist",
    "--stdout",
    "--stderr",
    "--interval-ms",
  ]);
  for (const name of values.keys())
    if (!known.has(name)) throw new Error(`unknown option: ${name}`);
  const options = {
    workspaceRoot: values.get("--workspace-root") ?? defaults.workspaceRoot,
    chunkRoot: values.get("--chunk-root") ?? defaults.chunkRoot,
    plistPath: values.get("--plist") ?? defaults.plistPath,
    stdoutPath: values.get("--stdout") ?? defaults.stdoutPath,
    stderrPath: values.get("--stderr") ?? defaults.stderrPath,
    intervalMs: Number(values.get("--interval-ms") ?? 60_000),
  };
  for (const path of [
    options.workspaceRoot,
    options.chunkRoot,
    options.plistPath,
    options.stdoutPath,
    options.stderrPath,
  ])
    if (!isAbsolute(path) || path.includes("\0"))
      throw new Error(`path must be absolute: ${path}`);
  if (!Number.isSafeInteger(options.intervalMs) || options.intervalMs < 1_000)
    throw new Error("interval must be an integer of at least 1000ms");
  return options;
}

function defaultPaths(): CliPaths {
  const library = join(homedir(), "Library");
  const support = join(library, "Application Support", "Forge Runner");
  const logs = join(library, "Logs", "Forge Runner");
  return {
    workspaceRoot: join(support, "workspaces"),
    chunkRoot: join(support, "chunks"),
    plistPath: join(library, "LaunchAgents", "dev.forge.runner.plist"),
    stdoutPath: join(logs, "runner.log"),
    stderrPath: join(logs, "runner.error.log"),
  };
}

async function preparePaths(paths: CliPaths): Promise<void> {
  await Promise.all([
    mkdir(paths.workspaceRoot, { recursive: true, mode: 0o700 }),
    mkdir(paths.chunkRoot, { recursive: true, mode: 0o700 }),
    mkdir(dirname(paths.stdoutPath), { recursive: true, mode: 0o700 }),
    mkdir(dirname(paths.stderrPath), { recursive: true, mode: 0o700 }),
  ]);
}

function usage(): string {
  return "usage: forge-runner <foreground|diagnostics|install|uninstall|status> [--workspace-root path] [--chunk-root path] [--plist path] [--stdout path] [--stderr path] [--interval-ms number]";
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? "").href) {
  runCli(process.argv.slice(2)).then(
    (code) => {
      process.exitCode = code;
    },
    (error) => {
      console.error(error instanceof Error ? error.message : String(error));
      process.exitCode = 1;
    },
  );
}
