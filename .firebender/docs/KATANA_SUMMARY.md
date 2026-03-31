# Katana DI Framework – Integration Summary

## Overview

**Katana** is an experimental Hilt-inspired dependency injection (DI) toolkit for Kotlin Multiplatform (KMP) and Compose Multiplatform projects located in `shared/katana/`.

**Core Features:**
- ✅ Hilt-style annotations (`@Inject`, `@Module`, `@Provides`, `@InstallIn`, `@KatanaViewModel`, `@Screen`, `@KatanaApp`)
- ✅ KSP-based code generation (compile-time validation, no reflection)
- ✅ Compose-first runtime APIs (`katanaInject<T>()`, `katanaViewModel<T>()`)
- ✅ Multi-platform support (Android, iOS, JVM, JS, WASM)
- ✅ Multi-module aggregation with metadata (no explicit wiring needed)
- ✅ Navigation 3 integration

---

## Framework Modules

| Module | Role | Location |
|--------|------|----------|
| **katana-core** | Annotations + runtime APIs | `shared/katana/core/` |
| **katana-processor** | KSP processor, validation, code generation | `shared/katana/compiler/` |
| **library** | Example KMP library (template for integration) | `shared/katana/library/` |
| **sample** | Full Compose Multiplatform app example | `shared/katana/sample/` |

---

## Integration Checklist

To add Katana DI to a host project:

### 1. **Gradle Setup** (Copy from `shared/katana/library/build.gradle.kts`)
   - [ ] Add `alias(libs.plugins.ksp)` to plugins
   - [ ] Add `implementation(projects.shared.katana.core)` to `commonMain.dependencies`
   - [ ] Wire processor to all KSP targets (`kspCommonMainMetadata`, `kspAndroid`, `kspIos*`, etc.)

### 2. **Define Modules**
   - [ ] Create `@Module` + `@InstallIn(SingletonComponent::class)` class
   - [ ] Use `@Provides` to declare provided types
   - [ ] Example: `shared/katana/library/src/commonMain/kotlin/katana/library/LibraryModule.kt`

### 3. **Mark Classes**
   - [ ] Use `@Inject` on injectable classes/constructors
   - [ ] All constructor parameters must be provided (compile-time check)

### 4. **Create ViewModels**
   - [ ] Create `@KatanaViewModel` classes extending `androidx.lifecycle.ViewModel`
   - [ ] Add `@Inject` constructor with all dependencies
   - [ ] Example: `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 36–41)

### 5. **Register Screens**
   - [ ] Use `@Screen(navKey = ..., viewModel = ?)` on composables
   - [ ] Processor resolves ViewModel automatically or via explicit `viewModel=` parameter
   - [ ] Example: `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 51–73)

### 6. **Mark App Entry**
   - [ ] Add `@KatanaApp` to top-level composable
   - [ ] Triggers component generation + auto-provision to Compose tree
   - [ ] Example: `shared/katana/sample/src/commonMain/kotlin/katana/sample/App.kt`

### 7. **Use Runtime APIs**
   - [ ] Call `katanaInject<T>()` in composables to resolve dependencies
   - [ ] Call `katanaViewModel<T>()` to resolve ViewModels
   - [ ] Both work automatically (component provided by `@KatanaApp`)

### 8. **Build**
   - [ ] Run `./gradlew build` (triggers KSP code generation)
   - [ ] Fix any compile-time validation errors
   - [ ] Generated code in `build/generated/ksp/*/kotlin/`

---

## Annotation Reference

```kotlin
@Module                                    // Container for providers
@Provides                                  // Provider method (in @Module)
@Inject                                    // Mark injectable class/constructor
@InstallIn(SingletonComponent::class)      // Module target (scope)
@KatanaViewModel                           // Mark ViewModel for DI
@Screen(navKey = ..., viewModel = ?)       // Register screen + ViewModel
@KatanaApp                                 // Mark app entry point
```

**Reference:** `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt`

---

## Runtime APIs Reference

```kotlin
katanaInject<T>()                          // Resolve dependency T in @Composable
katanaViewModel<T>(navKey?)                // Resolve ViewModel T in @Composable
```

**Reference:**
- `shared/katana/core/src/commonMain/kotlin/katana/HiltContext.kt` (lines 45–51)
- `shared/katana/core/src/commonMain/kotlin/katana/HiltViewModel.kt` (lines 32–68)

---

## Code Generation Workflow

1. **KSP Scanning** → Finds all annotated symbols (`@Module`, `@Inject`, `@Screen`, `@KatanaApp`, etc.)
2. **Validation** → Checks dependencies, ViewModel constraints, duplicates, collisions
3. **Code Generation** → Generates `KatanaComponent` + factories + navigation helpers
4. **Metadata Aggregation** → Collects `META-INF/katana/metadata.json` for multi-module support
5. **Compile** → Generated code linked into app

**Reference:** `shared/katana/docs/architecture.md`

---

## Dependency Validation Rules

Processor enforces:
- ✅ Constructor parameters must be provided (via `@Provides`, `@Inject` class, or navKey)
- ✅ `@KatanaViewModel` must extend `androidx.lifecycle.ViewModel`
- ✅ `@KatanaViewModel` must have `@Inject` constructor
- ✅ No duplicate `@Module` or `@Inject` simple names across modules
- ✅ No unresolved dependencies (compile-time errors prevent runtime failures)

