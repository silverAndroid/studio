# Product Guidelines: Katana

## Tone and Style
- **Friendly yet Concise:** Documentation and error messages should be approachable and helpful while remaining brief and high-signal.
- **Supportive & Direct:** Aim to guide the developer through complex DI configurations with clear, actionable advice.

## API Design Principles
- **Boilerplate Reduction:** Prioritize APIs that minimize repetitive code (e.g., automated `@InstallIn` where possible).
- **Fail Fast (Compile-time):** Ensure that dependency graph errors are caught during the build process with clear, informative messages.
- **Idiomatic Kotlin:** Use Kotlin-first features like extension functions, property delegates, and named/default parameters to make the API feel native to KMP.

## Developer Experience (DX)
- **Simplicity at Scale:** The DI system must remain manageable as projects grow in complexity.
- **Top-Tier IDE Support:** Ensure that the generated code and annotations play well with IDE features like auto-complete and find-usages.
- **Build Performance:** Focus on efficient KSP processing to minimize the impact on incremental compilation and overall build times.

## Error Handling
- **Explanatory & Educational:** When a dependency cannot be satisfied, the error message should explain *why* it failed and how the graph is currently constructed.
- **Actionable & Direct (Fallback):** If a detailed explanation is not possible, provide a direct link or pointer to the offending DI configuration.
- **Consistency:** Maintain a style of error reporting that feels familiar to existing Hilt users.
