# Implementation Plan: Core DI Library

## Phase 1: Project Setup & Core Annotations
- [x] Task: Project Scaffolding
    - [x] Initialize KMP project structure with `core` and `processor` modules.
    - [x] Configure Gradle for Kotlin 2.3.20+ and KSP.
- [x] Task: Define Core Annotations
    - [x] Create `@KatanaApp`, `@Inject`, `@Module`, `@Provides`, and `@InstallIn` in `core` module.
    - [x] Write unit tests to verify annotation availability in all targets.
- [x] Task: Conductor - User Manual Verification 'Phase 1: Project Setup & Core Annotations' (Protocol in workflow.md)

## Phase 2: Basic KSP Processor
- [x] Task: Implement Annotation Discovery
    - [x] Create a basic `SymbolProcessor` in the `processor` module.
    - [x] Implement discovery logic for `@Module` and `@Inject`.
- [x] Task: Simple Component Generation
    - [x] Generate a basic Kotlin class that acts as a dependency provider for a single module.
    - [x] Verify generated code compiles across all targets.
- [x] Task: Conductor - User Manual Verification 'Phase 2: Basic KSP Processor' (Protocol in workflow.md)

## Phase 3: Graph Validation & Error Handling
- [x] Task: Basic Graph Validation
    - [x] Implement a check for missing dependencies in the KSP processor.
    - [x] Ensure the build fails when a dependency is not provided.
- [x] Task: Error Message Implementation
    - [x] Create friendly, explanatory error messages for DI failures.
    - [x] Write integration tests to verify error reporting.
- [x] Task: Conductor - User Manual Verification 'Phase 3: Graph Validation & Error Handling' (Protocol in workflow.md)
