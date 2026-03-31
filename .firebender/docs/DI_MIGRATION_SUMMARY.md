# COPS DI Framework Migration Summary

## Overview
The project is migrating from a custom in-house DI framework (`shared/di/*`) to **Katana**, a Hilt-inspired KSP-based dependency injection framework for Kotlin Multiplatform.

**Status**: In-progress migration with mixed codebases (old and new annotations coexisting).

---

## Current DI Framework Usage

### 1. Old Framework (Being Removed)

**Modules being deleted from git staging:**
- `shared/di/annotations/` - Old annotation definitions
- `shared/di/compiler/` - Old KSP processor
- `shared/di/runtime/` - Old runtime utilities
- `shared/di/testing/` - Old testing utilities

**Old annotation locations** (before deletion):
```
shared/di/annotations/src/commonMain/kotlin/dev/rururu/cops/shared/di/annotations/Annotations.kt
```

**Key old annotations that will be removed:**
- `@Component(scope)` - Defines DI component for a scope
- `@Module` - Marks a module class
- `@Provides` - Marks provider functions
- `@Binds` - Marks binding functions
- `@Inject` - Marks injectable constructors/classes
- `@ContributesBinding(scope)` - Contributes binding to a scope
- `@ContributesIntoSet(scope)` - Contributes into a set in a scope
- `@Assisted`, `@AssistedFactory` - For assisted injection
- `@Qualifier`, `@Named` - For qualifying dependencies
- `@GraphRoot` - Marks root graph component
- Scopes: `AppRootScope`, `ActivityContext`, `ApplicationContext`

**Old compiler components** (`shared/di/compiler/`):
- `DiSymbolProcessorProvider` - Entry point for KSP processor
- `StaticGraphCodeGenerator` - Code generation logic
- `GraphResolver` - Dependency resolution
- `GraphValidator` - Graph validation
- `GraphIr` - Intermediate representation

**Old runtime components** (`shared/di/runtime/`):
- `ScopeRuntime` - Scope management
- `Scopes` - Predefined scopes
- `AssistedArgs` - Assisted injection support

---

## New Framework (Katana)

**Location**: `shared/katana/` (NEW - established Mar 30, 2026)

### Core Modules

#### 1. `shared/katana/core/`
**Build file**: `shared/katana/core/build.gradle.kts`
- Multiplatform: JVM, Android, iOS, JS, WASM
- Depends on: `androidx.lifecycle.viewmodelCompose`, `navigation3.ui`

**Key annotations** (`shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt`):
- `@KatanaApp` - Marks top-level composable as Katana entry point
- `@Inject` - Marks injectable constructors/methods/fields/classes
- `@Module` - Marks a Katana module
- `@Provides` - Marks provider functions in modules
- `@InstallIn(value: KClass<*>)` - Specifies component(s) for module
- `@KatanaViewModel` - Marks ViewModel for injection & lifecycle
- `@Screen(navKey, viewModel)` - Marks composable for scoped injection (Navigation 3)

**Key runtime APIs** (`shared/katana/core/src/commonMain/kotlin/katana/`):

`HiltContext.kt`:
- `interface KatanaComponent` - Base interface for generated DI components
  - `fun <T : Any> inject(clazz: KClass<T>): T` - Get dependency by type
  - `@Composable fun Provide(content: @Composable () -> Unit)` - Provide to Compose tree
- `interface SingletonComponent : KatanaComponent` - Standard singleton-scoped component
- `val LocalKatanaComponent: CompositionLocal<KatanaComponent>` - Compose integration
- `@Composable fun katanaInject<T>(): T` - Inject dependency in Composable

`HiltViewModel.kt`:
- `object KatanaCreationExtras` - Keys for Katana-specific CreationExtras
- `interface ViewModelFactoryProvider` - Generated interface for ViewModel factories
- `@Composable fun katanaViewModel<T : ViewModel>(...): T` - Get ViewModel by type/key

#### 2. `shared/katana/compiler/`
**Build file**: `shared/katana/compiler/build.gradle.kts`
- JVM plugin, KSP dependencies
- Depends on: `projects.shared.katana.core`, `ksp`, `ksp-api`, `kotlin-compile-testing`

**Key processor** (`shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt`):
- Class: `KatanaProcessor(codeGenerator, logger, options) : SymbolProcessor`
- Processes annotations:
  - `katana.Module` → Collects modules
  - `katana.Inject` → Collects injectable classes
  - `katana.KatanaViewModel` → Collects ViewModels
  - `katana.Screen` → Collects @Screen annotated composables
  - `katana.KatanaApp` → Identifies entry points
- Validates DI graphs
- Generates component implementation code
- Handles aggregated metadata from multiplatform builds

