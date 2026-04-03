# Implementation Plan: KMP ViewModel Support

## Phase 1: Core ViewModel Concepts
- [x] Task: Introduce `@KatanaViewModel` annotation to target the standard CMP `androidx.lifecycle.ViewModel` in `commonMain`.
- [x] Task: Implement KSP support for discovering `@KatanaViewModel` classes and verifying constructor injection (`@Inject`).
- [x] Task: Generate `ViewModelProvider.Factory` implementations that wire into the generated DI graph.
- [x] Task: Conductor - User Manual Verification 'Phase 1: Core ViewModel Concepts' (Protocol in workflow.md)

## Phase 2: Integration & Scoping
- [x] Task: Create a `katanaViewModel()` composable extension that seamlessly retrieves the ViewModel using the standard `viewModel()` API and the generated factory.
- [x] Task: Add integration tests ensuring `viewModelScope` and dependency resolution work correctly across Android and iOS targets.
- [x] Task: Conductor - User Manual Verification 'Phase 2: Integration & Scoping' (Protocol in workflow.md)
