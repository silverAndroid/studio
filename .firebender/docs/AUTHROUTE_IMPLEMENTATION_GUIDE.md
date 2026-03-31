# AuthRoute in KatanaComponent - Implementation Guide

**Objective**: Get `AuthRoute` to appear in generated `KatanaComponent`

**Status**: Blocked - Missing navigation infrastructure

**Time to Fix**: ~30-45 minutes

---

## Why AuthRoute Isn't Appearing

```
Missing: NavigationModule
    ↓
Cannot provide: NavHostConfigProvider, DestinationEntryProvider, NavigatorFactory
    ↓
KatanaComponent incomplete
    ↓
Katana_App not generated
    ↓
MainActivity fails to find Katana_App
```

---

## Step-by-Step Fix

### Step 1: Create `NavigationModule.kt` in `composeApp`

**File**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/NavigationModule.kt`

**Purpose**: Provide all navigation infrastructure using Katana patterns

```kotlin
package dev.rururu.cops

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.rururu.cops.shared.navigation.api.AppRoute
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryContributor
import dev.rururu.cops.shared.navigation.api.DestinationEntryProvider
import dev.rururu.cops.shared.navigation.api.NavHostConfigProvider
import dev.rururu.cops.shared.navigation.api.NavKeySerializerContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerRegistry
import dev.rururu.cops.shared.navigation.api.Navigator
import dev.rururu.cops.shared.navigation.api.NavigatorFactory
import dev.rururu.cops.shared.navigation.api.StartRouteProvider
import katana.Module
import katana.Provides

/**
 * Provides all navigation infrastructure for the app.
 * This module wires together:
 * - Route serialization (NavKeySerializerRegistry)
 * - Destination resolution (DestinationEntryProvider)
 * - Navigation configuration (NavHostConfigProvider)
 * - Navigation execution (NavigatorFactory)
 */
@Module
class NavigationModule {

  /**
   * Provides the registry for route serializers.
   * All NavKeySerializerContributor implementations register their serializers here.
   */
  @Provides
  fun provideNavKeySerializerRegistry(
    contributors: Set<NavKeySerializerContributor>,
  ): NavKeySerializerRegistry {
    return object : NavKeySerializerRegistry {
      private val serializers = mutableMapOf<kotlin.reflect.KClass<*>, kotlinx.serialization.KSerializer<*>>()

      init {
        // Register all contributed serializers
        for (contributor in contributors) {
          contributor.register(this)
        }
      }

      override fun <T : NavKey> register(
        keyClass: kotlin.reflect.KClass<T>,
        serializer: kotlinx.serialization.KSerializer<T>,
      ) {
        serializers[keyClass] = serializer
      }

      fun getSerializers() = serializers
    }
  }

  /**
   * Provides the destination entry provider.
   * Aggregates all DestinationEntryContributor implementations.
   */
  @Provides
  fun provideDestinationEntryProvider(
    contributors: Set<DestinationEntryContributor>,
  ): DestinationEntryProvider {
    return DestinationEntryProvider { key ->
      contributors.firstOrNull { it.supports(key) }?.entryFor(key)
        ?: error("No contributor found for route: $key")
    }
  }

  /**
   * Provides the navigation host configuration.
   * Sets up the start route and serialization.
   */
  @Provides
  fun provideNavHostConfigProvider(
    startRouteProvider: StartRouteProvider,
    registry: NavKeySerializerRegistry,
  ): NavHostConfigProvider {
    return object : NavHostConfigProvider {
      override val startRoute: AppRoute = startRouteProvider.startRoute

      override fun createSavedStateConfiguration(): SavedStateConfiguration {
        return SavedStateConfiguration()  // Configure with serializers as needed
      }
    }
  }

  /**
   * Provides a factory for creating Navigator instances.
   * Handles navigation commands (navigate, replace, pop).
   */
  @Provides
  fun provideNavigatorFactory(): NavigatorFactory {
    return NavigatorFactory { backStack: NavBackStack<NavKey> ->
      SimpleNavigator(backStack)
    }
  }

  /**
   * Provides the default start route (AuthRoute).
   * Can be overridden by other modules or testing.
   */
  @Provides
  fun provideStartRouteProvider(): StartRouteProvider {
    return object : StartRouteProvider {
      override val startRoute: AppRoute = AuthRoute
    }
  }
}

