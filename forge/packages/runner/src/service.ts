import { spawn } from "node:child_process";
import { mkdir, rm, writeFile } from "node:fs/promises";
import { dirname } from "node:path";

export interface LaunchdConfig {
  label: string;
  program: string;
  args?: readonly string[];
  environment?: Readonly<Record<string, string>>;
  workingDirectory?: string;
  stdoutPath: string;
  stderrPath: string;
  keepAlive?: boolean;
  runAtLoad?: boolean;
}

export function generateLaunchdPlist(config: LaunchdConfig): string {
  if (!/^[A-Za-z0-9._-]+$/.test(config.label))
    throw new Error("invalid launchd label");
  const argumentsXml = [config.program, ...(config.args ?? [])]
    .map((argument) => `<string>${xml(argument)}</string>`)
    .join("");
  const environmentXml = config.environment
    ? `<key>EnvironmentVariables</key><dict>${Object.entries(config.environment)
        .sort(([a], [b]) => a.localeCompare(b))
        .map(
          ([key, value]) =>
            `<key>${xml(key)}</key><string>${xml(value)}</string>`,
        )
        .join("")}</dict>`
    : "";
  const workingDirectoryXml = config.workingDirectory
    ? `<key>WorkingDirectory</key><string>${xml(config.workingDirectory)}</string>`
    : "";
  return `<?xml version="1.0" encoding="UTF-8"?>\n<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">\n<plist version="1.0"><dict><key>Label</key><string>${xml(config.label)}</string><key>ProgramArguments</key><array>${argumentsXml}</array>${workingDirectoryXml}${environmentXml}<key>StandardOutPath</key><string>${xml(config.stdoutPath)}</string><key>StandardErrorPath</key><string>${xml(config.stderrPath)}</string><key>KeepAlive</key><${config.keepAlive === false ? "false" : "true"}/><key>RunAtLoad</key><${config.runAtLoad === false ? "false" : "true"}/></dict></plist>\n`;
}

export interface ServiceController {
  install(plistPath: string, config: LaunchdConfig): Promise<void>;
  start(plistPath: string): Promise<void>;
  stop(plistPath: string): Promise<void>;
  status(plistPath: string): Promise<boolean>;
  uninstall(plistPath: string): Promise<void>;
}

export class LaunchctlService implements ServiceController {
  constructor(private readonly domain = `gui/${process.getuid?.() ?? 0}`) {}

  async install(plistPath: string, config: LaunchdConfig): Promise<void> {
    if (await this.status(plistPath))
      await runLaunchctl(["bootout", this.domain, plistPath]);
    await mkdir(dirname(plistPath), { recursive: true, mode: 0o700 });
    await writeFile(plistPath, generateLaunchdPlist(config), { mode: 0o600 });
    await runLaunchctl(["bootstrap", this.domain, plistPath]);
  }

  async start(plistPath: string): Promise<void> {
    await runLaunchctl([
      "kickstart",
      "-k",
      `${this.domain}/${labelFromPath(plistPath)}`,
    ]);
  }

  async stop(plistPath: string): Promise<void> {
    await runLaunchctl([
      "kill",
      "SIGTERM",
      `${this.domain}/${labelFromPath(plistPath)}`,
    ]);
  }

  async status(plistPath: string): Promise<boolean> {
    const result = await runLaunchctl(
      ["print", `${this.domain}/${labelFromPath(plistPath)}`],
      true,
    );
    return result === 0;
  }

  async uninstall(plistPath: string): Promise<void> {
    if (await this.status(plistPath))
      await runLaunchctl(["bootout", this.domain, plistPath]);
    await rm(plistPath, { force: true });
  }
}

function runLaunchctl(
  args: readonly string[],
  acceptFailure = false,
): Promise<number> {
  return new Promise((resolve, reject) => {
    const child = spawn("/bin/launchctl", [...args], {
      shell: false,
      stdio: ["ignore", "pipe", "pipe"],
    });
    const errors: Buffer[] = [];
    child.stderr.on("data", (chunk: Buffer) => errors.push(chunk));
    child.once("error", reject);
    child.once("close", (code) => {
      const exitCode = code ?? 1;
      if (exitCode === 0 || acceptFailure) resolve(exitCode);
      else
        reject(
          new Error(
            `launchctl exited ${exitCode}: ${Buffer.concat(errors).toString("utf8").trim()}`,
          ),
        );
    });
  });
}

function labelFromPath(path: string): string {
  const filename = path.split("/").at(-1) ?? "";
  return filename.endsWith(".plist") ? filename.slice(0, -6) : filename;
}

function xml(value: string): string {
  return value
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&apos;");
}