---

## Generated Files

### Location Pattern
KSP output directory: `build/generated/ksp/metadata/commonMain/kotlin/`

### Current Generated Files in Source Tree

#### composeApp
**File**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/AppGraph.kt`
- Interface: `AppGraph` - Root DI component for app
  - Properties: `hostConfigProvider`, `destinationEntryProvider`, `navigatorFactory`
- Class: `AppGraphImpl` - Generated implementation
- Object: `GeneratedAppGraph` - Factory with `create()` method
- Contributing class: `DefaultStartRouteProvider` with `@ContributesBinding(AppRootScope::class)`

**File**: `composeApp/src/androidMain/kotlin/dev/rururu/cops/ActivityGraph.kt`
- Interface: `ActivityGraph` - Activity-scoped DI component
  - Properties: `appGraph`, `@ActivityContext activityContext`
- Class: `ActivityGraphImpl` - Implementation
- Object: `GeneratedActivityGraph` - Factory calling `GeneratedAppGraph.create()`

**File**: `composeApp/src/androidMain/kotlin/dev/rururu/cops/AndroidContextProviders.kt`
- Object: `AndroidContextProviders`
  - `@ApplicationContext appContext: Context` - Qualifier field
  - `@ApplicationContext fun applicationContext(): Context` - Provider
  - `fun init(context: Context)` - Initialization

#### feature/auth/ui & androidApp
**File**: `androidApp/src/main/kotlin/dev/rururu/cops/GeneratedMainActivityInjector.kt`
- Extension: `fun MainActivity.injectFromGraph()`
- Creates `SupabaseClient` with configuration
- Sets `supabaseClient` property on activity

**File**: `composeApp/src/androidMain/kotlin/dev/rururu/cops/AndroidGraphBootstrap.kt`
- Object: `AndroidGraphBootstrap`
  - `fun init(activity: Activity)` - Initialization hook
  - Calls `AndroidContextProviders.init()`
  - Creates activity graph: `GeneratedActivityGraph.create(activity)`

---

## Module Configuration

### KSP Processor Wiring

**composeApp/build.gradle.kts** (Lines 72-76):
```kotlin
dependencies {
  add("kspCommonMainMetadata", projects.shared.katana.compiler)
  add("kspAndroid", projects.shared.katana.compiler)
  add("kspIosArm64", projects.shared.katana.compiler)
  add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

**feature/auth/ui/build.gradle.kts** (Lines 81-85):
```kotlin
dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    add("kspIosArm64", projects.shared.katana.compiler)
    add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

### Build Configuration

**composeApp/build.gradle.kts** (Line 46):
```kotlin
kotlin.srcDir(layout.buildDirectory.dir("generated/ksp/metadata/commonMain/kotlin"))
```

**feature/auth/ui/build.gradle.kts** (Line 38):
```kotlin
kotlin.srcDir(layout.buildDirectory.dir("generated/ksp/metadata/commonMain/kotlin"))
```

---

## Active Usage in Feature Modules

### feature/auth/impl

**File**: `feature/auth/impl/src/commonMain/kotlin/dev/rururu/cops/feature/auth/impl/SupabaseModule.kt`
- Uses **old annotations** (being removed):
  - `@Module` - `dev.rururu.cops.shared.di.annotations.Module`
  - `@Provides` - `dev.rururu.cops.shared.di.annotations.Provides`
- Provides: `SupabaseClient`

**Build file** (`feature/auth/impl/build.gradle.kts`):
- Dependencies on `projects.shared.katana.core`
- No KSP processor wiring yet (should be added)

### feature/auth/ui

**File**: `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt`
- Uses **old annotations**:
  - `@ContributesIntoSet(AppRootScope::class)`
  - `@Inject` - `dev.rururu.cops.shared.di.annotations.Inject`
- Class: `AuthDestinationEntryContributor(supabaseClient)`
  - Implements `DestinationEntryContributor`
  - Contributes to `AppRootScope`
- Object: `AuthRouteSerializerContributor`
  - Implements `NavKeySerializerContributor`

**File**: `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthViewModel.kt`
- Uses **old annotation**: `@Inject`
- Class: `AuthViewModel @Inject constructor(supabaseClient)`

**Build file** (`feature/auth/ui/build.gradle.kts`):
- KSP processor configured for all targets
- Dependencies on `projects.shared.katana.core`
- Has roborazzi screenshot testing configured

### androidApp

**File**: `androidApp/src/main/kotlin/dev/rururu/cops/MainActivity.kt`
- Calls `AndroidGraphBootstrap.init(this)` - Katana bootstrap
- Calls `injectFromGraph()` - Injects from generated graph
- Uses injected `supabaseClient`

**Build file** (`androidApp/build.gradle.kts`):
- No explicit KSP configuration
- Depends on `projects.composeApp` and `projects.feature.auth.impl`

---

## Migration Touchpoints

### 1. **Annotation Imports** (Most Critical)
Currently using old imports that will break:
```kotlin
// OLD (being deleted)
import dev.rururu.cops.shared.di.annotations.Module
import dev.rururu.cops.shared.di.annotations.Provides
import dev.rururu.cops.shared.di.annotations.Inject
import dev.rururu.cops.shared.di.annotations.ContributesIntoSet
import dev.rururu.cops.shared.di.runtime.AppRootScope

// NEW (Katana)
import katana.Module
import katana.Provides
import katana.Inject
// (Note: @ContributesIntoSet and AppRootScope may need new equivalents)
```

**Files requiring migration:**
- `feature/auth/impl/src/commonMain/kotlin/dev/rururu/cops/feature/auth/impl/SupabaseModule.kt`
- `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt`
- `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthViewModel.kt`

### 2. **Scope Definitions**
Old framework used custom scope markers like `AppRootScope`, `ActivityContext`, `ApplicationContext`:
```kotlin
// OLD
dev.rururu.cops.shared.di.runtime.AppRootScope
dev.rururu.cops.shared.di.annotations.ActivityContext
dev.rururu.cops.shared.di.annotations.ApplicationContext

// NEW (Katana pattern)
// Need to define scope interfaces in app code
interface AppRootScope : SingletonComponent
```

**Affected files:**
- `composeApp/src/commonMain/kotlin/dev/rururu/cops/AppGraph.kt`
- `composeApp/src/androidMain/kotlin/dev/rururu/cops/ActivityGraph.kt`
- `composeApp/src/androidMain/kotlin/dev/rururu/cops/AndroidContextProviders.kt`

### 3. **Feature Module Integration** (feature/auth/impl)
Currently not wired to KSP processor - needs configuration:
- Should add KSP processor dependencies in `feature/auth/impl/build.gradle.kts`
- Module contributions not yet integrated with Katana processor

### 4. **Generated Files**
Currently exist in source tree (should move to build output):
- `AppGraph.kt` - Root component
- `ActivityGraph.kt` - Activity-scoped component
- `AndroidContextProviders.kt` - Context providers
- `AndroidGraphBootstrap.kt` - Bootstrap logic
- `GeneratedMainActivityInjector.kt` - Main activity injection
- `GeneratedActivityGraph` factory (in ActivityGraph.kt)
- `GeneratedAppGraph` factory (in AppGraph.kt)

These should be **fully generated by Katana processor** once migration is complete.

### 5. **Navigation & Scoping**
New Katana API pattern:
- Uses `@Screen(navKey, viewModel)` for composable screens
- Uses `katanaViewModel()` for ViewModel retrieval
- Uses `LocalKatanaComponent` for Compose tree integration

**Current hybrid approach:**
- Old: `@ContributesIntoSet(AppRootScope::class)` on navigation contributors
- New: Katana processor should handle `@Screen` annotations

### 6. **Dependency Versions** (gradle/libs.versions.toml)
Current versions indicate Katana not yet in version catalog:
- KSP: `2.3.6` ✅ (already present, used by composeApp & feature/auth/ui)
- No explicit Katana dependencies listed (directly referenced as `projects.shared.katana.*`)

**Future consideration**: May want to version-catalog Katana for consistency.

---

## Git Status Summary

### Modified Files:
- ✅ `settings.gradle.kts` - Updated includes for Katana modules
- ✅ `gradle/libs.versions.toml` - KSP versions updated
- ✅ `androidApp/build.gradle.kts` - Dependencies updated
- ✅ `composeApp/build.gradle.kts` - KSP processor added
- ✅ `feature/auth/impl/build.gradle.kts` - KSP processor added (partial)
- ✅ `feature/auth/ui/build.gradle.kts` - KSP processor added
- ✅ `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt` - Mixed annotations
- ✅ `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthScreen.kt` - Updated
- ✅ `androidApp/src/main/kotlin/dev/rururu/cops/MainActivity.kt` - Using Katana bootstrap

### Deleted Files (Staged):
- ❌ `shared/di/annotations/build.gradle.kts`
- ❌ `shared/di/annotations/src/commonMain/kotlin/dev/rururu/cops/shared/di/annotations/Annotations.kt`
- ❌ `shared/di/compiler/build.gradle.kts`
- ❌ `shared/di/compiler/src/main/kotlin/dev/rururu/cops/shared/di/compiler/...` (5 files)
- ❌ `shared/di/compiler/src/test/kotlin/...` (2 test files)
- ❌ `shared/di/compiler/src/main/resources/META-INF/services/...`
- ❌ `shared/di/runtime/build.gradle.kts`
- ❌ `shared/di/runtime/src/commonMain/kotlin/dev/rururu/cops/shared/di/runtime/...` (3 files)
- ❌ `shared/di/runtime/src/commonTest/kotlin/...` (1 test file)
- ❌ `shared/di/testing/build.gradle.kts`
- ❌ `shared/di/testing/src/commonMain/kotlin/dev/rururu/cops/shared/di/testing/Testing.kt`

### New/Untracked Files:
- 🆕 `androidApp/src/main/kotlin/dev/rururu/cops/GeneratedMainActivityInjector.kt` - Generated injector
- 🆕 `composeApp/src/androidMain/kotlin/` - Android-specific generated files

---

## Key Symbols Reference

### Annotations (Katana - New)
| Symbol | Module | File | Purpose |
|--------|--------|------|---------|
| `@KatanaApp` | katana-core | `Annotations.kt:11` | Entry point marker |
| `@Inject` | katana-core | `Annotations.kt:25` | Dependency marker |
| `@Module` | katana-core | `Annotations.kt:33` | Module marker |
| `@Provides` | katana-core | `Annotations.kt:41` | Provider marker |
| `@InstallIn` | katana-core | `Annotations.kt:49` | Component scope |
| `@KatanaViewModel` | katana-core | `Annotations.kt:57` | ViewModel marker |
| `@Screen` | katana-core | `Annotations.kt:65` | Screen marker |

### Runtime APIs (Katana - New)
| Symbol | Module | File | Type |
|--------|--------|------|------|
| `KatanaComponent` | katana-core | `HiltContext.kt:13` | Interface |
| `SingletonComponent` | katana-core | `HiltContext.kt:33` | Interface |
| `LocalKatanaComponent` | katana-core | `HiltContext.kt:38` | CompositionLocal |
| `katanaInject<T>()` | katana-core | `HiltContext.kt:46` | @Composable fun |
| `ViewModelFactoryProvider` | katana-core | `HiltViewModel.kt:21` | Interface |
| `katanaViewModel<T>()` | katana-core | `HiltViewModel.kt:33,62` | @Composable fun |
| `KatanaCreationExtras` | katana-core | `HiltViewModel.kt:14` | Object |

### Processor (Katana)
| Symbol | Module | File | Purpose |
|--------|--------|------|---------|
| `KatanaProcessor` | katana-compiler | `KatanaProcessor.kt:9` | Main processor |
| `ScreenInfo` | katana-compiler | `KatanaProcessor.kt:15` | Data class |

### Generated Components (App Code)
| Symbol | Module | File | Purpose |
|--------|--------|------|---------|
| `AppGraph` | composeApp | `AppGraph.kt:15` | Root component interface |
| `AppGraphImpl` | composeApp | `AppGraph.kt:21` | Component implementation |
| `GeneratedAppGraph` | composeApp | `AppGraph.kt:27` | Component factory |
| `ActivityGraph` | composeApp | `ActivityGraph.kt:6` | Activity scope interface |
| `ActivityGraphImpl` | composeApp | `ActivityGraph.kt:11` | Activity implementation |
| `GeneratedActivityGraph` | composeApp | `ActivityGraph.kt:16` | Activity factory |
| `AndroidContextProviders` | composeApp | `AndroidContextProviders.kt:6` | Context provider |
| `AndroidGraphBootstrap` | composeApp | `AndroidGraphBootstrap.kt:4` | Bootstrap object |
| `MainActivity.injectFromGraph()` | androidApp | `GeneratedMainActivityInjector.kt:6` | Injection extension |

---

## Next Steps for Complete Migration

1. **Update annotation imports** in feature modules (feature/auth/impl, feature/auth/ui)
2. **Define Katana scope interfaces** (AppRootScope, ActivityScope, etc.)
3. **Add KSP processor to feature/auth/impl** module
4. **Replace @ContributesIntoSet patterns** with Katana equivalents (possibly @InstallIn)
5. **Move generated files** from source tree to build output with proper processor configuration
6. **Remove old DI framework** after all code is updated
7. **Update shared/navigation modules** if they use old DI patterns
8. **Add Katana version catalog entries** (optional but recommended)

---

## References

- **Katana README**: `shared/katana/README.md`
- **Katana AGENTS Guide**: `shared/katana/AGENTS.md`
- **Old DI Compiler**: Deleted but was at `shared/di/compiler/src/main/kotlin/dev/rururu/cops/shared/di/compiler/`
- **Old DI Annotations**: Deleted but was at `shared/di/annotations/src/commonMain/kotlin/dev/rururu/cops/shared/di/annotations/`
