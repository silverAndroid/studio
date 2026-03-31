# Initial Concept
I want to port Hilt to support Kotlin & Compose Multiplatform

---

# Product Definition: Katana (Hilt for Kotlin & Compose Multiplatform)

## Vision
The goal is to port the powerful and familiar Hilt Dependency Injection (DI) system to support Kotlin Multiplatform (KMP) and Compose Multiplatform. This project aims to bring the @Inject/@Provides/Scopes/Modules paradigm to a broader audience while ensuring deep integration with modern multiplatform navigation and state management.

## Target Platforms
- Android
- iOS
- Web (JS & Wasm)

## Core Objectives
1. **Hilt Parity:** Maintain the core Hilt API (@HiltAndroidApp, @Inject, @Provides, @Module, @InstallIn, etc.) as much as possible to ease migration and learning.
2. **KMP Optimization:** Leverage Kotlin-native paradigms and ensure efficient code generation via KSP, accounting for platform-specific quirks (e.g., JS/Wasm memory model, iOS GC).
3. **Compose First DX:** Prioritize an exceptional developer experience for injecting dependencies into Screen Composables and ViewModels.
4. **Seamless Navigation:** Native integration with Navigation 3 for robust, scoped dependency injection across screens.

## Key Features
- **KSP Code Generation:** Pure Kotlin-based compile-time DI without reflection.
- **Multi-Module Support:** Seamless dependency aggregation across Gradle modules using a metadata-driven discovery system.
- **Composable Entry Points:** Simplified `@KatanaApp` for Composable functions, automating component management.
- **Jetpack ViewModel Integration:** Deep integration with the official `androidx.lifecycle.ViewModel` for CMP, supporting `@KatanaViewModel` out of the box in `commonMain`.
- **Type-safe Navigation (@Screen):** Declarative navigation destination mapping using Navigation 3 `NavKey`s with automatic ViewModel injection.
- **Navigation 3 Integration:** Scoping dependencies to navigation destinations (Backstack-aware scopes).
- **Compose Multiplatform Injection:** Idiomatic, reified `katanaViewModel<T>()` and `katanaInject<T>()` extensions for seamless DI in screen Composables.

## Success Metrics
- Functional DI on Android, iOS, and Web.
- Zero-reflection runtime overhead.
- Simple, idiomatic API for Compose Multiplatform.
- Verified compatibility with Navigation 3.
