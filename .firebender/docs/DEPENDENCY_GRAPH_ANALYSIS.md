# Dependency Graph & KSP Generation Analysis: SupabaseClient Unavailability in UI

## Executive Summary

The issue is that `SupabaseClient` from `feature/auth/impl` is **not available** in the `feature/auth/ui` subcomponent because Katana's dependency injection (DI) system generates independent subcomponents per module with isolated provider scopes. The UI module generates its own subcomponent (`KatanaSubcomponent_385bae82`) which doesn't have access to providers from the impl module's subcomponent (`KatanaSubcomponent_316220`), even though there's a compile-time dependency.

---

## Module Structure & Gradle Configuration

### Modules Involved

1. **`feature/auth/api`** - Interface/contracts only
   - No annotations, no KSP processing
   - Exports: `GoogleSignInService` interface

2. **`feature/auth/impl`** - Implementation with DI providers
   - ✅ KSP enabled (via `alias(libs.plugins.ksp)`)
   - KSP compiler configured for: `kspAndroid`, `kspCommonMainMetadata`, `kspIosArm64`, `kspIosSimulatorArm64`
   - **Exports via @Module + @Provides:**
     - `SupabaseClient` (from `SupabaseModule.provideSupabaseClient()`)
   - **Exports via @Inject:**
     - `GoogleSignInImpl` (internal, expects `Lazy<SupabaseClient>`)
   - **Generated Subcomponent:** `katana.generated.KatanaSubcomponent_316220`
   - **Module ID:** `"impl"` (hash code: `0x316220`)

3. **`feature/auth/ui`** - UI layer with screens and ViewModels
   - ✅ KSP enabled (via `alias(libs.plugins.ksp)`)
   - KSP compiler configured for: `kspAndroid`, `kspCommonMainMetadata`, `kspIosArm64`, `kspIosSimulatorArm64`
   - Compile-time dependency on both `feature.auth.api` and `feature.auth.impl`
   - **Exports via @Screen + @Composable:**
     - `AuthScreen` (function marked with `@Screen(navKey = AuthRoute::class)`)
   - **Exports via @KatanaViewModel + @Inject:**
     - `AuthViewModel` (expects `SupabaseClient` directly)
   - **Generated Subcomponent:** `katana.generated.KatanaSubcomponent_385bae82`
   - **Module ID:** `"ui"` (hash code: `0x385bae82`)

### Gradle Dependencies

```
feature/auth/ui
  ├── dependency: feature/auth/api (compile-time only)
  ├── dependency: feature/auth/impl (compile-time only)
  ├── implementation(libs.supabase.auth)
  └── ksp: shared.katana.compiler

feature/auth/impl
  ├── dependency: feature/auth/api
  ├── implementation(libs.supabase.auth)
  ├── implementation(libs.supabase.compose.auth)
  └── ksp: shared.katana.compiler

feature/auth/api
  └── (no dependencies on impl or ui)
```

---

## KSP Code Generation & Subcomponent Isolation

### How Katana Works (Simplified)

Katana's KSP processor (`katana.processor.KatanaProcessor`) operates in two phases:

#### Phase 1: Local Subcomponent Generation
Each module processes independently during its own KSP compilation:
- **Scans for:** `@Module`, `@Provides`, `@Inject`, `@KatanaViewModel`, `@Screen` annotations
- **Generates:** Feature-specific `KatanaSubcomponent_<hash>` class
- **Exports:** Provider keys (from @Provides) + @Inject class types + @KatanaViewModel types
- **Creates:** `katana/metadata.json` with module metadata

**For impl module:**
```kotlin
class KatanaSubcomponent_316220 : KatanaSubcomponent {
    override val sourceModuleId: String = "impl"

    private val supabaseModule = SupabaseModule

    private fun provideSupabaseClient(extras: CreationExtras): io.github.jan.supabase.SupabaseClient =
        supabaseModule.provideSupabaseClient()

    override fun canProvide(typeKey: String): Boolean =
        typeKey in EXPORTED_PROVIDER_KEYS  // "io.github.jan.supabase.SupabaseClient"

    override fun provide(typeKey: String, extras: CreationExtras): Any = when (typeKey) {
        "io.github.jan.supabase.SupabaseClient" -> provideSupabaseClient(extras)
        else -> error("Unknown provider key: $typeKey")
    }

    companion object {
        private val EXPORTED_PROVIDER_KEYS: Set<String> = setOf(
            "io.github.jan.supabase.SupabaseClient"
        )
    }
}
```

