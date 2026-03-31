# Tech Stack: Katana

## Core Language & Tooling
- **Kotlin (2.3.20+):** The primary language for the multiplatform library, optimized for the latest compiler features.
- **Gradle (KMP):** The standard build system for Kotlin Multiplatform projects.
- **KSP (Kotlin Symbol Processing):** Used for compile-time code generation of the DI graph (Hilt parity).
- **Kotlin/Native:** Required for compiling and linking with iOS-specific frameworks.

## UI Frameworks
- **Compose Multiplatform:** The main UI toolkit for cross-platform development.
- **Jetpack Compose (Android):** Native Android UI integration.
- **SwiftUI (iOS):** Native iOS UI integration (via Compose-to-SwiftUI interop).

## Primary Libraries & Dependencies
- **Jetpack Lifecycle (CMP):** `androidx.lifecycle:lifecycle-viewmodel-compose` for common ViewModels.
- **Navigation 3:** Integrated support for type-safe multiplatform navigation.
- **SavedState Serialization:** Automatic `NavKey` and ViewModel state persistence integration.
- **Kotlinx.coroutines:** For asynchronous dependency resolution and state management.
- **Kotlinx.serialization:** For potential state persistence and restoration in ViewModels.

## Testing & Verification
- **Kotlin.test:** Cross-platform testing foundation.
- **Turbine:** For testing Coroutine Flows (ViewModels).
- **MockK:** For mocking dependencies in unit tests (where applicable in KMP).
