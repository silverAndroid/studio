# Agent Handbook

This handbook expands on `AGENTS.md` with practical workflows.

## Goals for agent work in this repo

- Preserve developer-facing API clarity.
- Keep compile-time safety as the default approach.
- Keep sample app aligned with core/processor behavior.

## Typical tasks and where to work

### 1) Add/update annotation behavior

- Edit `katana-core` annotation declarations.
- Update processor symbol handling in `katana-processor`.
- Add/adjust tests in processor and/or core tests.
- Update docs with behavior changes.

### 2) Change DI graph validation

- Edit `KatanaProcessor` validation methods.
- Update failing/expected diagnostics in processor tests.
- Verify sample still builds.

### 3) Change generated runtime wiring

- Edit generation logic in processor.
- Verify generated component supports existing runtime APIs.
- Check screen/viewmodel integration behavior.

### 4) Add sample usage scenario

- Implement in `sample` common code first.
- Ensure KSP target wiring remains intact in `sample/build.gradle.kts`.
- Keep examples minimal and representative.

## Validation checklist for agents

Before finishing:

1. `README.md` and `/docs` are consistent with current behavior.
2. No references to non-existent APIs.
3. Module names are accurate (`katana-core`, `katana-processor`, `library`, `sample`).
4. If code changed, run relevant gradle checks.

## Documentation style guidance

- Prefer concise examples over long snippets.
- Call out constraints explicitly (e.g., ViewModel + constructor requirements).
- Separate user-facing setup docs from internal architecture notes.

## Common pitfalls

- Documenting planned behavior as if implemented.
- Forgetting to include target-specific KSP configurations.
- Introducing naming collisions across modules for generated imports.

## Fast reference

- Overview: `README.md`
- Setup: `docs/getting-started.md`
- Usage patterns: `docs/developer-guide.md`
- Internals: `docs/architecture.md`
- Quick agent rules: `AGENTS.md`
