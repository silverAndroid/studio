---
version: 1
polling:
  intervalMs: 30000
  maxConcurrentRuns: 2
retries:
  maxAttempts: 3
  initialDelayMs: 5000
  maxDelayMs: 300000
  multiplier: 2
stacks:
  allowed: ["tanstack_start", "android", "ios", "kmp", "ktor", "cloudflare_workers"]
models:
  allowed: ["openrouter/auto"]
  denied: []
  requiredCapabilities: ["tools"]
  maxFallbacks: 2
budgets:
  maxInputTokens: 500000
  maxOutputTokens: 100000
  maxCostUsd: 25
  maxDurationMs: 7200000
commands:
  executables: ["git", "jj", "node", "pnpm"]
  packages: []
  allowApprovalExceptions: true
  maxArgs: 256
hooks: []
features:
  linearWrites: false
  repositoryWrites: false
  discord: false
  honcho: false
  remoteRunners: true
  previews: true
---

# Forge Workflow

Build, validate, and preserve generated projects in their assigned workspaces.
