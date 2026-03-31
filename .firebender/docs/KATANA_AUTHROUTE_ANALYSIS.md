# AuthRoute KSP Generation Analysis - Project-Specific

## Current Status

The generated `KatanaComponent.kt` shows an **empty navigation entry provider**:

```kotlin
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(component: katana.KatanaComponent) {
    val katanaComponent = component as KatanaComponent
}  // ← No entry<AuthRoute> generated!
```

This document traces why `AuthRoute` should be (but may not be) included in the generated component.

---

## Component Checklist for AuthRoute

### ✅ CHECK 1: @KatanaApp Exists

**Location**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/App.kt:13`

```kotlin
@KatanaApp
@Composable
fun App(content: @Composable () -> Unit) {
  COpsTheme {
    content()
  }
}
```

**Status**: ✅ PRESENT
- Annotation present: YES
- Correct target: Function
- Package: `dev.rururu.cops`

**What it does**: Triggers KatanaProcessor.generateComponent() execution
- Without this, no component is generated at all
- Processor checks: `if (katanaApps.isNotEmpty())` (line 141)

---

### ✅ CHECK 2: @Screen Annotation on AuthScreen

**Location**: `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthScreen.kt:37`

```kotlin
@Composable
@Screen(navKey = AuthRoute::class)
fun AuthScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = katanaViewModel()
) {
  // ...
}
```

**Status**: ✅ PRESENT
- Annotation present: YES
- Correct target: Function (Composable)
- Parameter `navKey`: `AuthRoute::class` ✓
- Parameter `viewModel`: Not specified (will use defaults)

**What it does**:
- Registers this composable as a navigation destination
- Processor extracts at line 50-52:
  ```kotlin
  val screens = resolver.getSymbolsWithAnnotation("katana.Screen")
      .filter { it.validate() }
      .toList()
  ```

---

### ✅ CHECK 3: NavKey Definition

**Location**: `shared/navigation/api/src/commonMain/kotlin/dev/rururu/cops/shared/navigation/api/NavigationContract.kt:12`

```kotlin
@Serializable @SerialName("auth") data object AuthRoute : AppRoute
```

**Status**: ✅ PRESENT
- Type: `data object` (singleton)
- Interface: Implements `AppRoute` which extends `NavKey`
- Serializable: YES (required for Navigation 3 state saving)
- SerialName: "auth" (for serialization)

**What it does**:
- Defines the navigation destination key
- Extracted by processor at lines 200-202:
  ```kotlin
  val navKeyType = screenAnnotation.arguments
      .first { it.name?.asString() == "navKey" }.value as KSType
  val navKeyQualifiedName = navKeyType.declaration.qualifiedName?.asString()
      ?: ""  // → "dev.rururu.cops.shared.navigation.api.AuthRoute"
  val navKeySimpleName = navKeyType.declaration.simpleName.asString()
      // → "AuthRoute"
  ```

---

### ✅ CHECK 4: @KatanaViewModel Annotation on AuthViewModel

**Location**: `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthViewModel.kt:13-14`

```kotlin
@KatanaViewModel
class AuthViewModel @Inject constructor(
    private val supabaseClient: SupabaseClient
) : ViewModel() {
  fun onGoogleSignInClick() {
    viewModelScope.launch { supabaseClient.auth.signInWith(Google) }
  }

  fun onAppleSignInClick() {
    viewModelScope.launch { supabaseClient.auth.signInWith(Apple) }
  }
}
```

**Status**: ✅ PRESENT
- Annotation: `@KatanaViewModel` ✓
- Superclass: `ViewModel` ✓
- Constructor annotation: `@Inject` ✓

**Processor validation** (lines 172-193):
```kotlin
// Check extends ViewModel
if (!superTypes.contains("androidx.lifecycle.ViewModel")) {
    logger.error("must inherit from ViewModel", ksClass)
}

// Check has @Inject constructor
val hasInjectConstructor = ksClass.primaryConstructor
    ?.getAnnotationsByType("katana.Inject")?.any() ?: false
