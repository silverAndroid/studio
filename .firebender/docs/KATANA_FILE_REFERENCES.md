# Katana DI – File References & Navigation

Quick guide to key files in the Katana framework for setup, integration, and troubleshooting.

---

## Documentation Files

| File | Purpose | Key Sections |
|------|---------|--------------|
| `shared/katana/README.md` | Overview, modules, quick start | What it provides, modules, quick start |
| `shared/katana/AGENTS.md` | Rules for AI agents working with Katana | Project map, where to change what, guardrails |
| `shared/katana/docs/getting-started.md` | Step-by-step setup for new projects | Prerequisites, add dependencies, define dependencies, create ViewModel, register screens, build |
| `shared/katana/docs/developer-guide.md` | Day-to-day usage and patterns | Annotation model, runtime APIs, screen/ViewModel mapping, validation, multi-module notes |
| `shared/katana/docs/architecture.md` | Internal design and code generation | High-level flow, components, validation rules, runtime model, design goals |
| `shared/katana/docs/agents.md` | Practical workflows for agents | Task types, validation checklist, documentation style, common pitfalls, fast reference |

---

## Core Framework Files

### Annotations & Runtime APIs

| File | Contains | Key APIs |
|------|----------|----------|
| `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt` | All annotation definitions | `@KatanaApp`, `@Inject`, `@Module`, `@Provides`, `@InstallIn`, `@KatanaViewModel`, `@Screen` |
| `shared/katana/core/src/commonMain/kotlin/katana/HiltContext.kt` | DI component & composition local | `KatanaComponent` interface, `SingletonComponent`, `LocalKatanaComponent`, `katanaInject<T>()` |
| `shared/katana/core/src/commonMain/kotlin/katana/HiltViewModel.kt` | ViewModel runtime APIs | `ViewModelFactoryProvider` interface, `KatanaCreationExtras`, `katanaViewModel<T>()` |

### KSP Processor

| File | Purpose | Key Functions |
|------|---------|----------------|
| `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` | Main KSP processor | `process()`, `validateGraph()`, `validateViewModels()`, `validateAndCollectScreens()`, `generateComponent()` |

---

## Build Configuration Files

| File | Purpose | Key Configuration |
|------|---------|-------------------|
| `shared/katana/core/build.gradle.kts` | Core module build | Multiplatform setup, Compose dependencies, lifecycle dependencies |
| `shared/katana/compiler/build.gradle.kts` | Compiler (KSP processor) build | KSP API, compile testing dependencies |
| `shared/katana/library/build.gradle.kts` | Example library module build | **Template for host projects** – KSP wiring for all platforms |
| `shared/katana/sample/build.gradle.kts` | Sample app build | Full example app setup with Compose, Navigation 3, all platform targets |
| `gradle/libs.versions.toml` | Dependency versions | Kotlin 2.3.20, KSP 2.3.6, Lifecycle 2.10.0, Navigation 1.0.0-alpha06 |

---

## Example Code Files

### Sample App Usage

| File | Example |
|------|---------|
| `shared/katana/sample/src/commonMain/kotlin/katana/sample/App.kt` | `@KatanaApp` annotation on entry composable |
| `shared/katana/sample/src/commonMain/kotlin/katana/sample/SampleData.kt` | `@Module`, `@Provides`, `@Inject` class examples |
| `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` | `@KatanaViewModel`, `@Screen`, `katanaInject()`, `katanaViewModel()` examples |
| `shared/katana/sample/src/commonMain/kotlin/katana/sample/SampleNavKey.kt` | Navigation key definitions |

### Library Module

| File | Example |
|------|---------|
| `shared/katana/library/src/commonMain/kotlin/katana/library/LibraryModule.kt` | Multi-module `@Module` with `@Provides` |

---

## How to Use This Reference

### Scenario: "I need to set up Katana in my project"

1. **Read**: `shared/katana/docs/getting-started.md`
2. **Follow template**: `shared/katana/library/build.gradle.kts` (copy KSP wiring)
3. **See full example**: `shared/katana/sample/build.gradle.kts` (complete app setup)
4. **Build**: `./gradlew build`

### Scenario: "I need to understand the annotation model"

