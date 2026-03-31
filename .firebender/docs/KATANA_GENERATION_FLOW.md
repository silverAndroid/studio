# Katana KSP Generation Flow Diagram

## Build-Time Processing Pipeline

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         GRADLE BUILD EXECUTION                               │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│                    KSP PLUGIN INITIALIZATION                                 │
│ Location: gradle/libs.versions.toml:90                                       │
│ Version: 2.3.6                                                               │
│                                                                              │
│ Configured in:                                                              │
│ - composeApp/build.gradle.kts:72-75 (kspCommonMainMetadata, kspAndroid)   │
│ - feature/auth/ui/build.gradle.kts:81-84 (same configuration)             │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│              PROCESSOR INITIALIZATION                                        │
│ Class: shared/katana/compiler/src/main/kotlin/katana/processor/             │
│        KatanaProcessorProvider & KatanaProcessor (lines 653-661)           │
│                                                                              │
│ Creates KatanaProcessor with:                                              │
│ - CodeGenerator: Outputs generated files                                    │
│ - KSPLogger: Reports errors                                                │
│ - Options: Custom configuration (e.g., metadata.paths)                     │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│         SYMBOL DISCOVERY & ANNOTATION SCANNING                              │
│ Method: process(resolver: Resolver) - Lines 25-149                         │
│                                                                              │
│ 1. Scan all source files (line 30-33)                                      │
│ 2. Collect annotated symbols:                                              │
│    - @Module classes (line 35-38)                                          │
│    - @Inject classes (line 40-43)                                          │
│    - @KatanaViewModel classes (line 45-48)                                 │
│    - @Screen functions/classes (line 50-52)                                │
│    - @KatanaApp functions (line 54-56)                                     │
│                                                                              │
│ Example found in project:                                                  │
│ ✓ @KatanaApp on App() in composeApp/src/commonMain/kotlin/App.kt:13      │
│ ✓ @Screen on AuthScreen() in feature/auth/ui/.../AuthScreen.kt:37        │
│ ✓ @KatanaViewModel on AuthViewModel in feature/auth/ui/.../AuthVM.kt:13  │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│          LOAD AGGREGATED METADATA (Lines 538-592)                           │
│                                                                              │
│ 1. Search classpath for META-INF/katana/metadata.json                      │
│    via classLoader.getResources()                                           │
│                                                                              │
│ 2. Parse metadata JSON structure:                                          │
│    {                                                                        │
│      "modules": [                                                           │
│        { "name": "com.example.Module", "installIn": "..." }               │
│      ],                                                                     │
│      "injectedClasses": ["com.example.MyClass"]                           │
│    }                                                                        │
│                                                                              │
│ 3. Filter modules by @InstallIn target (line 114):                        │
│    → Keep only: installIn == "katana.SingletonComponent"                  │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│         DUPLICATE & COLLISION DETECTION (Lines 78-110)                      │
│                                                                              │
│ Validate no conflicts between:                                             │
│ - Local modules & aggregated modules                                       │
│ - Local injected classes & aggregated classes                              │
│                                                                              │
│ Reports errors if:                                                         │
│ - Fully qualified names match across modules (line 85)                     │
│ - Simple names collide (different packages, same name) (line 89)          │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│        SCREEN VALIDATION & COLLECTION (Lines 195-261)                       │
│        Method: validateAndCollectScreens()                                  │
│                                                                              │
│ For each @Screen annotation:                                               │
│ 1. Extract navKey type (line 200-202)                                      │
│    Example: AuthRoute                                                      │
│                                                                              │
│ 2. Find matching ViewModel:                                                │
│    a) Explicit: viewModel parameter (line 221-228)                         │
│    b) Convention: {ScreenName}ViewModel (line 230-232)                    │
│       Example: AuthScreen → AuthScreenViewModel                           │
│    c) Package search: All @KatanaViewModel in same package (line 234-236) │
│                                                                              │
│ 3. Validate ViewModel (line 240-246):                                      │
│    - Must be @KatanaViewModel                                              │
│    - Must be unambiguous (single match)                                    │
│    - Log error if multiple or zero matches                                 │
│                                                                              │
│ 4. Build ScreenInfo (line 249-257):                                        │
│    ┌─────────────────────────────┐                                         │
│    │ ScreenInfo                  │                                         │
│    │ - name: "AuthScreen"        │                                         │
│    │ - navKeyQN: "...AuthRoute"  │                                         │
│    │ - navKeySN: "AuthRoute"     │                                         │
│    │ - viewModelQN: "...AuthVM"  │                                         │
│    │ - viewModelSN: "AuthVM"     │                                         │
│    │ - isFunction: true          │                                         │
│    └─────────────────────────────┘                                         │
│                                                                              │
│ PROJECT EXAMPLE:                                                            │
│ AuthScreen: @Screen(navKey = AuthRoute::class)                            │
│   ↓ (matching)                                                             │
│ AuthViewModel: @KatanaViewModel class AuthViewModel(...)                   │
│   ↓ (builds)                                                               │
│ ScreenInfo(name="AuthScreen", navKeyQN="...AuthRoute", ...)              │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│         DEPENDENCY GRAPH VALIDATION (Lines 151-193)                         │
│                                                                              │
│ 1. Extract provided types from @Module/@Provides (line 151-164)            │
│    - Scan all modules for @Provides methods                                │
│    - Collect return types                                                  │
│                                                                              │
│ 2. Validate constructor injection (line 166-170)                           │
│    For each @Inject class:                                                │
│    a) Get constructor parameters                                           │
│    b) Check each parameter type is:                                        │
│       - Provided by @Module/@Provides, OR                                  │
│       - Has @Inject constructor, OR                                        │
│       - Is NavKey for this ViewModel                                       │
│    c) Report error if dependency missing (line 277-286)                    │
│                                                                              │
│ 3. Validate ViewModels (line 172-193)                                      │
│    a) Must inherit from androidx.lifecycle.ViewModel (line 175)            │
│    b) Must have @Inject constructor (line 183)                            │
│    c) All constructor params must resolve (line 191)                       │
│                                                                              │
│ PROJECT EXAMPLE:                                                            │
│ AuthViewModel @Inject constructor(supabaseClient: SupabaseClient)          │
│   ↓ (validate)                                                             │
│ ✗ ERROR: SupabaseClient not provided                                       │
│   (unless provided by @Module/@Provides)                                   │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│         COMPONENT GENERATION (Lines 293-505)                                │
│         Method: generateComponent()                                         │
│                                                                              │
│ ONLY if:                                                                    │
│ ✓ No validation errors occurred                                            │
│ ✓ At least one @KatanaApp exists                                           │
│                                                                              │
│ Output: File                                                               │
│ Path: composeApp/build/generated/ksp/android/androidMain/kotlin/          │
│       katana/generated/KatanaComponent.kt                                  │
│ Package: katana.generated                                                  │
│ Class Name: KatanaComponent                                                │
│                                                                              │
│ ┌───────────────────────────────────────────────────────────────────────┐  │
│ │ GENERATED ARTIFACTS                                                   │  │
│ ├───────────────────────────────────────────────────────────────────────┤  │
│ │ 1. KatanaComponent Class (implements KatanaComponent,                 │  │
│ │                          ViewModelFactoryProvider)                    │  │
│ │    ├─ Module instances (line 355-359)                                │  │
│ │    │  private val module1 = Module1()                                │  │
│ │    │  private val module2 = Module2()                                │  │
│ │    │                                                                 │  │
│ │    ├─ Provider methods from @Module/@Provides (line 360-371)        │  │
│ │    │  fun provideString(extras): String = module.provideString()   │  │
│ │    │                                                                 │  │
│ │    ├─ Injection methods for @Inject classes (line 373-393)         │  │
│ │    │  fun provideAuthViewModel(extras): AuthViewModel =            │  │
│ │    │      AuthViewModel(provideSupabaseClient(extras))             │  │
│ │    │                                                                 │  │
│ │    ├─ inject() method (line 397-415)                                │  │
│ │    │  when(clazz) {                                                │  │
│ │    │    AuthViewModel::class -> provideAuthViewModel(...)          │  │
│ │    │    else -> error("Unknown...")                                │  │
│ │    │  }                                                             │  │
│ │    │                                                                 │  │
│ │    └─ getFactory() method (line 419-431)                            │  │
│ │       when(modelClass) {                                            │  │
│ │         AuthViewModel::class -> ViewModelFactory { provide... }     │  │
│ │       }                                                              │  │
│ │                                                                     │  │
│ │ 2. Navigation Entry Provider Function (line 436-444)               │  │
│ │    fun EntryProviderScope<NavKey>.getKatanaEntryProvider(          │  │
│ │        component: KatanaComponent                                  │  │
│ │    ) {                                                              │  │
│ │        entry<AuthRoute> { navKey ->                                │  │
│ │            val viewModel = katanaViewModel(                        │  │
│ │                AuthViewModel::class, component, navKey             │  │
│ │            )                                                        │  │
│ │            AuthScreen(viewModel = viewModel)                       │  │
│ │        }                                                            │  │
│ │    }                                                                │  │
│ │                                                                     │  │
│ │ 3. SavedState Configuration Function (line 447-457)               │  │
│ │    fun getKatanaSavedStateConfiguration(): SavedStateConfiguration │  │
│ │    {                                                                │  │
│ │        return SavedStateConfiguration {                            │  │
│ │            serializersModule = SerializersModule {                │  │
│ │                polymorphic(NavKey::class) {                        │  │
│ │                    subclass(AuthRoute::class)                      │  │
│ │                }                                                    │  │
│ │            }                                                        │  │
│ │        }                                                            │  │
│ │    }                                                                │  │
│ │                                                                     │  │
│ │ 4. KatanaApp Wrapper Functions (line 459-501)                     │  │
│ │    @Composable                                                     │  │
│ │    fun Katana_App(vararg initialBackStack: NavKey) {              │  │
│ │        val component = remember { KatanaComponent() }              │  │
│ │        val config = remember {                                     │  │
│ │            getKatanaSavedStateConfiguration()                      │  │
│ │        }                                                            │  │
│ │        val backStack = rememberNavBackStack(config, ...)           │  │
│ │        component.Provide {                                         │  │
│ │            dev.rururu.cops.App {                                   │  │
│ │                NavDisplay(                                         │  │
│ │                    backStack = backStack,                          │  │
│ │                    onBack = { ... },                               │  │
│ │                    entryProvider = entryProvider {                 │  │
│ │                        getKatanaEntryProvider(component)           │  │
│ │                    }                                               │  │
│ │                )                                                    │  │
│ │            }                                                        │  │
│ │        }                                                            │  │
│ │    }                                                                │  │
│ └───────────────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│         METADATA GENERATION (Lines 597-638)                                 │
│         Method: generateMetadata()                                          │
│                                                                              │
│ Output: File                                                               │
│ Path: composeApp/build/generated/ksp/.../resources/META-INF/katana/       │
│       metadata.json                                                        │
│                                                                              │
│ JSON Structure:                                                            │
│ {                                                                          │
│   "modules": [                                                            │
│     {                                                                      │
│       "name": "com.example.Module",                                       │
│       "installIn": "katana.SingletonComponent"                            │
│     }                                                                      │
│   ],                                                                       │
│   "injectedClasses": [                                                    │
│     "dev.rururu.cops.feature.auth.ui.AuthViewModel"                      │
│   ]                                                                        │
│ }                                                                          │
│                                                                              │
│ Purpose: Allows library modules to contribute to DI components            │
│ in consuming projects (module aggregation)                                │
└─────────────────────────────────────────────────────────────────────────────┘
                                    ↓
