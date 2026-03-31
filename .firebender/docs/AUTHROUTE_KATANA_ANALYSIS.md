# AuthRoute & NavigationContract Contributors - Katana Integration Analysis

**Date**: March 30, 2026
**Status**: Incomplete migration from old DI to Katana
**Priority**: HIGH - Blocks generated `KatanaComponent` from appearing

---

## Executive Summary

The project is **mid-migration** from a custom DI framework to **Katana**. Key issue:

- **`AuthNavigationContributors.kt` is deleted but staged** ❌
- **`AppGraph.kt` is deleted but staged** ❌
- **No `@KatanaApp` annotated composable exists yet** ❌
- **`Katana_App` is expected but not being generated** ❌

The deleted files used **old DI annotations** (`@ContributesIntoSet`, `@Component`) that won't work with Katana. They need **complete rewrite** with **Katana patterns**.

---

## Current State Analysis

### 1. Deleted Files (Git Staged for Deletion)

#### `feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt`

**Status**: 🗑️ **DELETED (staged)**

**Last content** (from git HEAD):
```kotlin
package dev.rururu.cops.feature.auth.ui

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import dev.rururu.cops.shared.di.annotations.ContributesIntoSet  // ❌ OLD (being deleted)
import dev.rururu.cops.shared.di.runtime.AppRootScope          // ❌ OLD (being deleted)
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerRegistry

@ContributesIntoSet(AppRootScope::class)
object AuthDestinationEntryContributor : DestinationEntryContributor {
  override fun supports(key: NavKey): Boolean = key == AuthRoute
  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
}

@ContributesIntoSet(AppRootScope::class)
object AuthRouteSerializerContributor : NavKeySerializerContributor {
  override fun register(registry: NavKeySerializerRegistry) {
    registry.register(AuthRoute::class, AuthRoute.serializer())
  }
}
```

**Why deleted**: Old framework (`@ContributesIntoSet`) incompatible with Katana.

**What it provided**:
- **Destination routing**: Maps `AuthRoute` → `AuthScreen` composable
- **Serialization**: Registers `AuthRoute` serializer for navigation persistence
- **Multi-binding contribution**: Added to app-level set of contributors

---

#### `composeApp/src/commonMain/kotlin/dev/rururu/cops/AppGraph.kt`

**Status**: 🗑️ **DELETED (staged)**

**Last content**:
```kotlin
package dev.rururu.cops

import dev.rururu.cops.shared.di.annotations.Component       // ❌ OLD
import dev.rururu.cops.shared.di.annotations.ContributesBinding  // ❌ OLD
import dev.rururu.cops.shared.di.annotations.GraphRoot      // ❌ OLD
import dev.rururu.cops.shared.di.runtime.AppRootScope      // ❌ OLD
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryProvider
import dev.rururu.cops.shared.navigation.api.NavHostConfigProvider
import dev.rururu.cops.shared.navigation.api.NavigatorFactory
import dev.rururu.cops.shared.navigation.api.StartRouteProvider

@GraphRoot
@Component(AppRootScope::class)
internal interface AppGraph {
  val hostConfigProvider: NavHostConfigProvider
  val destinationEntryProvider: DestinationEntryProvider
  val navigatorFactory: NavigatorFactory
}

internal data class AppGraphImpl(
  override val hostConfigProvider: NavHostConfigProvider,
  override val destinationEntryProvider: DestinationEntryProvider,
  override val navigatorFactory: NavigatorFactory,
) : AppGraph

@ContributesBinding(AppRootScope::class)
internal object DefaultStartRouteProvider : StartRouteProvider {
  override val startRoute = AuthRoute
}
```

**Why deleted**: Manual component definition incompatible with Katana auto-generation.

---

### 2. Current Active Files

#### `composeApp/src/commonMain/kotlin/dev/rururu/cops/App.kt`

**Status**: ✅ **EXISTS** (already migrated to Katana)