**Reference:** `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (lines 166–193)

---

## Multi-Module Setup

When using Katana across multiple feature modules:

1. Each feature module wires KSP to processor
2. Each feature defines `@Module` + `@InstallIn(SingletonComponent::class)` for its dependencies
3. Processor aggregates metadata across all modules
4. Main app (with `@KatanaApp`) automatically inherits all modules—**no explicit wiring needed**

**Example:**
- `feature-auth/` → defines `@Module` with `AuthService`
- `feature-user/` → defines `@Module` with `UserRepository`
- Main app → automatically gets both via metadata aggregation

**Reference:** `shared/katana/docs/developer-guide.md` (lines 49–56)

---

## Common Error Resolution

| Error | Solution |
|-------|----------|
| "No KatanaComponent provided" | Wrap app in `@KatanaApp` composable |
| "Missing provider for Type X" | Add `@Provides fun provideX(): X = ...` in a `@Module` or mark class `@Inject` |
| "Ambiguous ViewModel for Screen Home" | Set explicit `viewModel = HomeViewModel::class` in `@Screen` |
| "ViewModel must extend ViewModel" | Ensure ViewModel extends `androidx.lifecycle.ViewModel` |
| "ViewModel must have @Inject constructor" | Add `@Inject` to ViewModel's constructor |
| "Naming collision for @Module" | Rename module to avoid duplicate simple names across modules |

**Reference:** `shared/katana/docs/developer-guide.md` (lines 40–56)

---

## Documentation Map

| Document | Purpose | Location |
|----------|---------|----------|
| **README** | Overview + modules + quick start | `shared/katana/README.md` |
| **AGENTS.md** | AI agent rules (project map, guardrails) | `shared/katana/AGENTS.md` |
| **Getting Started** | Step-by-step setup guide | `shared/katana/docs/getting-started.md` |
| **Developer Guide** | Day-to-day usage + patterns + validation | `shared/katana/docs/developer-guide.md` |
| **Architecture** | Internal design + code generation flow | `shared/katana/docs/architecture.md` |
| **Agent Handbook** | Practical workflows for agent work | `shared/katana/docs/agents.md` |

---

## Quick Integration Example

**1. Build config** (`build.gradle.kts`):
```kotlin
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidLibrary)
}
dependencies {
    implementation(projects.shared.katana.core)
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    // ... other targets
}
```

**2. Module** (`DI.kt`):
```kotlin
@Module
@InstallIn(SingletonComponent::class)
class AppModule {
    @Provides
    fun provideString(): String = "Hello Katana"
}
```

**3. ViewModel** (`MyViewModel.kt`):
```kotlin
@KatanaViewModel
class MyViewModel @Inject constructor(
    private val message: String
) : ViewModel()
```

**4. Screen** (`Screens.kt`):
```kotlin
@Screen(navKey = NavKey.Home::class)
@Composable
fun Home(viewModel: MyViewModel) {
    Text(katanaInject<String>())
}
```

**5. App** (`App.kt`):
```kotlin
@KatanaApp
@Composable
fun App() { }
```

**6. Build**: `./gradlew build` ✅

---

## File References for Implementation

**Copy templates from:**
- **Gradle setup**: `shared/katana/library/build.gradle.kts`
- **Module + providers**: `shared/katana/library/src/commonMain/kotlin/katana/library/LibraryModule.kt`
- **ViewModel**: `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 36–41)
- **Screens**: `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 51–73)
- **App entry**: `shared/katana/sample/src/commonMain/kotlin/katana/sample/App.kt`

---

## Gradle Build Commands

```bash
./gradlew build                              # Full build (triggers KSP)
./gradlew :shared:katana:compiler:test      # Processor tests
./gradlew :shared:katana:core:test          # Core API tests
./gradlew :shared:katana:sample:build       # Sample app build
```

---

## Key Constraints & Best Practices

✅ **DO:**
- Mark each module with `@InstallIn(SingletonComponent::class)` for app-wide dependencies
- Use explicit `viewModel=` in `@Screen` to avoid ambiguity
- Keep `@Module` simple names unique across modules
- Verify all dependencies resolve at compile-time
- Test with `./gradlew build` after changes

❌ **DON'T:**
- Reuse `@Module` simple names across different modules
- Skip the `@Inject` constructor on `@KatanaViewModel`
- Forget to add `@KatanaApp` to entry point
- Use unresolved dependencies in constructors (compile error caught early!)
- Wire KSP processor to only some targets (wire to all platform targets)

---

## Migration Path

**From manual DI:**
```kotlin
// Before
val repo = UserRepository()
val vm = HomeViewModel(repo)

// After (Katana)
val vm = katanaViewModel<HomeViewModel>()  // Auto-wired!
```

---

## Status & Compatibility

- **Status**: Experimental (APIs may change)
- **Kotlin**: 2.3.20
- **KSP**: 2.3.6
- **Platforms**: Android (24+), iOS (all), JVM, JS, WASM
- **Compose**: Multiplatform 1.10.3
- **Lifecycle**: 2.10.0
- **Navigation**: 1.0.0-alpha06

---

## Next Steps

1. **Get familiar**: Read `KATANA_QUICK_REFERENCE.md` (5-min overview)
2. **Set up your project**: Follow `KATANA_HOST_EXAMPLE.md` (step-by-step)
3. **Deep dive**: Read `KATANA_INTEGRATION_GUIDE.md` (comprehensive reference)
4. **Navigate files**: Use `KATANA_FILE_REFERENCES.md` (find what you need)
5. **Build**: Run `./gradlew build` and fix validation errors

---

## Additional Resources

- **Official docs**: `shared/katana/docs/`
- **Examples**: `shared/katana/sample/src/commonMain/`
- **Tests**: `shared/katana/compiler/src/test/`

---

**Framework Location:** `/Users/ruru/Documents/dev/cops/shared/katana/`
**Integration Guides:** Root directory of this workspace
**Last Updated:** March 30, 2026
