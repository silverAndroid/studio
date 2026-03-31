# Katana DI – Visual Integration Guide

Quick visual reference for Katana DI integration workflow.

---

## 1. Architecture Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                    Your Project App                             │
│  ┌──────────────────────────────────────────────────────────┐   │
│  │  @KatanaApp                                              │   │
│  │  @Composable                                             │   │
│  │  fun App() {                                             │   │
│  │    // katanaInject<T>() available here                  │   │
│  │    // katanaViewModel<T>() available here               │   │
│  │  }                                                       │   │
│  └──────────────────────────────────────────────────────────┘   │
│                            ▲                                      │
│                            │ Provides Component                   │
│                            │                                      │
│  ┌──────────────────────────────────────────────────────────┐   │
│  │  Generated KatanaComponent                               │   │
│  │  • inject(clazz) → T                                     │   │
│  │  • getFactory(viewModel) → Factory                       │   │
│  │  Composition Local: LocalKatanaComponent                 │   │
│  └──────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
         ▲         ▲         ▲         ▲         ▲
         │         │         │         │         │
      Declares  Declares  Declares  Declares  Marks
      @Module  @Inject   @Inject   @Screen   Entry
      @Provides Ctor   ViewModel
         │         │         │         │         │
┌────────▼─────────▼─────────▼─────────▼─────────▼──────┐
│          Developer Code (commonMain)                    │
│  ┌──────────────┐  ┌─────────────────┐  ┌──────────┐   │
│  │ AppModule    │  │ HomeViewModel   │  │ Home()   │   │
│  │ @Module      │  │ @KatanaViewModel│  │ @Screen  │   │
│  │ @Provides    │  │ @Inject         │  │ @Compose │   │
│  └──────────────┘  └─────────────────┘  └──────────┘   │
└──────────────────────────────────────────────────────────┘
         ▼ Input to KSP
┌──────────────────────────────────────────────────────────┐
│              KSP Processor (katana-processor)             │
│  1. Scan annotations                                     │
│  2. Validate dependency graph                            │
│  3. Generate KatanaComponent                             │
│  4. Aggregate multi-module metadata                      │
└──────────────────────────────────────────────────────────┘
```

---

## 2. Integration Workflow

```
Start
  │
  ├─► Step 1: Add to build.gradle.kts ───────────────────────┐
  │   • alias(libs.plugins.ksp)                              │
  │   • implementation(projects.shared.katana.core)          │
  │   • add("kspCommonMainMetadata", processor)              │
  │   • add("kspAndroid", processor)                         │
  │   • add("kspIosArm64", processor)                        │
  │   • add("kspIosSimulatorArm64", processor)               │
  │                                                           │
  ├─► Step 2: Create @Module ────────────────────────────────┤
  │   @Module                                                │
  │   @InstallIn(SingletonComponent::class)                  │
  │   class AppModule {                                      │
  │       @Provides fun provideString(): String = "..."     │
  │   }                                                      │
  │                                                           │
  ├─► Step 3: Mark Injectable Classes ──────────────────────┤
  │   @Inject                                               │
  │   class MyRepository @Inject constructor(...)           │
  │                                                           │
  ├─► Step 4: Create ViewModels ────────────────────────────┤
  │   @KatanaViewModel                                       │
  │   class MyViewModel @Inject constructor(                │
  │       private val repo: MyRepository                    │
  │   ) : ViewModel()                                       │
  │                                                           │
  ├─► Step 5: Register Screens ─────────────────────────────┤
  │   @Screen(navKey = NavKey.Home::class)                   │
  │   @Composable                                            │
  │   fun Home(viewModel: MyViewModel) { }                   │
  │                                                           │
  ├─► Step 6: Mark App Entry ───────────────────────────────┤
  │   @KatanaApp                                             │
  │   @Composable                                            │
  │   fun App() { }                                          │
  │                                                           │
  ├─► Step 7: Use Runtime APIs ─────────────────────────────┤
  │   val dep: String = katanaInject()                       │
  │   val vm: MyViewModel = katanaViewModel()                │
  │                                                           │
  └─► Step 8: Build ────────────────────────────────────────┘
      ./gradlew build
           │
           ▼
      KSP Generates Component ✅
           │
           ▼
         Success