```kotlin
import katana.KatanaApp

@KatanaApp
@Composable
fun App(content: @Composable () -> Unit) {
  COpsTheme {
    content()
  }
}
```

**Issue**: This is **partial**. It's decorated with `@KatanaApp` but:
- Doesn't provide navigation host
- Doesn't wire navigation routes
- Just wraps theme

#### `feature/auth/ui/src/commonMain/kotlin/.../AuthScreen.kt`

**Status**: ✅ **EXISTS** (already migrated to Katana)

```kotlin
import katana.Screen
import katana.katanaViewModel

@Composable
@Screen(navKey = AuthRoute::class)  // ✅ NEW (Katana pattern)
fun AuthScreen(modifier: Modifier = Modifier, viewModel: AuthViewModel = katanaViewModel()) {
  AuthScreenContent(...)
}
```

**Issue**: Uses `@Screen` annotation but no navigation host provider.

---

#### `androidApp/src/main/kotlin/dev/rururu/cops/MainActivity.kt`

**Status**: ✅ **EXISTS** (expects `Katana_App` generation)

```kotlin
import katana.generated.Katana_App

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    setContent { Katana_App(AuthRoute) }  // ❌ Expects generated class
  }
}
```

**Issue**: Imports `Katana_App` from `katana.generated` but this **doesn't exist** yet.

---

#### `feature/auth/impl/src/commonMain/kotlin/.../SupabaseModule.kt`

**Status**: ✅ **EXISTS** (already migrated to Katana)

```kotlin
import katana.Module
import katana.Provides

@Module
object SupabaseModule {
  @Provides
  fun provideSupabaseClient(): SupabaseClient {
    return createSupabaseClient(...)
  }
}
```

**Status**: ✅ Using Katana annotations correctly!

---

### 3. Navigation Contracts (Still Active)

#### `shared/navigation/api/src/commonMain/kotlin/.../NavigationContract.kt`

**Status**: ✅ **EXISTS**

```kotlin
interface AppRoute : NavKey
@Serializable @SerialName("auth") data object AuthRoute : AppRoute

fun interface NavKeySerializerContributor {
  fun register(registry: NavKeySerializerRegistry)
}

interface DestinationEntryContributor {
  fun supports(key: NavKey): Boolean
  fun entryFor(key: NavKey): NavEntry<NavKey>
}

interface DestinationEntryProvider {
  fun entryFor(key: NavKey): NavEntry<NavKey>
}
```

**Status**: ✅ These interfaces are still used but need new **implementations** using Katana patterns.

---

## What Needs to Be Implemented for `AuthRoute` to Appear in `KatanaComponent`

### Problem Chain

1. ❌ **No `@KatanaApp` composable with navigation host**
   - `App.kt` has `@KatanaApp` but only wraps theme
   - No actual navigation content/host

2. ❌ **No module providing navigation dependencies**
   - Old `AppGraph.kt` was deleted
   - No Katana `@Module` provides `NavHostConfigProvider`, `DestinationEntryProvider`, `NavigatorFactory`

3. ❌ **No destination entry registration**
   - Old `AuthDestinationEntryContributor` was deleted
   - No new implementation with Katana patterns

4. ❌ **No route serializer registration**
   - Old `AuthRouteSerializerContributor` was deleted
   - `AuthRoute` can't be serialized/deserialized without registration

5. ❌ **Missing KatanaComponent generation**
   - `Katana_App` composable not generated
   - Expected in `katana.generated` package

---

## What `AuthRoute` Needs to Appear in Generated `KatanaComponent`

### Solution Path

#### Step 1: Create Navigation Host Wrapper (Replaces Old `App.kt` Approach)

**File**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/AppNavigation.kt` (NEW)

```kotlin
package dev.rururu.cops

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.ui.NavDisplay
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.Navigator
import dev.rururu.cops.shared.navigation.api.NavHostConfigProvider
import katana.katanaInject

