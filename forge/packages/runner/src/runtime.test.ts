import { access, mkdir, mkdtemp, readFile, rm } from "node:fs/promises";
import { createServer } from "node:http";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { afterEach, describe, expect, it } from "vitest";
import { runCli } from "./cli.js";
import {
  ApprovalStore,
  CommandExecutor,
  commandDigest,
  StreamingRedactor,
} from "./command.js";
import {
  allowArguments,
  allowPackages,
  createCommandPolicy,
  packageName,
} from "./policy.js";
import { tunnelHttp } from "./preview.js";
import {
  bootstrapKeychain,
  type KeychainStore,
  MacOSKeychainStore,
  OpSecretProvider,
  type ProcessRunner,
} from "./secrets.js";
import { generateLaunchdPlist } from "./service.js";

const temporary: string[] = [];
afterEach(async () =>
  Promise.all(
    temporary
      .splice(0)
      .map((path) => rm(path, { recursive: true, force: true })),
  ),
);

const limits = {
  timeoutMs: 5_000,
  maxOutputBytes: 1024 * 1024,
  maxMemoryMb: 256,
  maxCpuSeconds: 2,
};

async function commandRoot(): Promise<string> {
  const root = await mkdtemp(join(tmpdir(), "forge-command-"));
  temporary.push(root);
  await mkdir(join(root, "cwd"));
  return root;
}

describe("CommandExecutor", () => {
  it("requires a digest-bound one-time approval only for policy exceptions", async () => {
    const root = await commandRoot();
    const approvals = new ApprovalStore();
    const allowed = new CommandExecutor(
      root,
      {
        allowExecutable: () => true,
        environment: {},
      },
      approvals,
    );
    const request = {
      executable: "/bin/echo",
      args: ["allowed"],
      cwd: "cwd",
      envKeys: [],
      reason: "test",
    };
    const running = await allowed.execute(
      "00000000-0000-4000-8000-000000000001",
      request,
      limits,
      undefined,
      () => {},
    );
    expect((await running.result).exitCode).toBe(0);

    const exceptional = new CommandExecutor(
      root,
      { allowExecutable: () => false, environment: {} },
      approvals,
    );
    const approvalId = "00000000-0000-4000-8000-000000000002";
    approvals.approve(approvalId, commandDigest(request, limits));
    await expect(
      exceptional.execute(
        "00000000-0000-4000-8000-000000000003",
        { ...request, args: ["changed"] },
        limits,
        approvalId,
        () => {},
      ),
    ).rejects.toThrow("exact command");
    const attempts = await Promise.allSettled([
      exceptional.execute(
        "00000000-0000-4000-8000-000000000004",
        request,
        limits,
        approvalId,
        () => {},
      ),
      exceptional.execute(
        "00000000-0000-4000-8000-000000000005",
        request,
        limits,
        approvalId,
        () => {},
      ),
    ]);
    expect(
      attempts.filter(({ status }) => status === "fulfilled"),
    ).toHaveLength(1);
    const accepted = attempts.find(({ status }) => status === "fulfilled");
    if (accepted?.status === "fulfilled")
      expect((await accepted.value.result).exitCode).toBe(0);
  });

  it("confines filesystem writes to the workspace", async () => {
    const root = await commandRoot();
    const outside = join(tmpdir(), `forge-escape-${crypto.randomUUID()}`);
    const executor = new CommandExecutor(
      root,
      { allowExecutable: () => true, environment: {} },
      new ApprovalStore(),
    );
    const script = `const fs=require('node:fs');fs.writeFileSync('inside','ok');fs.writeFileSync(${JSON.stringify(outside)},'escape')`;
    const running = await executor.execute(
      "00000000-0000-4000-8000-000000000006",
      {
        executable: process.execPath,
        args: ["-e", script],
        cwd: "cwd",
        envKeys: [],
        reason: "confinement test",
      },
      limits,
      undefined,
      () => {},
    );
    expect((await running.result).exitCode).not.toBe(0);
    expect(await readFile(join(root, "cwd/inside"), "utf8")).toBe("ok");
    await expect(access(outside)).rejects.toThrow();
  });

  it("passes arguments directly without shell evaluation", async () => {
    const root = await commandRoot();
    const output: string[] = [];
    const executor = new CommandExecutor(
      root,
      { allowExecutable: () => true, environment: {} },
      new ApprovalStore(),
    );
    const running = await executor.execute(
      "00000000-0000-4000-8000-000000000007",
      {
        executable: "/bin/echo",
        args: ["$(touch interpolated)"],
        cwd: "cwd",
        envKeys: [],
        reason: "argument test",
      },
      limits,
      undefined,
      ({ data }) => output.push(data),
    );
    expect((await running.result).exitCode).toBe(0);
    expect(output.join("")).toContain("$(touch interpolated)");
    await expect(access(join(root, "cwd/interpolated"))).rejects.toThrow();
  });
});

