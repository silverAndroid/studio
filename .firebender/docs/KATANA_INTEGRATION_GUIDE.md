# Katana DI Integration Guide

## Overview

**Katana** is an experimental Hilt-inspired dependency injection (DI) toolkit for Kotlin Multiplatform (KMP) and Compose Multiplatform projects. It provides compile-time DI validation, KSP-based code generation, and Compose-first runtime APIs.

**Key Characteristics:**
- Hilt-style annotations: `@Inject`, `@Module`, `@Provides`, `@InstallIn`
- Compose-first APIs: `katanaInject()`, `katanaViewModel()`
- KSP-based code generation (no reflection at runtime)
- Multi-platform support: Android, iOS, JVM, JS, WASM
- Navigation 3 integration via `@Screen` annotation

---

## Module Structure

Located in `shared/katana/`:

| Module | Purpose | File Reference |
|--------|---------|-----------------|
| `katana-core` | Public annotations, runtime APIs, `KatanaComponent` interface | `shared/katana/core/build.gradle.kts` |
| `katana-processor` | KSP processor for validation and code generation | `shared/katana/compiler/build.gradle.kts` |
| `library` | Example KMP library module using Katana | `shared/katana/library/build.gradle.kts` |
| `sample` | Full Compose Multiplatform sample app demonstrating patterns | `shared/katana/sample/build.gradle.kts` |

---

## Quick Integration Steps

### 1. Add Dependencies to Your Module

Add `katana-core` to `commonMain` and wire KSP to the processor for each platform target.

**Minimal example** (follow pattern from `shared/katana/library/build.gradle.kts`):

```kotlin
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidLibrary)
}

kotlin {
    jvm()
    android { namespace = "your.package"; compileSdk = 36; minSdk = 24 }
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain {
            dependencies {
                implementation(projects.shared.katana.core)
            }
        }
    }
}

// KSP processor wiring for each platform
dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspJvm", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    add("kspIosArm64", projects.shared.katana.compiler)
    add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

**Reference:** `shared/katana/library/build.gradle.kts` (lines 1–33), `shared/katana/sample/build.gradle.kts` (lines 56–60)

### 2. Define Modules and Providers

Use `@Module` + `@InstallIn` + `@Provides` to declare provided dependencies.

**Example:**

```kotlin
@Module
@InstallIn(SingletonComponent::class)
class AppModule {
    @Provides
    fun provideBaseUrl(): String = "https://api.example.com"

    @Provides
    fun provideRepository(baseUrl: String): UserRepository =
        UserRepository(baseUrl)
}
```

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/SampleData.kt` (lines 8–21), `shared/katana/library/src/commonMain/kotlin/katana/library/LibraryModule.kt`

### 3. Declare Injectable Classes

Mark classes with `@Inject` on their constructors.

**Example:**

```kotlin
@Inject
class UserRepository @Inject constructor(
    private val baseUrl: String
)
```

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/SampleData.kt` (lines 18–21)

### 4. Create ViewModels with @KatanaViewModel

ViewModels must extend `androidx.lifecycle.ViewModel` and have an `@Inject` constructor.

**Example:**

```kotlin
@KatanaViewModel
class HomeViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val message: String
) : ViewModel() {
    fun getLibraryMessage() = message
}
```

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 36–41)

### 5. Register Screens with @Screen

Bind composable screens to navigation keys, with optional explicit ViewModel assignment.

**Example:**

```kotlin
@Screen(navKey = AppNavKey.Home::class)
@Composable
fun Home(viewModel: HomeViewModel) {
    val injectedDep = katanaInject<String>()
    // ...
}

@Screen(navKey = AppNavKey.Details::class, viewModel = DetailsViewModel::class)
@Composable
fun DetailsScreen(viewModel: DetailsViewModel) {
    // ...
}
```

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 51–73)

### 6. Mark App Entry Point

Annotate your top-level composable with `@KatanaApp`. This triggers component generation.

**Example:**

```kotlin
@KatanaApp
@Composable
fun app() {
    // Katana runtime will be injected; component auto-wired
}
```

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/App.kt`

### 7. Build the Project

Run Gradle build to trigger KSP code generation:

```bash
./gradlew build
```

The KSP processor generates:
- Component implementation (from `@KatanaApp`)
- Metadata aggregation for multi-module support
- Navigation 3 wiring helpers

---

## Runtime APIs

### katanaInject<T>()

Resolve dependencies from the current `KatanaComponent` (must be in Compose tree).