if (!hasInjectConstructor) {
    logger.error("must have an @Inject constructor", ksClass)
}
```

**Status of both checks**: ✅ PASS

---

### ❓ CHECK 5: ViewModel Dependency Resolution

**Location**: `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthViewModel.kt:14`

```kotlin
class AuthViewModel @Inject constructor(
    private val supabaseClient: SupabaseClient  // ← What provides this?
) : ViewModel()
```

**Processor validation** (lines 263-291 - validateConstructor):
```kotlin
constructor?.parameters?.forEach { param ->
    val paramType = param.type.resolve()
    val paramQualifiedName = paramType.declaration.qualifiedName?.asString()
    // "io.github.jan.supabase.SupabaseClient"

    if (paramQualifiedName != null &&
        !providedTypes.contains(paramQualifiedName) &&  // ← Key check!
        !isNavKey) {
        // Error: Type not provided
        logger.error("[Katana] Dependency injection error!\n...")
    }
}
```

**Status**: ⚠️ POTENTIALLY PROBLEMATIC

The processor checks if `SupabaseClient` is in `providedTypes`. This is built at lines 151-164:

```kotlin
private fun getProvidedTypes(modules: List<KSClassDeclaration>): Set<String> {
    val types = mutableSetOf<String>()
    modules.forEach { module ->
        module.getDeclaredFunctions().forEach { function ->
            if (function.getAnnotationsByType("katana.Provides").any()) {
                val returnType = function.returnType?.resolve()
                    ?.declaration?.qualifiedName?.asString()
                if (returnType != null) {
                    types.add(returnType)
                }
            }
        }
    }
    return types
}
```

**Question**: Is there a `@Module` with `@Provides fun provideSupabaseClient(): SupabaseClient`?

---

### ❓ CHECK 6: Dependency Provision

**Search results**: Looking for modules providing SupabaseClient...

**In feature/auth/impl** (if it exists):
```kotlin
// Hypothetical - check if this exists
@Module
@InstallIn(SingletonComponent::class)
object AuthModule {
    @Provides
    fun provideSupabaseClient(): SupabaseClient {
        // Implementation
    }
}
```

**Status**: ⚠️ NEED TO VERIFY
- If module exists and has `@Provides` method returning `SupabaseClient` → ✅
- If module doesn't exist → ❌ DEPENDENCY UNRESOLVED

**Impact on generation** (lines 135-139):
```kotlin
validateGraph(allInjected, providedTypes, screenInfos)
if (hasFatalError) return emptyList()  // ← Component generation STOPS

validateViewModels(viewModels, providedTypes, screenInfos)
if (hasFatalError) return emptyList()  // ← Generation STOPS again
```

If dependency resolution fails:
- ERROR is logged
- `hasFatalError` is set to true
- Generation returns empty list
- Component is not generated (or generated empty)

---

### ✅ CHECK 7: Module Configuration in Build Scripts

#### **feature/auth/ui/build.gradle.kts**

**Location**: Lines 81-84

```kotlin
dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    add("kspIosArm64", projects.shared.katana.compiler)
    add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

**Status**: ✅ PRESENT
- KSP processor configured for:
  - ✓ CommonMainMetadata
  - ✓ Android
  - ✓ iOS Arm64
  - ✓ iOS Simulator

**What it does**: Tells KSP to use `KatanaProcessor` when compiling this module

#### **composeApp/build.gradle.kts**

**Location**: Lines 72-75

