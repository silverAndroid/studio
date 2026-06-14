# Specification: Compose Injection API

## Objective
Provide a seamless and idiomatic developer experience for dependency injection within Compose Multiplatform (CMP) components. This track focuses on enabling the retrieval of ViewModels and other dependencies directly from Composable functions while maintaining proper scoping and lifecycle management.

## Scope
- **ViewModel Injection**: Implement a `katanaViewModel()` extension function for Compose that abstracts the complexity of retrieving a `ViewModel` from the `KatanaComponent`.
- **General Dependency Injection**: Create an `inject()` (or `katanaInject()`) extension function to allow resolving non-ViewModel dependencies directly within the Composable tree.
- **Scoping & Lifecycle**: Ensure injected dependencies are correctly scoped to the appropriate lifecycle (e.g., current Composable scope, Navigation backstack entry, or Singleton).
- **Retention**: Verify that ViewModels and other scoped dependencies are properly retained across recompositions.

## Acceptance Criteria
- [ ] `katanaViewModel()` is available in `commonMain` and can retrieve any `@KatanaViewModel`.
- [ ] `inject()` allows resolving dependencies provided by `@Module`s directly in Composables.
- [ ] ViewModels retrieved via `katanaViewModel()` are scoped to the nearest `ViewModelStoreOwner` (usually provided by Navigation 3).
- [ ] Dependencies are not re-initialized unnecessarily during recomposition.
- [ ] UI tests confirm that state is preserved in injected ViewModels after multiple recompositions.
- [ ] The API feels idiomatic to Compose (using `remember`, `CompositionLocal`, etc.).