**Generated metadata.json (impl):**
```json
{
  "schemaVersion": 2,
  "subcomponents": [
    {
      "sourceModuleId": "impl",
      "sourceMetadata": "local",
      "subcomponentQualifiedName": "katana.generated.KatanaSubcomponent_316220",
      "exportedProviderKeys": ["io.github.jan.supabase.SupabaseClient"],
      "exportedViewModelKeys": [],
      "screens": [],
      "capabilities": {
        "providers": ["io.github.jan.supabase.SupabaseClient"],
        "viewModels": [],
        "screens": [],
        "navKeys": []
      }
    }
  ]
}
```

#### Phase 2: Dependency Validation (During @KatanaApp compilation)
When a `@KatanaApp` is found:
- **Aggregates:** All module metadata.json files (via classpath/file discovery)
- **Validates:** No duplicate provider keys, ViewModels, or screens
- **Generates:** Root `KatanaComponent` with all subcomponents
- **Validates:** All @Inject constructor dependencies can be satisfied

### The Problem: AuthViewModel Validation Failure

When the **impl** module's KSP processor runs:
1. ✅ It finds `SupabaseModule` with `@Provides fun provideSupabaseClient()`
2. ✅ It finds `GoogleSignInImpl` with `@Inject constructor(supabaseClient: Lazy<SupabaseClient>)`
3. ✅ Validation succeeds: `SupabaseClient` is provided locally
4. ✅ Generates `KatanaSubcomponent_316220` exporting `SupabaseClient`

When the **ui** module's KSP processor runs:
1. ✅ It finds `AuthScreen` with `@Screen(navKey = AuthRoute::class)`
2. ✅ It finds `AuthViewModel` with `@KatanaViewModel` and `@Inject constructor(supabaseClient: SupabaseClient)`
3. ❌ **Validation fails** with error:
   ```
   Type 'io.github.jan.supabase.SupabaseClient' is required by 'dev.rururu.cops.feature.auth.ui.AuthViewModel'
   but it is not provided by local @Module/@Inject bindings in this feature subcomponent.
   ```