```kotlin
dependencies {
  add("kspCommonMainMetadata", projects.shared.katana.compiler)
  add("kspAndroid", projects.shared.katana.compiler)
  add("kspIosArm64", projects.shared.katana.compiler)
  add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

**Status**: ✅ PRESENT
- KSP configured for the main app module

**Additional configuration** (lines 37-68):
```kotlin
sourceSets {
    androidMain {
        dependencies {
            // ...
        }
    }
    commonMain {
        kotlin.srcDir(layout.buildDirectory.dir("generated/ksp/metadata/commonMain/kotlin"))
        dependencies {
            implementation(projects.feature.auth.impl)
            implementation(projects.feature.auth.ui)  // ← Auth UI module included!
            implementation(projects.shared)
            implementation(projects.shared.katana.core)
            // ...
        }
    }
}
```

**Status**: ✅ PRESENT
- ✓ Depends on `projects.feature.auth.ui`
- ✓ Depends on `projects.shared.katana.core` (Katana API)
- ✓ Sets up generated source directory

---

### ✅ CHECK 8: Module Inclusion in settings.gradle.kts

**Location**: Lines 40-44, 60-62

```kotlin
include(":feature:auth:api")
include(":feature:auth:impl")
include(":feature:auth:ui")

// ...

include(":shared:katana:core")
include(":shared:katana:compiler")
```

**Status**: ✅ PRESENT
- Auth modules are included
- Katana modules are included
- Gradle will build these modules

---

## Integration Trace

### What happens during build:

```
1. Gradle starts compiling feature/auth/ui module
   ↓
2. KSP plugin activates with KatanaProcessor
   ↓
3. Processor scans source files:
   ✓ Finds @Screen on AuthScreen.kt:37
   ✓ Finds @KatanaViewModel on AuthViewModel.kt:13
   ✓ Finds @Inject constructor on AuthViewModel.kt:14
   ↓
4. Processor extracts metadata:
   - screenName = "AuthScreen"
   - navKeyQualifiedName = "dev.rururu.cops.shared.navigation.api.AuthRoute"
   - navKeySimpleName = "AuthRoute"
   - viewModelQualifiedName = "dev.rururu.cops.feature.auth.ui.AuthViewModel"
   - viewModelSimpleName = "AuthViewModel"
   ↓
5. Processor validates dependency: SupabaseClient
   - Searches all @Module/@Provides in all modules
   ? Not found in local modules
   ↓
6a. If dependency NOT resolved:
    → logger.error("Type 'SupabaseClient' is required but not provided...")
    → hasFatalError = true
    → Generation stops early
    → KatanaComponent generated EMPTY (no ViewModels)
    ↓ RESULT: AuthRoute NOT in entry provider

6b. If dependency IS resolved:
    → getProvidedTypes() includes SupabaseClient
    → validateViewModels() passes
    → hasFatalError remains false
    → Generation continues
    ↓
7. Processor builds screenInfos list:
   screenInfos.add(ScreenInfo(
       name = "AuthScreen",
       packageName = "dev.rururu.cops.feature.auth.ui",
       navKeyQualifiedName = "dev.rururu.cops.shared.navigation.api.AuthRoute",
       navKeySimpleName = "AuthRoute",
       viewModelQualifiedName = "dev.rururu.cops.feature.auth.ui.AuthViewModel",
       viewModelSimpleName = "AuthViewModel",
       isFunction = true
   ))
   ↓
8. Processor generates KatanaComponent class:
   - Generates provideAuthViewModel() method
   - Adds AuthViewModel to getFactory() case statement
   - Adds AuthViewModel to inject() case statement
   ↓
9. Processor generates entry provider:
   fun EntryProviderScope<NavKey>.getKatanaEntryProvider(...) {
       entry<AuthRoute> { navKey ->
           val viewModel = katanaViewModel(
               AuthViewModel::class,
               component,
               navKey
           )
           AuthScreen(viewModel = viewModel)
       }
   }
   ↓
10. Processor generates SavedState configuration:
    polymorphic(NavKey::class) {
        subclass(AuthRoute::class)  // ← Registered for serialization
    }
    ↓
11. Output file created:
    composeApp/build/generated/ksp/android/androidMain/kotlin/
    katana/generated/KatanaComponent.kt
    ↓ RESULT: AuthRoute IS in entry provider ✓
