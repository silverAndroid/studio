# Specification: KMP ViewModel Support

## Objective
Enable seamless dependency injection into Jetpack ViewModels within Kotlin Multiplatform (KMP) and Compose Multiplatform (CMP) projects, maintaining Hilt-like ergonomics.

## Scope
- **@KatanaViewModel Annotation**: Define a multiplatform annotation to mark `androidx.lifecycle.ViewModel` subclasses for injection.
- **Constructor Injection**: Support `@Inject` on ViewModel constructors, including standard dependency resolution.
- **Factory Generation**: Automatically generate `ViewModelProvider.Factory` implementations that bridge the Katana component with the Jetpack ViewModel system.
- **Compose Integration**: Provide a `katanaViewModel()` composable extension for easy ViewModel retrieval in UI code.
- **Multiplatform Compatibility**: Ensure ViewModels and their injection logic work across Android and iOS.

## Acceptance Criteria
- [x] `@KatanaViewModel` annotation is defined in `commonMain`.
- [x] KSP processor identifies `@KatanaViewModel` classes and validates constructor injection.
- [x] `ViewModelProvider.Factory` is generated for each `@KatanaViewModel`.
- [x] `katanaViewModel()` extension is available for Compose Multiplatform.
- [x] Integration tests verify ViewModel scoping and dependency resolution on Android and iOS.
