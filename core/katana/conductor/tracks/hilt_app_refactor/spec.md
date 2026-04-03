# Specification: @KatanaApp Refactoring

## Objective
Simplify the application entry point by refactoring `@KatanaApp` to target `@Composable` functions. This change automates the creation and provision of the `KatanaComponent`, reducing manual boilerplate for developers.

## Scope
- **Annotation Update**: Change `@KatanaApp` target to `FUNCTION` in the core module.
- **Processor Logic**:
    - Validate that `@KatanaApp` is applied to a `@Composable` function.
    - Generate a `Hilt_{OriginalFunctionName}` wrapper Composable.
    - The wrapper handles `remember { KatanaComponent() }` and `hilt.kmp.KatanaApp(component) { ... }`.
- **Sample Migration**: Consolidate all sample logic into `commonMain` and adopt the new pattern.

## Acceptance Criteria
- [x] `@KatanaApp` is applicable to `@Composable` functions.
- [x] KSP generates a functional wrapper that provides the DI component.
- [x] Sample app uses the new pattern without manual component management.
- [x] All integration tests pass.