┌─────────────────────────────────────────────────────────────────────────────┐
│                    BUILD COMPLETES                                          │
│                                                                              │
│ Generated files available for:                                            │
│ - IDE compilation                                                         │
│ - Runtime class loading                                                   │
│ - Compose navigation setup                                                │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Decision Points for Route Inclusion

```
┌─────────────────────────────────────────────────────┐
│ Is @KatanaApp annotation found?                     │
└──────────────────┬──────────────────────────────────┘
                   │
         ┌─────────┴─────────┐
         ↓ NO               ↓ YES
      SKIP            Continue
      GEN

      (Found in this project: App() in composeApp)
                   │
                   ↓
┌─────────────────────────────────────────────────────┐
│ Is @Screen annotation found?                        │
└──────────────────┬──────────────────────────────────┘
                   │
    ┌──────────────┴──────────────┐
    ↓ NOT FOUND                  ↓ FOUND
    SKIP NAVIGATION   Continue (AuthScreen in this project)
    WIRING
                   │
                   ↓
┌─────────────────────────────────────────────────────┐
│ Extract navKey from @Screen(navKey = X::class)     │
│ Example: AuthRoute                                  │
└──────────────────┬──────────────────────────────────┘
                   │
                   ↓
┌─────────────────────────────────────────────────────┐
│ Find matching @KatanaViewModel                      │
│                                                     │
│ 1. Explicit: @Screen(..., viewModel = VM::class)  │
│ 2. Convention: {ScreenName}ViewModel               │
│    (e.g., AuthScreen → AuthScreenViewModel)       │
│ 3. Package search: All @KatanaViewModel in same    │
│    package as @Screen                              │
└──────────────────┬──────────────────────────────────┘
                   │
    ┌──────────────┼──────────────┬──────────────┐
    ↓ NONE         ↓ ONE          ↓ MULTIPLE    │
    ERROR          OK             ERROR        │
    SKIP                          SKIP         │
    ROUTE                         ROUTE        │
                   │                          │
                   ↓                          │
    ┌─────────────────────────────┐           │
    │ Has @KatanaViewModel        │           │
    │ annotation?                 │           │
    └──────────┬──────────────────┘           │
               │                              │
      ┌────────┴────────┐                     │
      ↓ NO              ↓ YES                 │
      ERROR             Continue              │
      SKIP                                    │
      ROUTE              │                    │
                         ↓                    │
    ┌─────────────────────────────────────┐   │
    │ Has @Inject constructor?            │   │
    └──────────┬──────────────────────────┘   │
               │                              │
      ┌────────┴────────┐                     │
      ↓ NO              ↓ YES                 │
      ERROR             Continue              │
      SKIP                                    │
      ROUTE              │                    │
                         ↓                    │
    ┌─────────────────────────────────────┐   │
    │ Can all constructor dependencies    │   │
    │ be resolved?                        │   │
    │ (provided by @Module/@Provides or   │   │
    │  have @Inject constructor or       │   │
    │  are NavKey for this ViewModel)    │   │
    └──────────┬──────────────────────────┘   │
               │                              │
      ┌────────┴────────┐                     │
      ↓ NO              ↓ YES                 │
      ERROR             ✓ INCLUDE ROUTE      │
      SKIP              in generated          │
      ROUTE             component             │
                         │                    │
                         ↓                    │
                ┌──────────────────────────┐  │
                │ Add to screenInfos       │  │
                │ Generate entry provider  │  │
                │ Register NavKey in       │  │
                │ SavedStateConfiguration  │  │
                └──────────────────────────┘  │
                                              │
                (AuthRoute included ✓)        │
                (IF no errors above)          │
```