@Composable
fun NavigationHost(modifier: Modifier = Modifier) {
  val configProvider: NavHostConfigProvider = katanaInject()
  val backStack = NavBackStack(configProvider.startRoute)
  // Render NavDisplay with backStack
  NavDisplay(backStack, modifier)
}
```

#### Step 2: Create Navigation Module (Provides Dependencies)

**File**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/NavigationModule.kt` (NEW)

```kotlin
package dev.rururu.cops

import katana.Module
import katana.Provides
import dev.rururu.cops.shared.navigation.api.*
import dev.rururu.cops.shared.navigation.impl.NavigationWiring

@Module
class NavigationModule {
  @Provides
  fun provideNavHostConfigProvider(
    // Inject contributors from Katana set
  ): NavHostConfigProvider {
    return NavigationWiring.createNavHostConfig()
  }

  @Provides
  fun provideDestinationEntryProvider(
    // Inject contributors from Katana set
  ): DestinationEntryProvider {
    return NavigationWiring.createDestinationProvider()
  }

  @Provides
  fun provideNavigatorFactory(): NavigatorFactory {
    return NavigatorFactory { backStack ->
      NavigationWiring.createNavigator(backStack)
    }
  }
}
```

#### Step 3: Recreate Navigation Contributors with Katana Pattern

**File**: `feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt` (RE-CREATE)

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

// ✅ NEW: Katana module for auth navigation contributions
@Module
class AuthNavigationModule {
  @Provides
  fun authDestinationEntryContributor(): DestinationEntryContributor =
    AuthDestinationEntryContributor

  @Provides
  fun authRouteSerializerContributor(): NavKeySerializerContributor =
    AuthRouteSerializerContributor
}

// ✅ Keep as objects (no @ContributesIntoSet needed with Katana)
object AuthDestinationEntryContributor : DestinationEntryContributor {
  override fun supports(key: NavKey): Boolean = key == AuthRoute

  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
}

object AuthRouteSerializerContributor : NavKeySerializerContributor {
  override fun register(registry: NavKeySerializerRegistry) {
    registry.register(AuthRoute::class, AuthRoute.serializer())
  }
}
```

#### Step 4: Update `App.kt` to Render Navigation

**File**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/App.kt` (UPDATE)

```kotlin
package dev.rururu.cops

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.rururu.cops.shared.components.ui.COpsTheme
import katana.KatanaApp

@KatanaApp
@Composable
fun App() {  // Remove content parameter
  COpsTheme {
    NavigationHost()  // Render actual navigation
  }
}
```

#### Step 5: Build & Generate

Run:
```bash
./gradlew clean build
```

**Expected output**:
- ✅ `katana.generated.Katana_App` composable generated
- ✅ `Katana_SingletonComponent` generated with all navigation dependencies
- ✅ `AuthRoute` accessible via component injection

---

## File Mapping

### Deleted Files (Must Recreate with Katana)

| File | Status | Issue | Solution |
|------|--------|-------|----------|
| `feature/auth/ui/.../AuthNavigationContributors.kt` | 🗑️ Staged delete | Old `@ContributesIntoSet` | Recreate with Katana `@Module` + `@Provides` |
| `composeApp/.../AppGraph.kt` | 🗑️ Staged delete | Manual `@Component` | Delete (auto-generated by Katana) |

### Existing Files (Already Katana-Ready)

| File | Status | Notes |
|------|--------|-------|
| `composeApp/.../App.kt` | ✅ Exists | Has `@KatanaApp` but incomplete |
| `feature/auth/ui/.../AuthScreen.kt` | ✅ Exists | Has `@Screen(AuthRoute::class)` ✅ |
| `feature/auth/impl/.../SupabaseModule.kt` | ✅ Exists | Has `@Module` + `@Provides` ✅ |
| `shared/navigation/api/.../NavigationContract.kt` | ✅ Exists | Interfaces still valid |
| `androidApp/.../MainActivity.kt` | ✅ Exists | References `Katana_App` (waiting) |

