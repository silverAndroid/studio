# Agent Handbook

This handbook expands on `katana/AGENTS.md` with practical workflows.

## Goals for agent work in this repo

- Preserve developer-facing API clarity.
- Keep compile-time safety as the default approach.
- Keep generated code deterministic and readable.
- Keep docs aligned with currently included Gradle modules.

## Current module names

The root build currently includes:

- `:katana:core`: public annotations and runtime APIs.
- `:katana:compiler`: KSP processor, validation logic, and code generation.

Other Katana directories such as `sample/`, `library/`, and `conductor/` may contain useful reference material, but they are not root build modules unless `settings.gradle.kts` includes them.

## Typical tasks and where to work

### 1) Add/update annotation behavior

- Edit `core/` annotation declarations.
- Update compiler symbol handling in `compiler/` when generation or validation changes.
- Add or adjust tests in compiler and/or core tests.
- Update docs with behavior changes.

### 2) Change DI graph validation

- Edit compiler validation logic.
- Update failing or expected diagnostics in compiler tests.
- Verify current included Katana modules still build.

### 3) Change generated runtime wiring

- Edit generation logic in `compiler/`.
- Verify generated component code supports existing runtime APIs.
- Check screen/viewmodel integration behavior.

### 4) Add sample usage scenario

- Use `sample/` or `library/` as reference material unless the work explicitly includes them in `settings.gradle.kts`.
- If adding those modules to the build, update root docs and use targeted build tasks for them.
- Keep examples minimal and representative.

## Validation checklist for agents

Before finishing:

1. `katana/README.md` and `katana/docs/*` are consistent with current behavior.
2. No references to non-existent APIs.
3. Module names and Gradle task paths match root `settings.gradle.kts`.
4. Current included module names use `:katana:core` and `:katana:compiler`, not stale names like `:katana-core` or `:katana-processor`.
5. If code changed, run relevant Gradle checks.

## Suggested checks

For currently included modules:

```bash
./gradlew :katana:compiler:test
./gradlew :katana:core:allTests
```

Use `./gradlew build` when a change crosses Katana and root application modules.

## Documentation style guidance

- Prefer concise examples over long snippets.
- Call out constraints explicitly, such as ViewModel and constructor requirements.
- Separate user-facing setup docs from internal architecture notes.
- Do not document planned behavior as if it is implemented.

## Common pitfalls

- Documenting planned behavior as if implemented.
- Forgetting to include target-specific KSP configurations.
- Introducing naming collisions across modules for generated imports.
- Copying stale module names from older docs instead of checking `settings.gradle.kts`.

## Fast reference

- Overview: `README.md`
- Setup: `docs/getting-started.md`
- Usage patterns: `docs/developer-guide.md`
- Internals: `docs/architecture.md`
- Quick agent rules: `AGENTS.md`