---

## Why AuthRoute Might NOT Be In Generated Component

```
Symptom: Empty entry provider in KatanaComponent.kt
getKatanaEntryProvider() { }  ← No entries!

Root causes (in priority order):

1. ❌ @Screen annotation not found
   Fix: Ensure AuthScreen has @Screen(navKey = AuthRoute::class)

2. ❌ @KatanaViewModel not found on matching class
   Fix: Ensure AuthViewModel has @KatanaViewModel annotation

3. ❌ @Inject constructor not found on ViewModel
   Fix: Ensure AuthViewModel has @Inject constructor()

4. ❌ Dependency resolution failed
   Example: AuthViewModel @Inject constructor(
               private val supabaseClient: SupabaseClient
           )
   Problem: SupabaseClient not provided by any @Module/@Provides
   Fix: Either:
       a) Add @Provides fun provideSupabaseClient(): SupabaseClient
       b) Make SupabaseClient have @Inject constructor

5. ❌ Module not included in settings.gradle.kts
   Fix: Add include(":feature:auth:ui") to settings.gradle.kts

6. ❌ composeApp doesn't depend on feature module
   Fix: Add implementation(projects.feature.auth.ui) to
        composeApp/build.gradle.kts

7. ❌ KSP not configured in feature module
   Fix: Add to feature/auth/ui/build.gradle.kts:
        dependencies {
            add("kspAndroid", projects.shared.katana.compiler)
            // etc...
        }

8. ❌ Gradle cache not cleared
   Fix: Run ./gradlew clean build
```

