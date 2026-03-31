# Implementation Plan: @KatanaApp Refactoring

## Phase 1: Core API Changes
- [x] Update `@KatanaApp` target to `AnnotationTarget.FUNCTION` in `katana-core`.
- [x] Add documentation explaining the new usage on `@Composable` functions.

## Phase 2: Processor Enhancements
- [x] Update `KatanaProcessor` to detect `@KatanaApp` on functions.
- [x] Implement validation to ensure `@KatanaApp` is only applied to `@Composable` functions.
- [x] Enforce single `@KatanaApp` usage per module/app.
- [x] Update `KatanaComponent.kt` generation to include a `Hilt_{OriginalName}` wrapper Composable.
    - The wrapper initializes `KatanaComponent` using `remember`.
    - It wraps the original function in the `hilt.kmp.KatanaApp` Composable.

## Phase 3: Sample Migration & Verification
- [x] Remove `SampleApp` class in `sample`.
- [x] Annotate `App()` Composable with `@KatanaApp`.
- [x] Update `App()` to remove manual `KatanaComponent` instantiation and `KatanaApp` wrapping.
- [x] Move all sample logic to `commonMain`.
- [x] Create `AppEntryPoint` in `commonMain` to call the generated wrapper.
- [x] Verify that the generated wrapper works correctly.
- [x] Run integration tests to ensure no regressions.
