import { access, constants, statfs } from "node:fs/promises";
import { cpus, freemem, platform, totalmem } from "node:os";

export interface DiagnosticCheck {
  name: string;
  ok: boolean;
  detail: string;
}

export async function collectDiagnostics(paths: {
  workspaceRoot: string;
  chunkRoot: string;
}): Promise<DiagnosticCheck[]> {
  const checks: DiagnosticCheck[] = [
    {
      name: "platform",
      ok: platform() === "darwin",
      detail: `${platform()} ${process.arch}`,
    },
    {
      name: "node",
      ok: Number(process.versions.node.split(".")[0]) >= 24,
      detail: process.versions.node,
    },
    {
      name: "cpu",
      ok: cpus().length > 0,
      detail: `${cpus().length} logical CPUs`,
    },
    {
      name: "memory",
      ok: freemem() > 0,
      detail: `${freemem()} free of ${totalmem()} bytes`,
    },
  ];
  for (const [name, path] of Object.entries(paths)) {
    try {
      await access(path, constants.R_OK | constants.W_OK | constants.X_OK);
      const disk = await statfs(path);
      checks.push({
        name,
        ok: disk.bavail > 0,
        detail: `${disk.bavail * disk.bsize} bytes available`,
      });
    } catch (error) {
      checks.push({
        name,
        ok: false,
        detail: error instanceof Error ? error.message : String(error),
      });
    }
  }
  return checks;
}