```kotlin
@Composable
fun MyScreen() {
    val message: String = katanaInject()
    Text(text = message)
}
```

**Reference:** `shared/katana/core/src/commonMain/kotlin/katana/HiltContext.kt` (lines 45–51)

### katanaViewModel<T>()

Retrieve a ViewModel of type `T` from the component. Optional `navKey` parameter passes data to screen-bound ViewModels.

```kotlin
@Composable
fun MyScreen() {
    val viewModel = katanaViewModel<HomeViewModel>()
    // or with navigation key:
    val detailsVm = katanaViewModel<DetailsViewModel>(navKey = Details(id = 42))
}
```

**Reference:** `shared/katana/core/src/commonMain/kotlin/katana/HiltViewModel.kt` (lines 32–68)

---

## Annotations Reference

| Annotation | Target | Purpose |
|-----------|--------|---------|
| `@Inject` | Constructor, class | Mark injectable constructors or classes |
| `@Module` | Class | Container for `@Provides` methods |
| `@Provides` | Function (in `@Module`) | Declare a provided dependency |
| `@InstallIn` | Class (on `@Module`) | Specify target component (e.g., `SingletonComponent`) |
| `@KatanaViewModel` | Class | Mark ViewModel for DI; must extend `androidx.lifecycle.ViewModel` |
| `@Screen` | Function/class | Bind composable to navigation key + optional ViewModel |
| `@KatanaApp` | Function | Mark top-level composable as Katana entry point |

**Reference:** `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt`

---

## Code Generation Workflow

### 1. KSP Scanning Phase
The processor (`katana-processor`) scans all annotated symbols:
- `@Module` classes and their `@Provides` functions
- `@Inject` constructors and class annotations
- `@KatanaViewModel` classes
- `@Screen` composables
- `@KatanaApp` entry points

**Reference:** `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (lines 25–63)

### 2. Validation Phase
Compile-time checks include:
- **ViewModel constraints**: Must extend `androidx.lifecycle.ViewModel` and have `@Inject` constructor
- **Dependency resolution**: All constructor parameters resolvable via `@Provides`, `@Inject`, or screen-bound ViewModels
- **No unresolved dependencies**: Missing providers → compile error
- **Duplicate detection**: Same-named `@Module` or `@Inject` classes across modules → error
- **Screen ambiguity**: Multiple matching ViewModels → error (require explicit `viewModel=` in `@Screen`)

**Reference:** `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (lines 166–193)

### 3. Generated Code Phase
Produces:
- `katana.generated.KatanaComponent`: Implements component interface + dependency factories
- Metadata files: `META-INF/katana/metadata.json` for multi-module aggregation
- Navigation 3 wiring helpers

**Reference:** `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (lines 141–148)

### 4. Multi-Module Aggregation
Metadata from dependent modules is collected and aggregated. Collisions are detected at compile-time.

**Reference:** `shared/katana/docs/architecture.md` (lines 30–35), `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (lines 72–106)

---

## Common Integration Patterns

### Pattern 1: Library Module with Providers

**Setup:**
1. Create a library module with KSP wiring (following `shared/katana/library/` structure)
2. Define `@Module` + `@Provides` for library-specific dependencies
3. Use `@InstallIn(SingletonComponent::class)` to make available app-wide

**Reference:** `shared/katana/library/src/commonMain/kotlin/katana/library/LibraryModule.kt`

### Pattern 2: Feature Module with ViewModels

