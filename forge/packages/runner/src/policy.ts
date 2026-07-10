import type { CommandPolicy } from "./command.js";

export interface ArgumentPolicy {
  maximumCount?: number;
  maximumLength?: number;
  allowed?: readonly RegExp[];
  denied?: readonly RegExp[];
}

export interface CommandRule {
  executable: string;
  arguments?: ArgumentPolicy;
  subcommands?: readonly string[];
  packages?: readonly string[];
}

export interface PolicyOptions {
  environment?: Readonly<Record<string, string | undefined>>;
  secrets?: readonly string[];
  killGraceMs?: number;
}

export function allowArguments(
  args: readonly string[],
  policy: ArgumentPolicy = {},
): boolean {
  const maximumCount = policy.maximumCount ?? 256;
  const maximumLength = policy.maximumLength ?? 4096;
  if (args.length > maximumCount) return false;
  return args.every((argument) => {
    if (
      argument.length > maximumLength ||
      argument.includes("\0") ||
      policy.denied?.some((pattern) => matches(pattern, argument))
    ) {
      return false;
    }
    return (
      !policy.allowed ||
      policy.allowed.some((pattern) => matches(pattern, argument))
    );
  });
}

export function packageName(specifier: string): string | null {
  const match = specifier.match(
    /^(?<name>(?:@[a-z0-9][a-z0-9._-]*\/)?[a-z0-9][a-z0-9._-]*)(?:@[^\s/\\]+)?$/i,
  );
  return match?.groups?.name ?? null;
}

export function allowPackages(
  specifiers: readonly string[],
  packages: readonly string[],
): boolean {
  const allowed = new Set(packages);
  return specifiers.every((specifier) => {
    const name = packageName(specifier);
    return name !== null && allowed.has(name);
  });
}

export function createCommandPolicy(
  rules: readonly CommandRule[],
  options: PolicyOptions = {},
): CommandPolicy {
  return {
    environment: options.environment ?? {},
    secrets: options.secrets,
    killGraceMs: options.killGraceMs,
    allowExecutable(executable, args) {
      return rules.some((rule) => {
        if (executable !== rule.executable) return false;
        if (!allowArguments(args, rule.arguments)) return false;
        const subcommand = args[0];
        if (
          rule.subcommands &&
          (!subcommand || !rule.subcommands.includes(subcommand))
        )
          return false;
        if (!rule.packages) return true;
        const packageArguments = rule.subcommands ? args.slice(1) : args;
        return allowPackages(
          packageArguments.filter((argument) => !argument.startsWith("-")),
          rule.packages,
        );
      });
    },
  };
}

function matches(pattern: RegExp, value: string): boolean {
  pattern.lastIndex = 0;
  return pattern.test(value);
}