describe("command policy", () => {
  it("validates arguments, package specifiers, and exact executables", () => {
    expect(allowArguments(["safe"], { denied: [/^--unsafe$/] })).toBe(true);
    expect(allowArguments(["--unsafe"], { denied: [/^--unsafe$/] })).toBe(
      false,
    );
    expect(packageName("@scope/tool@1.2.3")).toBe("@scope/tool");
    expect(packageName("https://example.com/tool.tgz")).toBeNull();
    expect(allowPackages(["tool@1"], ["tool"])).toBe(true);
    const policy = createCommandPolicy([
      {
        executable: "/opt/homebrew/bin/pnpm",
        subcommands: ["add"],
        packages: ["tool", "@scope/tool"],
        arguments: { denied: [/^--config(?:\.|$)/] },
      },
    ]);
    expect(
      policy.allowExecutable("/opt/homebrew/bin/pnpm", [
        "add",
        "@scope/tool@1.2.3",
      ]),
    ).toBe(true);
    expect(
      policy.allowExecutable("/tmp/pnpm", ["add", "@scope/tool@1.2.3"]),
    ).toBe(false);
    expect(
      policy.allowExecutable("/opt/homebrew/bin/pnpm", ["add", "unapproved"]),
    ).toBe(false);
  });
});

describe("StreamingRedactor", () => {
  it("redacts secrets split across UTF-8 chunks without leaking or losing output", () => {
    const redactor = new StreamingRedactor(["secret-value"]);
    const source = Buffer.from("before secret-value after π");
    const chunks = [
      source.subarray(0, 10),
      source.subarray(10, 17),
      source.subarray(17, source.length - 1),
      source.subarray(source.length - 1),
    ];
    const output = [
      ...chunks.map((chunk) => redactor.write(chunk).data),
      redactor.end().data,
    ].join("");
    expect(output).toBe("before [REDACTED] after π");
    expect(output).not.toContain("secret-value");
  });
});

describe("preview tunnel", () => {
  it("proxies HTTP only to loopback", async () => {
    const server = createServer((request, response) => {
      expect(request.headers.host).toBe(
        `127.0.0.1:${(server.address() as { port: number }).port}`,
      );
      response.writeHead(201, { "x-test": "yes" });
      response.end("ok");
    });
    await new Promise<void>((resolve) =>
      server.listen(0, "127.0.0.1", resolve),
    );
    const port = (server.address() as { port: number }).port;
    const response = await tunnelHttp(port, {
      method: "GET",
      path: "/health",
      headers: { host: "evil" },
    });
    expect(response.status).toBe(201);
    expect(response.body.toString()).toBe("ok");
    await new Promise<void>((resolve, reject) =>
      server.close((error) => (error ? reject(error) : resolve())),
    );
  });
});

describe("runner CLI", () => {
  it("runs foreground diagnostics with explicit roots", async () => {
    const root = await mkdtemp(join(tmpdir(), "forge-cli-"));
    temporary.push(root);
    const output: string[] = [];
    const result = await runCli(
      [
        "diagnostics",
        "--workspace-root",
        join(root, "workspaces"),
        "--chunk-root",
        join(root, "chunks"),
        "--plist",
        join(root, "runner.plist"),
        "--stdout",
        join(root, "logs/stdout"),
        "--stderr",
        join(root, "logs/stderr"),
      ],
      (value) => output.push(value),
    );
    expect(result).toBe(0);
    expect(output.some((line) => line.includes("\tplatform\t"))).toBe(true);
    expect(output.some((line) => line.includes("\tworkspaceRoot\t"))).toBe(
      true,
    );
  });
});

describe("service and secrets", () => {
  it("escapes launchd configuration", () => {
    const plist = generateLaunchdPlist({
      label: "dev.forge.runner",
      program: "/tmp/a&b",
      stdoutPath: "/tmp/out",
      stderrPath: "/tmp/err",
    });
    expect(plist).toContain("/tmp/a&amp;b");
  });

  it("never places a Keychain secret in process arguments", async () => {
    const calls: { args: readonly string[]; stdin?: string }[] = [];
    const processRunner: ProcessRunner = {
      async run(_executable, args, stdin) {
        calls.push({ args: [...args], stdin });
        return "";
      },
    };
    await new MacOSKeychainStore(processRunner).set(
      "forge",
      "runner",
      "highly-sensitive",
    );
    expect(calls[0]?.args).not.toContain("highly-sensitive");
    expect(calls[0]?.stdin).toBe("highly-sensitive\n");
  });

  it("fetches op references and bootstraps keychain once", async () => {
    const calls: string[][] = [];
    const processRunner: ProcessRunner = {
      async run(_executable, args) {
        calls.push([...args]);
        return "token";
      },
    };
    expect(
      await new OpSecretProvider(processRunner).fetch("op://vault/item/field"),
    ).toBe("token");
    const values = new Map<string, string>();
    const keychain: KeychainStore = {
      async get(service, account) {
        return values.get(`${service}/${account}`) ?? null;
      },
      async set(service, account, value) {
        values.set(`${service}/${account}`, value);
      },
    };
    expect(
      (await bootstrapKeychain(keychain, "forge", "runner", async () => "new"))
        .created,
    ).toBe(true);
    expect(
      (
        await bootstrapKeychain(
          keychain,
          "forge",
          "runner",
          async () => "other",
        )
      ).value,
    ).toBe("new");
    expect(calls).toEqual([["read", "--no-newline", "op://vault/item/field"]]);
  });
});
