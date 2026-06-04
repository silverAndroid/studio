# AGENTS.md

This file is a quick operational guide for coding agents working in `katana/`.

## Project map

Only `:katana:core` and `:katana:compiler` are currently included in the root `settings.gradle.kts` build.

- `core/`: public annotations and runtime APIs.
- `compiler/`: KSP processor, validation logic, and code generation.
- `library/`: sample KMP library module; reference material unless included in the build.
- `sample/`: sample app and integration patterns; reference material unless included in the build.
- `conductor/`: planning and design material.
- `docs/`: human-readable Katana documentation.

## Where to change what

- Annotation or runtime API changes: `core/`.
- Validation or generated code changes: `compiler/`.
- Usage examples or reproduction cases: `sample/` when it is intentionally included or being updated as reference material.
- Multi-module usage checks: `library/` and `sample/` when those modules are included in `settings.gradle.kts`.

## Key API symbols

- Annotations: `@Inject`, `@Module`, `@Provides`, `@InstallIn`, `@KatanaApp`, `@KatanaViewModel`, `@Screen`.
- Runtime functions: `katanaInject`, `katanaViewModel`.
- Component interfaces: `KatanaComponent`, `SingletonComponent`, `ViewModelFactoryProvider`.

## Agent guardrails

- Keep public API names stable unless explicitly asked.
- Prefer compile-time validation updates over runtime workarounds.
- Keep generated code deterministic and readable.
- Avoid introducing cross-module symbol-name collisions (`@Module`, `@Inject` classes).
- Do not document behavior not present in code.
- Verify module names and Gradle task paths against the root `settings.gradle.kts` before running or documenting commands.

## Suggested local checks

For currently included Katana modules:

- Processor/compiler tests: `./gradlew :katana:compiler:test`
- Core multiplatform checks: `./gradlew :katana:core:allTests`
- Broad repository check when behavior crosses modules: `./gradlew build`

If `library/` or `sample/` are added to the root build later, prefer their targeted tasks before falling back to `./gradlew build`.

## When updating docs

- Keep `katana/README.md` aligned with `katana/docs/*`.
- Ensure all links resolve.
- Use examples that mirror existing APIs and sample conventions.
- Do not use stale Gradle project names such as `:katana-core` or `:katana-processor`; current included paths use `:katana:core` and `:katana:compiler`.

For deeper workflows and task recipes, see `docs/agents.md`.