```

---

## 3. Annotation Flow Diagram

```
Your Code
    │
    ├─ @Module ───────────────┐
    │  @Provides               │
    │                           │
    ├─ @Inject ────────────────┤
    │  class Foo               │
    │                           │
    ├─ @KatanaViewModel ───────┤  Input to KSP
    │  @Inject                 │
    │  class MyViewModel       │
    │                           │
    ├─ @Screen ────────────────┤
    │  @Composable             │
    │  fun MyScreen()          │
    │                           │
    └─ @KatanaApp ─────────────┘
           │
           ▼
    ┌──────────────────────────────────┐
    │   KSP Validation Phase           │
    │  ✓ Dependency resolution         │
    │  ✓ ViewModel constraints         │
    │  ✓ Duplicate detection           │
    │  ✓ Multi-module aggregation      │
    └──────────────────────────────────┘
           │
           ├─ Errors? ───→ Fix & Rebuild
           │
           ▼
    ┌──────────────────────────────────┐
    │   Code Generation Phase          │
    │  • KatanaComponent               │
    │  • Factories                     │
    │  • Navigation helpers            │
    │  • Metadata (META-INF/)          │
    └──────────────────────────────────┘
           │
           ▼
    Generated code in build/
```

---

## 4. Dependency Resolution Chain

```
Composable calls katanaInject<UserRepository>()
    │
    ▼
LocalKatanaComponent.current
    │
    ▼
Generated KatanaComponent
    │
    ├─ Check @Module/@Provides
    │  ├─ AppModule.provideUserRepository(baseUrl)
    │  │  └─ Need: String (baseUrl)
    │  │     ├─ Check @Module/@Provides again
    │  │     ├─ AppModule.provideBaseUrl(): String = "..."
    │  │     └─ ✅ Found
    │  └─ ✅ UserRepository created
    │
    ├─ Check @Inject class
    │  ├─ @Inject class UserRepository(baseUrl: String)
    │  └─ ✅ Inject constructor found
    │
    └─ Return UserRepository instance
        │
        ▼
    Use in Composable ✅
```

---

## 5. ViewModel Resolution & Lifecycle

```
Composable calls katanaViewModel<MyViewModel>()
    │
    ▼
KatanaComponent.getFactory(MyViewModel::class)
    │
    ├─ Check constructor parameters
    │  ├─ MyViewModel(repo: Repository, message: String)
    │  │  ├─ Resolve Repository via katanaInject
    │  │  ├─ Resolve String via katanaInject
    │  │  └─ ✅ All resolved
    │  └─ Create factory
    │
    ▼
viewModel() API (Compose/Lifecycle)
    │
    ├─ Reuse if exists in ViewModelStore
    ├─ Create new if first call
    └─ Return MyViewModel instance
        │
        ▼
    Use in Composable ✅
    Lifecycle: tied to composition, survives recompositions
    Destroyed: when composable leaves composition
```

---

## 6. Module Dependency Graph Example

```
AppModule (@InstallIn SingletonComponent)
    │
    ├─ @Provides baseUrl(): String
    │      └─ Used by: Repository
    │
    ├─ @Provides repository(url: String): Repository
    │      └─ Used by: ViewModels
    │
    └─ @Provides dispatcher(): CoroutineContext
           └─ Used by: ViewModels

AuthModule (@InstallIn SingletonComponent) [Feature Module]
    │
    ├─ @Provides authService(): AuthService
    │      └─ Used by: Feature ViewModels
    │
    └─ @Provides tokenManager(): TokenManager
           └─ Used by: AuthService

ViewModels
    │
    ├─ HomeViewModel(repo: Repository, message: String)
    │      ├─ Repository ◄─── AppModule.provideRepository()
    │      └─ String ◄─────── LibraryModule.provideMessage()
    │
    └─ LoginViewModel(authService: AuthService)
           └─ AuthService ◄─ AuthModule.provideAuthService()