/**
 * Simple Navigator implementation.
 * Executes navigation commands on the back stack.
 */
private class SimpleNavigator(
  private val backStack: NavBackStack<NavKey>,
) : Navigator {
  override fun navigate(route: AppRoute) {
    backStack.push(route)
  }

  override fun replace(route: AppRoute) {
    backStack.pop()
    backStack.push(route)
  }

  override fun pop(): Boolean {
    return backStack.pop()
  }
}
```

---

### Step 2: Recreate `AuthNavigationContributors.kt` in `feature/auth/ui`

**File**: `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt`

**Purpose**: Provide Auth-specific navigation contributions

**Key Change**: From `@ContributesIntoSet` to `@Module` + `@Provides`

```kotlin
package dev.rururu.cops.feature.auth.ui

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerRegistry
import katana.Module
import katana.Provides

/**
 * Provides navigation contributions for the Auth feature.
 *
 * In the old DI system, these used:
 *   @ContributesIntoSet(AppRootScope::class)
 *
 * In Katana, we use:
 *   @Module with @Provides methods
 *
 * Katana's processor automatically aggregates all @Module methods
 * across all modules, so no explicit set collection is needed.
 */
@Module
class AuthNavigationContributorsModule {

  /**
   * Provides the destination entry contributor for AuthRoute.
   * Maps AuthRoute → AuthScreen composable.
   */
  @Provides
  fun authDestinationEntryContributor(): DestinationEntryContributor =
    AuthDestinationEntryContributor

  /**
   * Provides the serializer contributor for AuthRoute.
   * Registers AuthRoute serializer for navigation state persistence.
   */
  @Provides
  fun authRouteSerializerContributor(): NavKeySerializerContributor =
    AuthRouteSerializerContributor
}

/**
 * Contributes the destination entry for AuthRoute.
 * Maps the AuthRoute navigation key to the AuthScreen composable.
 *
 * Old annotation: @ContributesIntoSet(AppRootScope::class)
 * New annotation: Provided via @Module @Provides
 */
object AuthDestinationEntryContributor : DestinationEntryContributor {
  override fun supports(key: NavKey): Boolean = key == AuthRoute

  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
}

/**
 * Contributes the serializer for AuthRoute.
 * Enables AuthRoute to be serialized/deserialized for navigation state persistence.
 *
 * Old annotation: @ContributesIntoSet(AppRootScope::class)
 * New annotation: Provided via @Module @Provides
 */
object AuthRouteSerializerContributor : NavKeySerializerContributor {
  override fun register(registry: NavKeySerializerRegistry) {
    registry.register(AuthRoute::class, AuthRoute.serializer())
  }
}
```

---

### Step 3: Create `AppNavigation.kt` in `composeApp`

**File**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/AppNavigation.kt`

**Purpose**: Render navigation host in the app

```kotlin
package dev.rururu.cops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import dev.rururu.cops.shared.navigation.api.NavHostConfigProvider
import katana.katanaInject

/**
 * The app's navigation host.
 *
 * This composable:
 * 1. Injects NavHostConfigProvider from Katana
 * 2. Creates a navigation back stack with the start route
 * 3. Renders the NavDisplay to show the current screen
 */
@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
  // Get navigation configuration from Katana component
  val configProvider: NavHostConfigProvider = katanaInject()

  // Remember the back stack (survives recomposition)
  val backStack = rememberNavBackStack(
    initialRoute = configProvider.startRoute,
    savedStateConfiguration = configProvider.createSavedStateConfiguration(),
  )

  // Display the current navigation entry
  NavDisplay(
    backStack = backStack,
    modifier = modifier,
  )
}
```

---

### Step 4: Update `App.kt` in `composeApp`

**File**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/App.kt`

**Change**: Add navigation host to the theme wrapper

**Before**:
```kotlin
@KatanaApp
@Composable
fun App(content: @Composable () -> Unit) {
  COpsTheme {
    content()
  }
}
```

**After**:
```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.rururu.cops.shared.components.ui.COpsTheme
import katana.KatanaApp

