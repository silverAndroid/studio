# Specification: Module Aggregation

## Objective
Enable Katana to support multi-module projects by aggregating DI metadata from library modules and generating a unified component in the main application module. This allows dependencies defined in library modules to be seamlessly injected and used within the entire application.

## Scope
- **Metadata Generation**: Enhance the KSP processor to emit metadata files (e.g., in `META-INF`) containing information about `@Module`, `@Provides`, and `@Inject` classes found within a module.
- **Cross-Module Discovery**: Implement logic in the KSP processor to scan for and read these metadata files from all project dependencies.
- **Unified Graph Generation**: The processor in the "main" module (the one with `@KatanaApp`) must aggregate all discovered metadata to generate a single, comprehensive `KatanaComponent`.
- **@InstallIn Routing**: Support `@InstallIn` to allow modules to specify which component they should be aggregated into, even across Gradle boundaries.

## Acceptance Criteria
- [ ] Library modules generate valid metadata files in their build outputs.
- [ ] The app module's KSP processor successfully reads metadata from upstream library dependencies.
- [ ] A unified `KatanaComponent` is generated containing bindings from all aggregated modules.
- [ ] Dependencies defined in a library module can be successfully injected into classes in the app module.
- [ ] Build fails with clear errors if a cross-module dependency cannot be satisfied.
- [ ] Integration tests verify multi-module DI functionality across supported targets.