---

## Files Involved in Generation

```
Generation Triggers:
├─ @KatanaApp marker
│  └─ composeApp/src/commonMain/kotlin/dev/rururu/cops/App.kt:13
│
├─ @Screen annotations
│  └─ feature/auth/ui/src/commonMain/kotlin/AuthScreen.kt:37
│
└─ @KatanaViewModel annotations
   └─ feature/auth/ui/src/commonMain/kotlin/AuthViewModel.kt:13

Processor Code:
├─ Processor Class
│  └─ shared/katana/compiler/src/main/kotlin/katana/processor/
│     KatanaProcessor.kt (661 lines)
│
├─ Annotations Definition
│  └─ shared/katana/core/src/commonMain/kotlin/katana/
│     Annotations.kt (68 lines)
│
├─ Runtime API
│  ├─ shared/katana/core/src/commonMain/kotlin/katana/
│  │  HiltContext.kt (runtime dependency injection)
│  │
│  └─ shared/katana/core/src/commonMain/kotlin/katana/
│     HiltViewModel.kt (ViewModel creation API)

Build Configuration:
├─ KSP Plugin
│  ├─ gradle/libs.versions.toml:19 (version 2.3.6)
│  └─ gradle/libs.versions.toml:90 (plugin id)
│
├─ Processor Wiring (in consuming modules)
│  ├─ composeApp/build.gradle.kts:72-75
│  │
│  └─ feature/auth/ui/build.gradle.kts:81-84
│
├─ Module Inclusion
│  ├─ settings.gradle.kts:40-44 (auth modules)
│  │
│  └─ settings.gradle.kts:60-62 (katana modules)

Generated Output:
└─ composeApp/build/generated/ksp/android/androidMain/kotlin/
   katana/generated/KatanaComponent.kt
```

