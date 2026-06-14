# Specification: Navigation 3 Integration & @Screen

## Objective
Seamlessly integrate Katana with Navigation 3 by providing a declarative way to associate Compose screens with ViewModels and automatically generating the necessary navigation boilerplate.

## Scope
- **@Screen Annotation**: Define a multiplatform annotation to mark Compose functions or classes as navigation destinations.
- **ViewModel Association**: Implement KSP logic to automatically link screens to their corresponding `@KatanaViewModel` based on naming conventions, package structure, or explicit parameters.
- **Ambiguity Detection**: Ensure the compiler fails with clear errors if a screen cannot be uniquely associated with a ViewModel.
- **Boilerplate Generation**:
    - Generate `EntryProvider` configurations for Navigation 3 to automate screen registration.
    - Generate helper extensions to simplify the setup of `NavDisplay`.
- **Type-safe Arguments**: (Future) Provide a mechanism for ViewModels to access type-safe arguments directly from the associated `NavKey`.

## Acceptance Criteria
- [x] `@Screen` annotation is defined and accepts a `NavKey`.
- [x] KSP processor identifies screens and validates their associated ViewModels.
- [x] Compiler fails if multiple ViewModels are eligible for a single screen without explicit disambiguation.
- [~] `EntryProvider` is generated automatically, allowing screens to be displayed with injected ViewModels.
- [~] `SavedStateConfiguration` is generated to handle `NavKey` serialization.
- [ ] ViewModels can access `NavKey` data in a type-safe manner.
- [ ] Integration is verified in the sample application across supported platforms.
