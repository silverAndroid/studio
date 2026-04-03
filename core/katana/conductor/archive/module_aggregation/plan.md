# Implementation Plan: Module Aggregation

## Phase 1: Cross-Module Discovery
- [x] Task: Configure KSP processor to output dependency metadata files (e.g., JSON/proto) for `@Module` and `@Inject` classes in library modules.
- [x] Task: Implement KSP reading logic in the main app module to aggregate these metadata files.
- [x] Task: Conductor - User Manual Verification 'Phase 1: Cross-Module Discovery' (Protocol in workflow.md)

## Phase 2: Unified Graph Generation
- [x] Task: Generate unified `KatanaComponent` representing the full aggregated graph.
- [x] Task: Ensure `@InstallIn` properly routes module bindings across Gradle boundaries.
- [x] Task: Conductor - User Manual Verification 'Phase 2: Unified Graph Generation' (Protocol in workflow.md)

## Phase: Review Fixes
- [x] Task: Apply review suggestions 9160ea5
