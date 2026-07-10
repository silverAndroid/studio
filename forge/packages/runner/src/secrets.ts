import { spawn } from "node:child_process";

export interface ProcessRunner {
  run(
    executable: string,
    args: readonly string[],
    stdin?: string,
  ): Promise<string>;
}

export class SpawnProcessRunner implements ProcessRunner {
  run(
    executable: string,
    args: readonly string[],
    stdin?: string,
  ): Promise<string> {
    return new Promise((resolve, reject) => {
      const child = spawn(executable, [...args], {
        shell: false,
        stdio: ["pipe", "pipe", "pipe"],
      });
      const output: Buffer[] = [];
      const errors: Buffer[] = [];
      child.stdout.on("data", (chunk: Buffer) => output.push(chunk));
      child.stderr.on("data", (chunk: Buffer) => errors.push(chunk));
      child.once("error", reject);
      child.once("close", (code) => {
        if (code === 0) resolve(Buffer.concat(output).toString("utf8"));
        else
          reject(
            new Error(
              `${executable} exited ${code}: ${Buffer.concat(errors).toString("utf8").trim()}`,
            ),
          );
      });
      child.stdin.end(stdin);
    });
  }
}

export class OpSecretProvider {
  constructor(
    private readonly processes: ProcessRunner = new SpawnProcessRunner(),
  ) {}

  async fetch(reference: string): Promise<string> {
    if (!reference.startsWith("op://") || /[\r\n\0]/.test(reference))
      throw new Error("invalid 1Password reference");
    const value = (
      await this.processes.run("op", ["read", "--no-newline", reference])
    ).trimEnd();
    if (!value) throw new Error("1Password returned an empty secret");
    return value;
  }
}

export interface KeychainStore {
  get(service: string, account: string): Promise<string | null>;
  set(service: string, account: string, value: string): Promise<void>;
}

export class MacOSKeychainStore implements KeychainStore {
  constructor(
    private readonly processes: ProcessRunner = new SpawnProcessRunner(),
  ) {}

  async get(service: string, account: string): Promise<string | null> {
    validateKeychainName(service);
    validateKeychainName(account);
    try {
      return (
        await this.processes.run("/usr/bin/security", [
          "find-generic-password",
          "-s",
          service,
          "-a",
          account,
          "-w",
        ])
      ).trimEnd();
    } catch (error) {
      if (error instanceof Error && /exited 44:/.test(error.message))
        return null;
      throw error;
    }
  }

  async set(service: string, account: string, value: string): Promise<void> {
    validateKeychainName(service);
    validateKeychainName(account);
    if (!value || value.includes("\0"))
      throw new Error("invalid keychain value");
    await this.processes.run(
      "/usr/bin/security",
      ["add-generic-password", "-U", "-s", service, "-a", account, "-w"],
      `${value}\n`,
    );
  }
}

export async function bootstrapKeychain(
  store: KeychainStore,
  service: string,
  account: string,
  source: () => Promise<string>,
): Promise<{ value: string; created: boolean }> {
  const existing = await store.get(service, account);
  if (existing !== null) return { value: existing, created: false };
  const value = await source();
  if (!value) throw new Error("bootstrap secret is empty");
  await store.set(service, account, value);
  return { value, created: true };
}

function validateKeychainName(value: string): void {
  if (!value || /[\r\n\0]/.test(value))
    throw new Error("invalid keychain identifier");
}