1. **View annotations**: `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt` (definitions)
2. **See usage**: `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (examples)
3. **Read guide**: `shared/katana/docs/developer-guide.md` (detailed explanation)

### Scenario: "My build is failing with validation errors"

1. **Check error message** against `shared/katana/docs/developer-guide.md` (Common issues section)
2. **Review processor logic**: `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (validation methods)
3. **Check example**: `shared/katana/sample/` (verify you're following the pattern)

### Scenario: "I need to understand code generation"

1. **Read flow**: `shared/katana/docs/architecture.md` (high-level flow, components)
2. **Trace processor**: `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (lines 141–148: generation phase)
3. **See metadata**: `shared/katana/docs/architecture.md` (lines 30–35: multi-module aggregation)

### Scenario: "I'm integrating Katana into an existing project"

**Follow the integration guide in order:**
1. `KATANA_INTEGRATION_GUIDE.md` (this repo's root) – Overview & full details
2. `KATANA_HOST_EXAMPLE.md` (this repo's root) – Step-by-step integration with code examples
3. `shared/katana/docs/getting-started.md` – Official setup steps
4. `shared/katana/sample/` – Reference implementation

---

## Key File Locations for Quick Copy-Paste

### Build Configuration Template

**Copy from:** `shared/katana/library/build.gradle.kts` (lines 1–33)

Use this as the template for adding KSP to any module.

### ViewModel Example

**Copy from:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 36–41)

Template for creating a `@KatanaViewModel`:

```kotlin
@KatanaViewModel
class HomeViewModel @Inject constructor(
    private val libraryMessage: String
) : ViewModel() {
    fun getLibraryMessage() = libraryMessage
}
```

### Module/Providers Example

**Copy from:** `shared/katana/library/src/commonMain/kotlin/katana/library/LibraryModule.kt`

Template for creating a `@Module`:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
class LibraryModule {
    @Provides
    fun provideLibraryMessage(): String = "Hello from Library Module!"
}
```

### Screen Registration Example

**Copy from:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 51–73)

Template for registering screens:

```kotlin
@Screen(navKey = SampleNavKey.Home::class)
@Composable
fun Home(viewModel: HomeViewModel) {
    val message = katanaInject<String>()
    // ...
}
```

### App Entry Point Example

**Copy from:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/App.kt`

Template for app entry:

```kotlin
@KatanaApp
@Composable
fun App() {
}
```

---

## Validation Error Messages & Files to Check

| Error | File to Check | Line Range |
|-------|---------------|-----------|
| "Missing provider for Type" | `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` | 166–170 |
| "ViewModel must extend ViewModel" | `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` | 172–181 |
| "ViewModel must have @Inject constructor" | `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` | 183–189 |
| "Duplicate @Module" | `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` | 82–93 |
| "Naming collision" | `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` | 89–104 |
| "No KatanaComponent provided" | `shared/katana/core/src/commonMain/kotlin/katana/HiltContext.kt` | 38–40 |

---

## Generated Code Location

After building, generated code can be found at:

```
build/generated/ksp/{target}/kotlin/
```

Example structures:
- `build/generated/ksp/android/kotlin/katana/generated/KatanaComponent.kt`
- `build/generated/ksp/commonMainMetadata/resources/META-INF/katana/metadata.json`

---

## Gradle Commands for Testing & Verification

```bash
# Full build (triggers KSP)
./gradlew build

# Processor tests
./gradlew :shared:katana:compiler:test

# Core tests
./gradlew :shared:katana:core:test

# Sample build
./gradlew :shared:katana:sample:build
```

**Reference:** `shared/katana/AGENTS.md` (lines 33–38)

---

## Summary Table: What to Read When

| Goal | Start Here | Then Read | Code Examples |
|------|-----------|-----------|----------------|
| **Get started** | `README.md` | `docs/getting-started.md` | `sample/`, `library/` |
| **Integrate into project** | `docs/getting-started.md` | `docs/developer-guide.md` | Copy from `library/build.gradle.kts` |
| **Understand annotations** | `Annotations.kt` | `docs/developer-guide.md` | `sample/ValidViewModel.kt` |
| **Debug build errors** | `docs/developer-guide.md` | `KatanaProcessor.kt` | `sample/` |
| **Multi-module setup** | `docs/developer-guide.md` | `docs/architecture.md` | `library/` + `sample/` |
| **AI agent work** | `AGENTS.md` | `docs/agents.md` | Project map & where to change what |

---

## External References

### Gradle
- All KSP configurations: `gradle/libs.versions.toml` (lines 18–19)
- Version: Kotlin 2.3.20, KSP 2.3.6

### Dependencies
- Lifecycle: `androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0`
- Navigation: `androidx.navigation:navigation-ui:1.0.0-alpha06`
- Compose: `org.jetbrains.compose:compose-bom:1.10.3`

---

**Last Updated:** March 30, 2026
**Framework Status:** Experimental
**Project Location:** `/Users/ruru/Documents/dev/cops/shared/katana/`