4. The processor looks only at:
   - Local `@Module` providers in the same module (NONE in ui)
   - Local `@Inject` classes in the same module (ONLY AuthViewModel, which doesn't provide it)
   - Imported types from `@Screen` NavKey parameters

The ui module has a **compile-time dependency** on impl, but that doesn't automatically expose impl's DI providers to ui's validator.

---

## Annotation Usage in Source Code

### feature/auth/impl/src/commonMain/kotlin/dev/rururu/cops/feature/auth/impl/SupabaseModule.kt

```kotlin
@Module  // ← Marks this as a Katana module
object SupabaseModule {
    @Provides  // ← Marks method as a provider
    fun provideSupabaseClient(): SupabaseClient =
        createSupabaseClient(...)
}
```

**Effect:** KSP processor registers `SupabaseClient` as an exported provider key for impl module.

### feature/auth/impl/src/commonMain/kotlin/dev/rururu/cops/feature/auth/impl/GoogleSignInImpl.kt

```kotlin
internal expect class GoogleSignInImpl
@Inject  // ← Marks constructor as injectable
constructor(supabaseClient: Lazy<SupabaseClient>) : GoogleSignInService {
    override fun signIn()
}
```

**Effect:** KSP processor validates that `Lazy<SupabaseClient>` is available (✅ it is, via @Module).

### feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthViewModel.kt

```kotlin
@KatanaViewModel  // ← Marks as ViewModel for injection + lifecycle
class AuthViewModel @Inject constructor(
    private val supabaseClient: SupabaseClient  // ← Non-lazy, direct dependency
) : ViewModel() {
    fun onGoogleSignInClick() {
        viewModelScope.launch { supabaseClient.auth.signInWith(Google) }
    }
}
```

**Effect:** KSP processor in ui module validates that `SupabaseClient` is provided locally (❌ it's not).

### feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthScreen.kt

```kotlin
@Composable
@Screen(navKey = AuthRoute::class)  // ← Marks as Katana screen with navigation key
fun AuthScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = katanaViewModel()  // ← Uses injected ViewModel
) {
    AuthScreenContent(...)
}
```

**Effect:** KSP processor registers `AuthRoute` as a nav key for this screen.

---

## Gradle Source Directory Configuration

The UI module explicitly configures where KSP outputs should be sourced:

```kotlin
// feature/auth/ui/build.gradle.kts
sourceSets {
    commonMain {
        kotlin.srcDir(layout.buildDirectory.dir("generated/ksp/metadata/commonMain/kotlin"))
        dependencies {
            implementation(projects.feature.auth.impl)  // Compile-time dep
        }
    }
}

dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
}
```

**Expected flow:**
1. KSP processor generates `SupabaseClient` provider info somewhere
2. That gets consumed by ui module's validation/generation
3. ui module generates code that can access SupabaseClient

**Actual flow:**
- KSP runs independently per module
- ui module's processor doesn't see impl module's provider registrations
- Generated srcDir remains empty because ui doesn't have local providers

---

## Generated Subcomponent Details

### impl Module (KatanaSubcomponent_316220)

**Location:** `/feature/auth/impl/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaSubcomponent_316220.kt`

- **sourceModuleId:** `"impl"`
- **Exported Providers:** `["io.github.jan.supabase.SupabaseClient"]`
- **Exported ViewModels:** `[]`
- **Exported Screens:** `[]`

### ui Module (KatanaSubcomponent_385bae82)

**Location:** (compiled bytecode only at `/feature/auth/ui/build/classes/kotlin/android/main/katana/generated/KatanaSubcomponent_385bae82.class`)

- **sourceModuleId:** `"ui"`
- **Exported Providers:** `[]` (none declared in module)
- **Exported ViewModels:** `["dev.rururu.cops.feature.auth.ui.AuthViewModel"]`
- **Exported Screens:** `["dev.rururu.cops.feature.auth.ui.AuthScreen"]`

The ui subcomponent **cannot provide `SupabaseClient`** because it has no `@Module` or `@Inject` bindings for it.

---

## Metadata Discovery & Aggregation

When a `@KatanaApp` is found, the processor aggregates metadata via:

1. **Manual paths:** Via `katana.metadata.paths` gradle option
2. **Classpath resources:** Looks for `META-INF/katana/metadata.json` or `katana/metadata.json`
3. **Conventional file discovery:** Searches `build/generated/ksp/*/Main/resources/katana/metadata.json`

Current state:
- ✅ impl module generates `metadata.json` with SupabaseClient provider
- ❌ ui module doesn't generate `metadata.json` (no local providers)
- ❌ No `@KatanaApp` has been found yet to trigger aggregation

---

## Why SupabaseClient is Unavailable in UI

### Root Cause

Katana's architecture isolates dependency injection **per feature module**. Each module:
1. Processes annotations independently
2. Validates dependencies against **only local providers**
3. Generates a standalone subcomponent with only its own exports

The ui module's validator sees:
- ✅ `AuthViewModel` with `@Inject` constructor requiring `SupabaseClient`
- ❌ No local `@Module` or `@Inject` binding for `SupabaseClient`
- ❌ impl's providers are not accessible during validation (even with compile-time dep)

### Why Compile-Time Dependency Isn't Enough

Gradle compile-time dependencies (`implementation(projects.feature.auth.impl)`) only make:
- Classes available for import
- Package contents visible to code compilation

But **KSP processors run independently** for each module. The ui processor doesn't have access to impl processor's output (subcomponent metadata) until:
1. A `@KatanaApp` is found
2. That triggers a second phase that aggregates all metadata

Since neither impl nor ui has a `@KatanaApp`, they both stop after generating local subcomponents.

---

## Solutions & Next Steps

### Option 1: Move SupabaseClient Provider to Shared/Global Module
Create a `feature/auth/api` provider or shared katana module that both impl and ui depend on.

### Option 2: Add @Module to UI with @Provides Wrapper
The ui module could re-export SupabaseClient:
```kotlin
@Module
object UiSupabaseModule {
    @Provides
    fun provideSupabaseClient(impl: SupabaseClientProvider): SupabaseClient =
        impl.provide()
}
```
(But this requires impl to expose the client in a way that's accessible)

### Option 3: Use Lazy<SupabaseClient> in AuthViewModel
Match impl's pattern:
```kotlin
@Inject constructor(supabaseClient: Lazy<SupabaseClient>)
```
This defers resolution, but still requires the provider to be discoverable.

### Option 4: Create Root @KatanaApp in composeApp
If a `@KatanaApp` is added to the main compose app, it will:
1. Aggregate all module metadata
2. Generate a root component that knows about all subcomponents
3. Expose providers across modules (based on root configuration)

---

## Key Annotations Reference

| Annotation | Target | Effect |
|-----------|--------|--------|
| `@Module` | CLASS | Marks class as Katana module, finds @Provides within |
| `@Provides` | FUNCTION | Registers method return type as injectable provider |
| `@Inject` | CONSTRUCTOR | Marks constructor for injection, validates dependencies |
| `@KatanaViewModel` | CLASS | ViewModel with @Inject constructor for lifecycle management |
| `@Screen` | FUNCTION/CLASS | Composable screen with navigation key for routing |
| `@KatanaApp` | FUNCTION | Triggers full aggregation and root component generation |
| `@Qualifier` | ANNOTATION | Meta-annotation for custom DI qualifiers |
| `@ApplicationContext` | PARAMETER | Qualifier for Android app context |
| `@ActivityContext` | PARAMETER | Qualifier for Android activity context |

---

## Files Involved

### Source Files
- `feature/auth/api/src/commonMain/kotlin/dev/rururu/cops/feature/auth/api/GoogleSignInService.kt`
- `feature/auth/impl/src/commonMain/kotlin/dev/rururu/cops/feature/auth/impl/SupabaseModule.kt`
- `feature/auth/impl/src/commonMain/kotlin/dev/rururu/cops/feature/auth/impl/GoogleSignInImpl.kt`
- `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthViewModel.kt`
- `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthScreen.kt`

### Generated Files
- `feature/auth/impl/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaSubcomponent_316220.kt`
- `feature/auth/impl/build/generated/ksp/android/androidMain/resources/katana/metadata.json`
- `feature/auth/ui/build/classes/kotlin/android/main/katana/generated/KatanaSubcomponent_385bae82.class` (compiled only)

### Gradle Configuration
- `feature/auth/api/build.gradle.kts` (no KSP)
- `feature/auth/impl/build.gradle.kts` (KSP enabled)
- `feature/auth/ui/build.gradle.kts` (KSP enabled, srcDir configured)
- `shared/katana/core/build.gradle.kts` (annotations library)
- `shared/katana/compiler/build.gradle.kts` (KSP processor)

### Processor Logic
- `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt`
  - `process()` - Entry point, discovers annotations
  - `generateFeatureSubcomponent()` - Creates local subcomponent
  - `getAggregatedMetadata()` - Reads all module metadata
  - `generateRootComponent()` - Creates root component (on @KatanaApp)

---

## Summary Table

| Aspect | impl Module | ui Module |
|--------|------------|-----------|
| **Module ID** | `impl` | `ui` |
| **Subcomponent Hash** | `0x316220` | `0x385bae82` |
| **KSP Enabled** | ✅ Yes | ✅ Yes |
| **@Module Present** | ✅ Yes (SupabaseModule) | ❌ No |
| **Providers Exported** | SupabaseClient | (none) |
| **ViewModels Exported** | (none) | AuthViewModel |
| **@Inject Classes** | GoogleSignInImpl | AuthViewModel |
| **Screens Exported** | (none) | AuthScreen |
| **Dependency: io.github.jan.supabase.SupabaseClient** | ✅ Provided | ❌ Required but not available |
| **metadata.json Generated** | ✅ Yes | ❌ No (empty providers) |

---

**Generated:** 2025-03-31
**Katana Version:** (embedded in project)
**Compiler:** KSP (Kotlin Symbol Processing)