**Setup:**
1. Add KSP dependencies to feature module
2. Define feature-specific `@KatanaViewModel` classes
3. Use `@Screen` to register feature composables
4. Reference from main app's `@KatanaApp`

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt`

### Pattern 3: Screen with NavKey Injection

**Setup:**
1. Define a `navKey: KClass<*>` (e.g., `SampleNavKey.Details`)
2. Add `@Screen(navKey = ..., viewModel = DetailsViewModel::class)`
3. ViewModel receives the navKey as constructor parameter
4. Call `katanaViewModel<DetailsViewModel>(navKey = Details(id = 42))`

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 43–48, 64–73)

---

## Screen-ViewModel Resolution Rules

When using `@Screen(navKey = ..., viewModel = ?)`:

1. **If `viewModel` is explicitly set**: Use that class
2. **If not set, try `<ScreenName>ViewModel`**: E.g., `Home` → `HomeViewModel`
3. **If not found, search package-local `@KatanaViewModel` candidates**
4. **If multiple candidates or none found**: Build fails with error

**To avoid ambiguity**: Always set `viewModel = YourViewModel::class` explicitly.

**Reference:** `shared/katana/docs/developer-guide.md` (lines 20–27)

---

## Dependency Validation

The processor validates that constructor parameters for `@KatanaViewModel` and `@Inject` classes are provided by:
- A `@Provides` function in a `@Module`
- An `@Inject`-annotated class
- The matching `navKey` (for screen-bound ViewModels only)

**Common issues:**

| Issue | Solution |
|-------|----------|
| "Missing provider for Type" | Add `@Provides` in a `@Module` or `@Inject` constructor to the class |
| "Screen ambiguity" | Set `viewModel = YourViewModel::class` in `@Screen` annotation |
| "Component not found in composition" | Ensure app is wrapped in `@KatanaApp` and component is provided |
| "Duplicate @Module / @Inject names" | Rename classes to avoid simple-name collisions across modules |

**Reference:** `shared/katana/docs/developer-guide.md` (lines 40–56)

---

## Multi-Module Best Practices

### Naming Conventions
- Avoid duplicate simple names for `@Module` classes across modules (e.g., two `AppModule` classes)
- Avoid duplicate simple names for `@Inject` classes across modules (breaks generated imports)

### Metadata Aggregation
- The processor writes metadata to `META-INF/katana/metadata.json` per module
- The main app module's processor aggregates metadata from dependencies
- Duplicates and collisions are detected and reported as compile errors

**Reference:** `shared/katana/docs/developer-guide.md` (lines 49–56), `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (lines 78–106)

---

## Building and Testing

### Gradle Commands

```bash
# Full build
./gradlew build

# Processor tests
./gradlew :shared:katana:compiler:test

# Core tests
./gradlew :shared:katana:core:test

# Sample build
./gradlew :shared:katana:sample:build
```

**Reference:** `shared/katana/AGENTS.md` (lines 33–38)

### Troubleshooting

1. **Processor not running**: Ensure KSP plugin and processor dependency are wired for all targets
2. **Symbol not found**: Check that module is in your project's settings.gradle.kts
3. **Generated code not visible**: Rebuild project; generated code is under `build/generated/ksp/`

---

## API Stability

**Current Status**: Katana is experimental; APIs and generation details may change.

See `shared/katana/README.md` (line 76) for latest notes.

---

## Documentation References

| Document | Purpose |
|----------|---------|
| `shared/katana/README.md` | High-level overview, module listing, quick start |
| `shared/katana/AGENTS.md` | Quick rules for AI agents working with Katana |
| `shared/katana/docs/getting-started.md` | Step-by-step integration for a new project |
| `shared/katana/docs/developer-guide.md` | Day-to-day usage patterns, annotation model, validation rules |
| `shared/katana/docs/architecture.md` | Internal design, component flow, runtime model |
| `shared/katana/docs/agents.md` | Practical workflows for agent-driven development |

---

## Example: Minimal Host Project Integration

To integrate Katana into an existing Kotlin Multiplatform project:

### 1. Update `build.gradle.kts` for your module:

```kotlin
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidLibrary)
}

kotlin {
    android { /* ... */ }
    iosArm64()
    iosSimulatorArm64()
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.katana.core)
        }
    }
}

dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    add("kspIosArm64", projects.shared.katana.compiler)
    add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

### 2. Define a module:

```kotlin
// In your package
@Module
@InstallIn(SingletonComponent::class)
class MyModule {
    @Provides
    fun provideMessage(): String = "Hello"
}
```

### 3. Create a ViewModel:

```kotlin
@KatanaViewModel
class MyViewModel @Inject constructor(
    private val message: String
) : ViewModel()
```

### 4. Register a screen:

```kotlin
@Screen(navKey = MyNavKey.Home::class)
@Composable
fun Home(viewModel: MyViewModel) {
    Text(katanaInject<String>())
}
```

### 5. Mark app entry:

```kotlin
@KatanaApp
@Composable
fun MyApp() { }
```

### 6. Build:

```bash
./gradlew build
```

Katana generates the component and all wiring automatically!

---

## Contact and Issues

For questions or issues, refer to:
- `shared/katana/AGENTS.md` (Agent quick rules)
- `shared/katana/docs/` (Full documentation)

---

**Last Updated:** March 30, 2026
**Framework Status:** Experimental
**Kotlin Version:** 2.3.20
**KSP Version:** 2.3.6