---

## Real Scenario Trace

```
SCENARIO: User asks why AuthRoute is missing from generated component

Step 1: Check @KatanaApp
  ✓ App.kt:13 has @KatanaApp
    → Processor will generate component

Step 2: Check @Screen on AuthScreen
  ✓ AuthScreen.kt:37 has @Screen(navKey = AuthRoute::class)
    → Processor looks for matching ViewModel

Step 3: Resolve ViewModel
  ✓ AuthScreen is in package: dev.rururu.cops.feature.auth.ui
  ✓ AuthViewModel is in same package
  ✓ Has @KatanaViewModel annotation
  ✓ Has @Inject constructor
    → Processor collected ScreenInfo

Step 4: Validate ViewModel dependencies
  ✓ Constructor param: SupabaseClient
  ? Is SupabaseClient provided?

  If NO: Error logged, ViewModel validation fails, route skipped
  If YES: Dependency exists, ScreenInfo added to generation list
    → Processor generates entry<AuthRoute> { ... }

Step 5: Check if SupabaseClient is provided
  ✓ Search @Module classes with @Provides methods
  ? Found? Check implementation(libs.supabase.auth) in build.gradle

  If configured: SupabaseClient should be provided somewhere
  If not: ERROR - dependency unresolvable

RESULT: If all checks pass → AuthRoute included ✓
        If any check fails → AuthRoute missing ✗
```