All modules automatically aggregated at compile-time ✅
No manual wiring needed in main app!
```

---

## 7. Screen-ViewModel Binding

```
@Screen(navKey = SampleNavKey.Details::class, viewModel = DetailsViewModel::class)
@Composable
fun DetailsScreen(viewModel: DetailsViewModel) {
    // viewModel auto-injected by processor
}
         │
         ▼
@Screen Resolution Logic:
    1. viewModel explicitly set? → Use DetailsViewModel ✅
    2. Not set? Try <ScreenName>ViewModel → DetailScreenViewModel? ✗
    3. Search for package-local @KatanaViewModel candidates
    4. Multiple found? → AMBIGUITY ERROR (set viewModel= explicitly)
    5. None found? → NOT FOUND ERROR (define ViewModel)

For screen with navKey injection:

    @KatanaViewModel
    class DetailsViewModel @Inject constructor(
        val detailsArg: SampleNavKey.Details  // navKey arg!
    ) : ViewModel()

    // Call with navKey:
    katanaViewModel<DetailsViewModel>(navKey = Details(id = 123))
         │
         ▼
    navKey passed to factory via CreationExtras
    ViewModel receives it in constructor ✅
```

---

## 8. Multi-Module Setup

```
Project Structure:
├── :shared:katana:core              [Published to all modules]
├── :shared:katana:compiler          [KSP processor]
│
├── :shared:katana:library           [Example library]
│   └── LibraryModule (provides String)
│
├── :feature:auth                    [Feature module]
│   └── AuthModule (provides AuthService)
│   └── build.gradle.kts (wires KSP)
│
├── :feature:user                    [Feature module]
│   └── UserModule (provides UserRepository)
│   └── build.gradle.kts (wires KSP)
│
└── :app (main app with @KatanaApp)
    └── AppModule (app-specific providers)
    └── build.gradle.kts (wires KSP)

Build Workflow:
    1. Each module compiles with KSP → generates metadata
    2. Metadata stored in: META-INF/katana/metadata.json
    3. :app module's processor aggregates all metadata
    4. Processor generates single KatanaComponent with all modules
    5. No explicit wiring needed! ✅

Result:
    AppModule + AuthModule + UserModule + LibraryModule
    = Unified component accessible from @KatanaApp
```

---

## 9. Build Error Diagnosis Tree

```
Build fails
    │
    ├─ "Missing provider for Type X"
    │  └─ Fix: Add @Provides or @Inject class for X
    │
    ├─ "ViewModel must extend ViewModel"
    │  └─ Fix: class MyViewModel extends androidx.lifecycle.ViewModel
    │
    ├─ "ViewModel must have @Inject constructor"
    │  └─ Fix: class MyVM @Inject constructor(...)
    │
    ├─ "No KatanaComponent provided"
    │  └─ Fix: Add @KatanaApp to top-level composable
    │
    ├─ "Ambiguous ViewModel for Screen Home"
    │  └─ Fix: Set explicit viewModel = HomeViewModel::class
    │
    ├─ "Duplicate @Module: com.example.AppModule"
    │  └─ Fix: Rename to avoid duplicate simple names
    │
    ├─ "Naming collision for @Inject class"
    │  └─ Fix: Rename class to avoid simple-name collision
    │
    └─ "Cannot find symbol: katanaInject"
       └─ Fix: Ensure katana-core in commonMain.dependencies
          └─ Rebuild: ./gradlew build
```

---

## 10. Runtime API Reference Card

```
┌─────────────────────────────────────────────────────┐
│  DEPENDENCY INJECTION at Runtime                    │
├─────────────────────────────────────────────────────┤
│                                                      │
│  In @Composable functions:                          │
│                                                      │
│  val dep: String = katanaInject<String>()          │
│  val repo: MyRepo = katanaInject()                 │
│  val vm: HomeVM = katanaViewModel()                │
│  val vm2: DetailsVM = katanaViewModel(             │
│      navKey = Details(id = 42)                      │
│  )                                                  │
│                                                      │
├─────────────────────────────────────────────────────┤
│  Under the hood:                                    │
│                                                      │
│  1. Fetch LocalKatanaComponent.current             │
│  2. Call component.inject(T::class)                │
│  3. Return resolved instance ✅                     │
│                                                      │
└─────────────────────────────────────────────────────┘
```

---

## 11. Gradle Configuration Template

```kotlin
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.ksp)                 ◄── Add this
    alias(libs.plugins.androidLibrary)
}