@KatanaApp
@Composable
fun App() {
  COpsTheme {
    AppNavigation()
  }
}
```

---

### Step 5: Verify `build.gradle.kts` Dependencies

#### `composeApp/build.gradle.kts` - Already Correct ✅

Check these lines exist (lines 72-76):
```kotlin
dependencies {
  add("kspCommonMainMetadata", projects.shared.katana.compiler)
  add("kspAndroid", projects.shared.katana.compiler)
  add("kspIosArm64", projects.shared.katana.compiler)
  add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

✅ Already present in your repo.

#### `feature/auth/ui/build.gradle.kts` - Already Correct ✅

Check lines 80-85:
```kotlin
dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    add("kspIosArm64", projects.shared.katana.compiler)
    add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

✅ Already present in your repo.

#### `feature/auth/impl/build.gradle.kts` - NEEDS UPDATE ⚠️

**Location**: Line after dependencies section

**Add**:
```kotlin
dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    add("kspIosArm64", projects.shared.katana.compiler)
    add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

**Reason**: Feature modules with `@Module` classes need KSP processor to be discovered and aggregated.

---

### Step 6: Unstage Deleted Files (Cleanup)

These are staged for deletion but we're replacing them:

```bash
git reset HEAD feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt
git reset HEAD composeApp/src/commonMain/kotlin/dev/rururu/cops/AppGraph.kt
git reset HEAD shared/di/annotations/build.gradle.kts
git reset HEAD shared/di/annotations/src/commonMain/kotlin/dev/rururu/cops/shared/di/annotations/Annotations.kt
git reset HEAD shared/di/compiler/build.gradle.kts
# ... etc (all the old DI files)
```

Or to unstage everything:
```bash
git reset HEAD
```

---

### Step 7: Build and Verify

```bash
# Clean build to regenerate everything
./gradlew clean build

# If successful, you should see:
# ✅ Katana processor running
# ✅ Code generation completing
# ✅ No compilation errors

# Check generated files
find . -path "*/generated/ksp/*/katana/generated/*" -name "*.kt"

# Should include:
# - Katana_App.kt
# - Katana_SingletonComponent.kt
# - Katana_SingletonComponentImpl.kt
```

---

### Step 8: Verify AuthRoute in Component

**Check**: Generated `Katana_SingletonComponent` should include navigation dependencies.

**Expected signature**:
```kotlin
interface Katana_SingletonComponent {
  fun navHostConfigProvider(): NavHostConfigProvider
  fun destinationEntryProvider(): DestinationEntryProvider
  fun navigatorFactory(): NavigatorFactory
  // ... other dependencies
}
```

**Verify AuthRoute is accessible**:
- `navHostConfigProvider()` → `startRoute: AppRoute` → `AuthRoute` ✅
- `destinationEntryProvider()` → can resolve `AuthRoute` ✅

---

## Checklist

### Before Building

- [ ] Created `composeApp/.../NavigationModule.kt`
  - [ ] Has `@Module` class
  - [ ] Has `@Provides` methods for:
    - [ ] `NavKeySerializerRegistry`
    - [ ] `DestinationEntryProvider`
    - [ ] `NavHostConfigProvider`
    - [ ] `NavigatorFactory`
    - [ ] `StartRouteProvider`

- [ ] Recreated `feature/auth/ui/.../AuthNavigationContributors.kt`
  - [ ] Has `AuthNavigationContributorsModule @Module` class
  - [ ] Has `@Provides` methods returning:
    - [ ] `DestinationEntryContributor` (→ `AuthDestinationEntryContributor`)
    - [ ] `NavKeySerializerContributor` (→ `AuthRouteSerializerContributor`)
  - [ ] Kept `AuthDestinationEntryContributor` object (unchanged logic)
  - [ ] Kept `AuthRouteSerializerContributor` object (unchanged logic)

- [ ] Created `composeApp/.../AppNavigation.kt`
  - [ ] Has `@Composable fun AppNavigation()`
  - [ ] Uses `katanaInject<NavHostConfigProvider>()`
  - [ ] Creates and renders `NavDisplay`

- [ ] Updated `composeApp/.../App.kt`
  - [ ] Removed `content` parameter
  - [ ] Added `AppNavigation()` call in theme
  - [ ] Still has `@KatanaApp` annotation

- [ ] Updated `feature/auth/impl/build.gradle.kts`
  - [ ] Added KSP processor dependencies (kspCommonMainMetadata, etc.)

### During Build

- [ ] `./gradlew clean build` succeeds
- [ ] No compilation errors
- [ ] Katana processor runs without errors

### After Build

- [ ] `Katana_App` generated (in `katana.generated` package)
- [ ] `Katana_SingletonComponent` generated
- [ ] `Katana_SingletonComponentImpl` generated with all providers
- [ ] `AuthRoute` appears in component's `startRoute`
- [ ] Navigation infrastructure complete

### Final Verification

- [ ] `MainActivity.kt` can find `Katana_App`
- [ ] App compiles and runs on Android
- [ ] App shows AuthScreen (start route)
- [ ] Navigation works (after implementing more routes)

---

## Dependency Graph (Should Form)

```
@KatanaApp App()
  ├─→ AppNavigation()
      ├─→ katanaInject<NavHostConfigProvider>()
      │   ├─→ NavigationModule.provideNavHostConfigProvider()
      │   ├─→ needs: StartRouteProvider
      │   │   └─→ NavigationModule.provideStartRouteProvider()
      │   │       └─→ AuthRoute ✅
      │   └─→ needs: NavKeySerializerRegistry
      │       └─→ NavigationModule.provideNavKeySerializerRegistry()
      │           └─→ needs: Set<NavKeySerializerContributor>
      │               └─→ AuthNavigationContributorsModule.authRouteSerializerContributor()
      │                   └─→ AuthRouteSerializerContributor ✅
      │
      └─→ NavDisplay(backStack)
          └─→ renders: Current route from AuthRoute
              └─→ needs: DestinationEntryProvider
                  └─→ NavigationModule.provideDestinationEntryProvider()
                      └─→ needs: Set<DestinationEntryContributor>
                          └─→ AuthNavigationContributorsModule.authDestinationEntryContributor()
                              └─→ AuthDestinationEntryContributor ✅
                              └─→ entryFor(AuthRoute)
                                  └─→ renders: AuthScreen ✅
```

---

## If Build Fails

### Error: "DestinationEntryContributor not found"

**Cause**: `AuthNavigationContributorsModule` not discovered

**Fix**:
1. Verify `feature/auth/ui/build.gradle.kts` has KSP processor
2. Ensure file is in `commonMain` (not platform-specific)
3. Run: `./gradlew --rerun-tasks build`

### Error: "NavKeySerializerRegistry can't be created"

**Cause**: Circular dependency or missing contributor set

**Fix**:
1. Check `Set<NavKeySerializerContributor>` injection
2. Verify `@Provides` method has correct signature
3. Katana may not be aggregating sets correctly - check Katana version

### Error: "Katana_App not found"

**Cause**: `@KatanaApp` not recognized

**Fix**:
1. Verify `App.kt` has `@KatanaApp` annotation
2. Verify `import katana.KatanaApp`
3. Clean: `./gradlew clean build`

### Error: "StartRoute not found"

**Cause**: `StartRouteProvider` not provided

**Fix**:
1. Verify `NavigationModule.provideStartRouteProvider()` exists
2. Ensure it returns `StartRouteProvider` (not `AuthRoute` directly)
3. Check return type matches interface signature

---

## Next Steps After Fix

Once `AuthRoute` appears in `KatanaComponent`:

1. **Test navigation**: Add navigation commands to `AuthScreen`
2. **Add more routes**: Create additional route types (e.g., `HomeRoute`)
3. **Create contributors**: Add providers for other routes
4. **Implement navigation**: Wire up navigation callbacks
5. **Add tests**: Test route serialization and navigation

---

## Reference Files

### What We're Implementing

```
shared/navigation/api/NavigationContract.kt
├─ interface NavKeySerializerContributor
├─ interface DestinationEntryContributor
├─ interface NavHostConfigProvider
├─ interface DestinationEntryProvider
├─ interface NavigatorFactory
└─ interface StartRouteProvider
```

### What Already Exists

```
composeApp/App.kt                    ← @KatanaApp
feature/auth/ui/AuthScreen.kt        ← @Screen(AuthRoute::class)
feature/auth/impl/SupabaseModule.kt  ← @Module (reference)
androidApp/MainActivity.kt           ← setContent { Katana_App(AuthRoute) }
```

### What We're Creating

```
composeApp/NavigationModule.kt       ← NEW: Provides nav infrastructure
composeApp/AppNavigation.kt          ← NEW: Renders nav display
feature/auth/ui/AuthNavigationContributorsModule.kt  ← RECREATE: Katana style
```

---

**Status After Completion**: ✅ `AuthRoute` will appear in generated `KatanaComponent`
