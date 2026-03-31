# AGENTS.md

This file is a quick operational guide for coding agents working in this repository.

## Project map

- `katana-core`: public annotations + runtime APIs
- `katana-processor`: KSP processor, validation logic, and code generation
- `library`: sample KMP library module using Katana
- `sample`: sample app and integration patterns

## Where to change what

- Annotation or runtime API changes: `katana-core`
- Validation or generated code changes: `katana-processor`
- Usage examples / reproduction cases: `sample`
- Multi-module usage checks: `library` + `sample`

## Key API symbols

- Annotations: `@Inject`, `@Module`, `@Provides`, `@InstallIn`, `@KatanaApp`, `@KatanaViewModel`, `@Screen`
- Runtime functions: `katanaInject`, `katanaViewModel`
- Component interfaces: `KatanaComponent`, `SingletonComponent`, `ViewModelFactoryProvider`

## Agent guardrails

- Keep public API names stable unless explicitly asked.
- Prefer compile-time validation updates over runtime workarounds.
- Keep generated code deterministic and readable.
- Avoid introducing cross-module symbol-name collisions (`@Module`, `@Inject` classes).
- Do not document behavior not present in code.

## Suggested local checks

- Build and tests: `./gradlew build`
- Processor tests: `./gradlew :katana-processor:test`
- Core tests: `./gradlew :katana-core:test`
- Sample checks: `./gradlew :sample:build`

## When updating docs

- Keep `README.md` aligned with `/docs/*`.
- Ensure all links resolve.
- Use examples that mirror existing APIs and sample conventions.

For deeper workflows and task recipes, see `docs/agents.md`.
