# Katana Architecture

This page explains how Katana turns source annotations into runtime DI behavior.

## High-level flow

```mermaid
flowchart LR
  devCode[DeveloperCode]
  coreApi[KatanaCoreAnnotationsAndRuntime]
  compiler[KatanaCompilerKSP]
  metadata[MetadataAggregationMETA_INF]
  generated[GeneratedKatanaComponent]
  appRuntime[ComposeRuntimeAndNavigation3]

  devCode --> coreApi
  devCode --> compiler
  compiler --> metadata
  compiler --> generated
  generated --> appRuntime
  coreApi --> appRuntime
```

## Components

- `:katana:core`
  - Annotation definitions.
  - Compose runtime APIs (`katanaInject`, `katanaViewModel`).
  - `KatanaComponent` abstraction and composition local.

- `:katana:compiler`
  - KSP symbol scanning for annotations.
  - Graph validation and diagnostics.
  - Generated `katana.generated.KatanaComponent` code.
  - Metadata generation/aggregation for multi-module support.

- Generated code
  - Factory/provider methods.
  - Runtime `inject(clazz)` dispatch.
  - ViewModel factory dispatch.
  - Navigation 3 entry provider helpers.
  - `@KatanaApp` wrapper composable generation.

Only `:katana:core` and `:katana:compiler` are currently included in the root build. Check `settings.gradle.kts` before using task paths for any other Katana directories.

## Validation rules implemented by compiler

The compiler enforces:

- no unresolved dependencies in constructor graph.
- `@KatanaViewModel` inheritance and constructor constraints.
- screen-to-viewmodel resolution validity.
- duplicate/collision checks for multi-module metadata aggregation.

## Runtime model

1. Generated component is created.
2. It is provided into composition via `LocalKatanaComponent`.
3. Composables use `katanaInject<T>()` for dependencies.
4. ViewModels are created via generated factories through `katanaViewModel`.
5. Navigation entries can be mapped through generated entry provider helpers.

## Design goals

- Compile-time DI validation.
- No reflection-heavy runtime graph resolution.
- Multiplatform-friendly API surface.
- Compose-first developer experience.