### Files to Create

| File | Purpose | Priority |
|------|---------|----------|
| `composeApp/.../NavigationModule.kt` | Provide navigation dependencies | HIGH |
| `composeApp/.../AppNavigation.kt` | Navigation host wrapper | HIGH |
| `feature/auth/ui/.../AuthNavigationContributors.kt` | Auth route & serializer | HIGH |
| `feature/auth/impl/.../build.gradle.kts` | Add KSP processor wiring | MEDIUM |

---

## References

### NavigationContract Interfaces Still Used

**Location**: `shared/navigation/api/src/commonMain/kotlin/.../NavigationContract.kt`

```kotlin
interface NavKeySerializerContributor {
  fun register(registry: NavKeySerializerRegistry)
}

interface DestinationEntryContributor {
  fun supports(key: NavKey): Boolean
  fun entryFor(key: NavKey): NavEntry<NavKey>
}

interface StartRouteProvider {
  val startRoute: AppRoute
}

interface NavHostConfigProvider {
  val startRoute: AppRoute
  fun createSavedStateConfiguration(): SavedStateConfiguration
}

interface DestinationEntryProvider {
  fun entryFor(key: NavKey): NavEntry<NavKey>
}

interface NavigatorFactory {
  fun create(backStack: NavBackStack<NavKey>): Navigator
}
```

All these need **new implementations** using Katana patterns (via `@Module` + `@Provides`).

---

## Git Status Summary

### Staged for Deletion (❌)

```
deleted:    feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt
deleted:    composeApp/src/commonMain/kotlin/dev/rururu/cops/AppGraph.kt
deleted:    shared/di/annotations/build.gradle.kts
deleted:    shared/di/annotations/src/commonMain/kotlin/dev/rururu/cops/shared/di/annotations/Annotations.kt
deleted:    shared/di/compiler/build.gradle.kts
deleted:    shared/di/compiler/src/main/kotlin/dev/rururu/cops/shared/di/compiler/DiSymbolProcessorProvider.kt
```

### Migration Incomplete

The project is **stuck between frameworks**:
- ✅ `@KatanaApp` annotation in place
- ✅ Katana modules created (`SupabaseModule`)
- ✅ Navigation routes defined (`AuthRoute`, `@Screen`)
- ❌ Navigation infrastructure not wired (no module providing nav dependencies)
- ❌ `AuthRoute` contributor missing (deleted, not recreated)
- ❌ `Katana_App` not generating (missing complete module setup)

---

## Next Steps

### Immediate Actions (Blocking)

1. **Unstage deletions** (prepare for cleanup):
   ```bash
   git reset HEAD feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt
   git reset HEAD composeApp/src/commonMain/kotlin/dev/rururu/cops/AppGraph.kt
   ```

2. **Create `NavigationModule.kt`** in `composeApp`
   - Provide all navigation interfaces using wired dependencies

3. **Recreate `AuthNavigationContributors.kt`** in `feature/auth/ui`
   - Use Katana `@Module` + `@Provides` pattern
   - Keep contributor objects, just change annotation style

4. **Update `App.kt`** in `composeApp`
   - Complete navigation host integration

5. **Build and validate**:
   ```bash
   ./gradlew clean build
   ```

### Post-Migration Tasks

- Remove old DI framework modules (`shared/di/*`)
- Update other feature modules to Katana patterns
- Add integration tests for Katana component generation
- Document Katana patterns in project README

---

## Key Takeaway

**`AuthRoute` won't appear in generated `KatanaComponent` because:**

1. **No module provides navigation dependencies** → `NavHostConfigProvider` undefined
2. **No contributor registers auth route** → `AuthRoute` not included in destination providers
3. **Contributor was deleted but not recreated** → Navigation infrastructure incomplete

**Fix**: Recreate navigation infrastructure using **Katana patterns** (`@Module` + `@Provides` instead of `@ContributesIntoSet`).