kotlin {
    android { namespace = "..."; /* ... */ }
    iosArm64()
    iosSimulatorArm64()
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(projects.shared.katana.core)  ◄── Add this
        }
    }
}

dependencies {
    add("kspCommonMainMetadata",    projects.shared.katana.compiler)  ◄── Add all
    add("kspJvm",                   projects.shared.katana.compiler)  ◄── of these
    add("kspAndroid",               projects.shared.katana.compiler)
    add("kspIosArm64",              projects.shared.katana.compiler)
    add("kspIosSimulatorArm64",     projects.shared.katana.compiler)
}
```

---

## 12. File Organization Checklist

```
✅ build.gradle.kts
   └─ KSP plugin + processor wiring

✅ src/commonMain/kotlin/yourpackage/
   ├─ DI.kt (or Module.kt)
   │  └─ @Module @Provides
   ├─ ViewModels.kt
   │  └─ @KatanaViewModel
   ├─ Screens.kt
   │  └─ @Screen @Composable
   └─ App.kt
      └─ @KatanaApp @Composable

Result after ./gradlew build:
   ✅ build/generated/ksp/*/kotlin/
      └─ katana.generated.KatanaComponent (auto-generated)
   ✅ build/*/resources/META-INF/katana/
      └─ metadata.json (multi-module)
   ✅ No manual code needed – fully automated! 🎉
```

---

## 13. Success Checklist

```
After integration, verify:

✅ Gradle build succeeds
   ./gradlew build

✅ No "missing provider" errors

✅ KSP generates code
   build/generated/ksp/*/kotlin/katana/generated/

✅ @KatanaApp wraps your app
   @KatanaApp @Composable fun App() { }

✅ katanaInject<T>() works
   val message: String = katanaInject()

✅ katanaViewModel<T>() resolves VMs
   val vm: MyViewModel = katanaViewModel()

✅ Multi-module (if applicable) works
   Modules auto-aggregated via metadata

✅ IDE recognizes all annotations
   No red squiggles, imports auto-complete

🎉 READY TO USE!
```

---

## 14. Comparison: Before vs After

```
┌─────────────────────────────────────────────────────┐
│  BEFORE: Manual DI                                  │
├─────────────────────────────────────────────────────┤
│                                                      │
│  val baseUrl = "https://..."                        │
│  val repo = UserRepository(baseUrl)                 │
│  val vm = HomeViewModel(repo, baseUrl)              │
│                                                      │
│  Problems:                                          │
│  ❌ Boilerplate everywhere                          │
│  ❌ No compile-time validation                      │
│  ❌ Hard to test (pass mock objects)                │
│  ❌ Multi-module requires manual wiring             │
│  ❌ Easy to forget dependencies                     │
│                                                      │
└─────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────┐
│  AFTER: Katana DI                                   │
├─────────────────────────────────────────────────────┤
│                                                      │
│  val vm: HomeViewModel = katanaViewModel()          │
│                                                      │
│  Benefits:                                          │
│  ✅ Zero boilerplate                                │
│  ✅ Compile-time validation (fail fast)             │
│  ✅ Automatic multi-module aggregation              │
│  ✅ Type-safe dependency resolution                 │
│  ✅ Easy testing (mock modules)                     │
│  ✅ Framework handles wiring                        │
│                                                      │
└─────────────────────────────────────────────────────┘
```

---

## Quick Links

- **Setup**: Follow `KATANA_HOST_EXAMPLE.md` steps 1–8
- **Annotations**: Check `KATANA_QUICK_REFERENCE.md` table
- **Examples**: Look in `shared/katana/sample/src/commonMain/`
- **Build template**: Copy from `shared/katana/library/build.gradle.kts`
- **Troubleshoot**: Check `KATANA_QUICK_REFERENCE.md` errors section

---

**Status**: Experimental | **Kotlin**: 2.3.20 | **KSP**: 2.3.6
**Last Updated**: March 30, 2026