```

---

## Diagnostic Summary

### Green Flags (Should Work)
- ✅ @KatanaApp present on App()
- ✅ @Screen present on AuthScreen()
- ✅ @KatanaViewModel present on AuthViewModel
- ✅ @Inject constructor present on AuthViewModel
- ✅ AuthRoute is proper NavKey
- ✅ KSP configured in both modules
- ✅ Modules included in settings.gradle
- ✅ composeApp depends on feature.auth.ui

### Red Flags (Might Fail)
- ❌ SupabaseClient dependency resolution
  - No visible @Module with @Provides SupabaseClient in codebase
  - This is the most likely cause of empty generation

### To Debug:

1. **Check Kotlin compilation output**:
   ```bash
   ./gradlew clean composeApp:kspCommonMainMetadataKotlin -i
   ```
   Look for KSP messages like:
   ```
   [Katana] Processing round with X files
   [Katana] Local: modules=X, injected=X, viewModels=X, screens=X
   [Katana] Type 'SupabaseClient' is required by...
   ```

2. **Verify feature.auth module structure**:
   ```
   feature/auth/
   ├── api/      ← Public interfaces
   ├── impl/     ← Implementation (WHERE @MODULE should be)
   └── ui/       ← Screens & ViewModels
   ```

3. **Check feature/auth/impl/build.gradle.kts**:
   Should have same KSP configuration

4. **Look for @Module in feature/auth/impl**:
   ```bash
   grep -r "@Module" feature/auth/impl/src/
   grep -r "@Provides" feature/auth/impl/src/
   grep -r "SupabaseClient" feature/auth/impl/src/
   ```

---

## Resolution Steps

### Option 1: Create Missing @Module (Recommended)

**File**: `feature/auth/impl/src/commonMain/kotlin/.../AuthModule.kt`

```kotlin
package dev.rururu.cops.feature.auth.impl

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createClient
import io.github.jan.supabase.auth.Auth
import katana.Module
import katana.Provides
import katana.InstallIn
import katana.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AuthModule {
    @Provides
    fun provideSupabaseClient(): SupabaseClient {
        return createClient(
            supabaseUrl = "https://your-project.supabase.co",
            supabaseKey = "your-anon-key"
        ) {
            install(Auth)
        }
    }
}
```

Then verify:
1. feature/auth/impl/build.gradle.kts has KSP configuration
2. composeApp/build.gradle.kts depends on feature.auth.impl
3. Run `./gradlew clean build`

### Option 2: Check if Module Already Exists

```bash
find . -name "*.kt" -type f -exec grep -l "@Module" {} \; | grep -E "auth|module"
```

Look for `@Module` in:
- feature/auth/impl/
- shared/
- composeApp/

### Option 3: Verify Build Output

After running build, check:
```bash
cat composeApp/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaComponent.kt
```

Look for:
- Does `provideAuthViewModel()` method exist?
- Does entry provider have `entry<AuthRoute>`?
- Are dependencies wired correctly?

---

## Quick Reference

| Item | Location | Status |
|------|----------|--------|
| @KatanaApp | App.kt:13 | ✅ Present |
| @Screen | AuthScreen.kt:37 | ✅ Present |
| AuthRoute | NavigationContract.kt:12 | ✅ Present |
| @KatanaViewModel | AuthViewModel.kt:13 | ✅ Present |
| @Inject constructor | AuthViewModel.kt:14 | ✅ Present |
| SupabaseClient provider | ??? | ❌ UNCLEAR |
| KSP in feature.auth.ui | build.gradle.kts:81-84 | ✅ Present |
| KSP in composeApp | build.gradle.kts:72-75 | ✅ Present |
| auth.ui in composeApp deps | build.gradle.kts:49 | ✅ Present |
| auth modules in settings | settings.gradle.kts:40-44 | ✅ Present |
| Generated KatanaComponent | build/generated/.../KatanaComponent.kt | ✅ Present |
| Entry provider has AuthRoute | KatanaComponent.kt:38-40 | ❌ EMPTY |

**Conclusion**: The most likely reason AuthRoute is missing is **unresolved SupabaseClient dependency**. Once a @Module provides it, the entire system should work.
