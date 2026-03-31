# AuthRoute & Navigation Contributors - Git History & Deletions

**Date**: March 30, 2026
**Scope**: Tracks all changes to navigation contributors and related DI files

---

## Git Commit Timeline

### Latest Commit: a9a49e3 (Mar 30, 2026)
**Message**: `build: remove jvm target from (most) multiplatform modules`

**Changed Files**:
- `build-logic/generators/src/main/java/.../ModuleGeneratorTask.kt`
- `feature/auth/api/build.gradle.kts`
- `feature/auth/impl/build.gradle.kts`
- `feature/auth/ui/build.gradle.kts`
- `icons/*/build.gradle.kts`
- `shared/components/*/build.gradle.kts`
- `shared/navigation/impl/build.gradle.kts`

**Note**: No auth contributor changes here.

---

### Commit: 2dc0c0c (Mar 27, 2026, 19:24:47)
**Message**: `refactor(di): replace metro with custom di implementation ♻️`

**Type**: MAJOR - Old DI → Custom DI Migration

**Key Changes to AuthRoute/NavigationContributors**:

```diff
-import dev.zacsweers.metro.AppScope
-import dev.zacsweers.metro.ContributesIntoSet
+import dev.rururu.cops.shared.di.annotations.ContributesIntoSet
+import dev.rururu.cops.shared.di.runtime.AppRootScope

-@ContributesIntoSet(AppScope::class)
+@ContributesIntoSet(AppRootScope::class)
 object AuthDestinationEntryContributor : DestinationEntryContributor {
   override fun supports(key: NavKey): Boolean = key == AuthRoute
   override fun entryFor(key: NavKey): NavEntry<NavKey> =
     NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
 }

-@ContributesIntoSet(AppScope::class)
+@ContributesIntoSet(AppRootScope::class)
 object AuthRouteSerializerContributor : NavKeySerializerContributor {
   override fun register(registry: NavKeySerializerRegistry) {
     registry.register(AuthRoute::class, AuthRoute.serializer())
   }
 }
```

**Status**: Still using old DI (just replaced Metro with internal custom DI)

**Files Modified**:
- `feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt`
- `shared/navigation/impl/src/commonMain/kotlin/.../NavigationWiring.kt`

---

### Commit: cd9dc81 (Mar 26, 2026, 06:13:48)
**Message**: `refactor(navigation): expose navigation components for DI wiring ✨`

**Type**: MINOR - Visibility changes

**Changes**:
```diff
 @ContributesIntoSet(AppScope::class)
-internal object AuthDestinationEntryContributor : DestinationEntryContributor {
+object AuthDestinationEntryContributor : DestinationEntryContributor {
   override fun supports(key: NavKey): Boolean = key == AuthRoute
   override fun entryFor(key: NavKey): NavEntry<NavKey> =
     NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
 }

 @ContributesIntoSet(AppScope::class)
-internal object AuthRouteSerializerContributor : NavKeySerializerContributor {
+object AuthRouteSerializerContributor : NavKeySerializerContributor {
   override fun register(registry: NavKeySerializerRegistry) {
     registry.register(AuthRoute::class, AuthRoute.serializer())
   }
 }
```

**Note**: Just removed `internal` visibility - made public for DI wiring.

---

### Commit: 170a143 (Mar 26, 2026, 05:54:44)
**Message**: `chore(navigation): wire up application graph and navigation host ✨`

**Type**: FEATURE - First navigation integration

**Created Files**:
- `feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt` 👈 **FIRST APPEARANCE**
- `shared/navigation/impl/src/commonMain/kotlin/.../BackStackNavigator.kt`
- `shared/navigation/impl/src/commonMain/kotlin/.../NavigationWiring.kt`
- `shared/navigation/impl/build.gradle.kts`

**File Creation** (full original content):
```kotlin
package dev.rururu.cops.feature.auth.ui

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerRegistry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet

@ContributesIntoSet(AppScope::class)
internal object AuthDestinationEntryContributor : DestinationEntryContributor {
  override fun supports(key: NavKey): Boolean = key == AuthRoute

  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
}

@ContributesIntoSet(AppScope::class)
internal object AuthRouteSerializerContributor : NavKeySerializerContributor {
  override fun register(registry: NavKeySerializerRegistry) {
    registry.register(AuthRoute::class, AuthRoute.serializer())
  }
}
```

---

## Current Staged Deletions

### File 1: `AuthNavigationContributors.kt`

**Path**: `feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt`

**Status**: ❌ **DELETED (staged)**

**Last Content** (from `HEAD`):
```kotlin
package dev.rururu.cops.feature.auth.ui

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import dev.rururu.cops.shared.di.annotations.ContributesIntoSet  // ❌ OLD
import dev.rururu.cops.shared.di.runtime.AppRootScope            // ❌ OLD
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

**Reason for Deletion**: Old DI annotations (`@ContributesIntoSet`) incompatible with Katana.

**When Deleted**: Last commit that would regenerate (not in visible history) - staged but not committed.

---

### File 2: `AppGraph.kt`

**Path**: `composeApp/src/commonMain/kotlin/dev/rururu/cops/AppGraph.kt`

**Status**: ❌ **DELETED (staged)**

**Last Content** (from `HEAD`):
```kotlin
package dev.rururu.cops

import dev.rururu.cops.shared.di.annotations.Component          // ❌ OLD
import dev.rururu.cops.shared.di.annotations.ContributesBinding // ❌ OLD
import dev.rururu.cops.shared.di.annotations.GraphRoot          // ❌ OLD
import dev.rururu.cops.shared.di.runtime.AppRootScope           // ❌ OLD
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

**Reason for Deletion**: Manual component definition incompatible with Katana auto-generation. Katana should auto-generate component implementations.

**When Deleted**: Last commit that would regenerate (not in visible history) - staged but not committed.

---

## Related Deleted Files (Also Staged)

These old DI framework files are staged for deletion:

### `shared/di/annotations/` (Entire Module)
- `build.gradle.kts`
- `src/commonMain/kotlin/dev/rururu/cops/shared/di/annotations/Annotations.kt`

**Defined**: Old annotations including:
- `@Component(scope)`
- `@Module`
- `@Provides`
- `@Binds`
- `@Inject`
- `@ContributesIntoSet(scope)` ❌ **THIS WAS USED BY AuthNavigationContributors**
- `@ContributesBinding(scope)` ❌ **THIS WAS USED BY AppGraph**
- `@Qualifier`, `@Named`, etc.

**Status**: Being removed (staged for deletion)

---

### `shared/di/compiler/` (Entire Module)
- `build.gradle.kts`
- `src/main/kotlin/dev/rururu/cops/shared/di/compiler/DiSymbolProcessorProvider.kt`
- `src/main/kotlin/dev/rururu/cops/shared/di/compiler/codegen/StaticGraphCodeGenerator.kt`
- `src/main/kotlin/dev/rururu/cops/shared/di/compiler/model/GraphIr.kt`
- `src/main/kotlin/dev/rururu/cops/shared/di/compiler/resolver/GraphResolver.kt`
- `src/main/kotlin/dev/rururu/cops/shared/di/compiler/validation/GraphValidator.kt`
- `src/main/resources/META-INF/services/com.google.devtools.ksp.processing.SymbolProcessorProvider`
- `src/test/kotlin/dev/rururu/cops/shared/di/compiler/codegen/StaticGraphCodeGeneratorTest.kt`
- `src/test/kotlin/dev/rururu/cops/shared/di/compiler/validation/GraphValidatorTest.kt`

**Defined**: Custom KSP processor for old DI framework

**Status**: Being removed (staged for deletion)

---

### `shared/di/runtime/` (Entire Module)
- `build.gradle.kts`
- `src/commonMain/kotlin/dev/rururu/cops/shared/di/runtime/AssistedArgs.kt`
- `src/commonMain/kotlin/dev/rururu/cops/shared/di/runtime/ScopeRuntime.kt`
- `src/commonMain/kotlin/dev/rururu/cops/shared/di/runtime/Scopes.kt` ❌ **DEFINED AppRootScope**
- `src/commonTest/kotlin/dev/rururu/cops/shared/di/runtime/ScopeRegistryTest.kt`

**Defined**: Runtime support for old DI, including:
- `AppRootScope` ❌ **USED BY DELETED AuthNavigationContributors**

**Status**: Being removed (staged for deletion)

---

### `shared/di/testing/` (Entire Module)
- `build.gradle.kts`
- `src/commonMain/kotlin/dev/rururu/cops/shared/di/testing/Testing.kt`

**Status**: Being removed (staged for deletion)

---

## Migration Chain

```
3 Commits Ago                  2 Commits Ago                 Now (Staged)
==================            ==============                ============

Metro DI Lib                  Custom DI (Internal)         Katana (New)
(removed)                     - @ContributesIntoSet        - @Module
                              - @Component                 - @Provides
                              - AppRootScope              - @KatanaApp
                                                           - @Screen
                                                           - @Inject
AuthNavigationContributors.kt AuthNavigationContributors.kt AppNavigationContributors.kt
  @ContributesIntoSet()         @ContributesIntoSet()       (NEEDS CREATION)
  AppScope                      AppRootScope                @Module + @Provides

AppGraph.kt                   AppGraph.kt                  (AUTO-GENERATED by Katana)
  @Component                    @Component                  (should NOT be manual)
  @ContributesBinding           @ContributesBinding
  Manual interface              Manual interface

                              shared/di/ modules           (SHOULD DELETE)
                              created for custom DI
```

---

## Files Using Deleted Annotations

### 1. Uses `@ContributesIntoSet(AppRootScope::class)`

| File | Class | Status |
|------|-------|--------|
| `feature/auth/ui/.../AuthNavigationContributors.kt` | `AuthDestinationEntryContributor` | 🗑️ Deleted |
| `feature/auth/ui/.../AuthNavigationContributors.kt` | `AuthRouteSerializerContributor` | 🗑️ Deleted |

### 2. Uses `@Component(AppRootScope::class)`

| File | Class | Status |
|------|-------|--------|
| `composeApp/.../AppGraph.kt` | `AppGraph` (interface) | 🗑️ Deleted |

### 3. Uses `@ContributesBinding(AppRootScope::class)`

| File | Class | Status |
|------|-------|--------|
| `composeApp/.../AppGraph.kt` | `DefaultStartRouteProvider` | 🗑️ Deleted |

---

## Migration Status by Module

### ✅ Fully Migrated to Katana

| Module | File | Status |
|--------|------|--------|
| `feature/auth/impl` | `SupabaseModule.kt` | Uses `@Module` + `@Provides` |
| `feature/auth/ui` | `AuthScreen.kt` | Uses `@Screen(AuthRoute::class)` + `katanaViewModel()` |
| `composeApp` | `App.kt` | Uses `@KatanaApp` |

### ⚠️ Partially Migrated

| Module | File | Issue |
|--------|------|-------|
| `composeApp` | `MainActivity.kt` | References `Katana_App` (not yet generated) |

### ❌ Not Yet Migrated / Missing

| Module | File | Issue |
|--------|------|-------|
| `feature/auth/ui` | `AuthNavigationContributors.kt` | DELETED, needs recreation with Katana |
| `composeApp` | `NavigationModule.kt` | MISSING (needs creation) |
| `composeApp` | `AppNavigation.kt` | MISSING (needs creation) |
| `feature/auth/impl` | `build.gradle.kts` | Missing KSP processor config |

---

## Commit Details for Each Deletion

### AuthNavigationContributors.kt Lifecycle

```
Commit 170a143 (Mar 26, 05:54:44)
  ├─ Author: Rushil Perera <pererarushil1940@gmail.com>
  ├─ Message: "chore(navigation): wire up application graph and navigation host ✨"
  ├─ Action: CREATED
  └─ Content: Metro DI with @ContributesIntoSet(AppScope::class)
                         ↓
Commit cd9dc81 (Mar 26, 06:13:48)
  ├─ Message: "refactor(navigation): expose navigation components for DI wiring ✨"
  ├─ Action: MODIFIED (visibility changes)
  └─ Changes: Removed `internal` keyword (made public)
                         ↓
Commit 2dc0c0c (Mar 27, 19:24:47)
  ├─ Message: "refactor(di): replace metro with custom di implementation ♻️"
  ├─ Action: MODIFIED (annotation migration)
  └─ Changes: Metro → Custom DI (@ContributesIntoSet(AppRootScope::class))
                         ↓
Current Status
  ├─ Action: STAGED FOR DELETION (not yet committed)
  └─ Reason: Old @ContributesIntoSet incompatible with Katana
```

---

## Navigation API Evolution

### AuthRoute Definition (Stable)

```
Commit 4c9da93 (Mar 26)
  ├─ File: shared/navigation/api/build.gradle.kts
  ├─ File: shared/navigation/api/src/commonMain/kotlin/.../NavigationContract.kt
  ├─ Action: CREATED
  └─ Content:
     interface AppRoute : NavKey
     @Serializable @SerialName("auth") data object AuthRoute : AppRoute
                              ↓
     (No changes since - STABLE)
```

### NavigationContract Interfaces (Stable)

All interface definitions in `NavigationContract.kt` have been stable since commit `4c9da93`:
- `NavKeySerializerContributor` ✅
- `DestinationEntryContributor` ✅
- `NavHostConfigProvider` ✅
- `DestinationEntryProvider` ✅
- `NavigatorFactory` ✅

---

## Timeline Summary

```
Mar 26, 05:54 - Created AuthNavigationContributors with Metro DI
Mar 26, 06:13 - Made contributors public
Mar 27, 19:24 - Migrated to custom internal DI (Metro → custom)
Mar 30, Now   - Staged for deletion (preparing for Katana migration)
            ↓
Needs         - Recreate with Katana patterns (@Module + @Provides)
            ↓
Expected      - Katana processor auto-generates all components
```

---

## Git Commands to Review

```bash
# View specific file history
git log --oneline -- feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt

# See full deletion diff
git show HEAD:feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt

# View what's staged for deletion
git status | grep deleted

# See the original Metro version
git show 170a143:feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt

# See the custom DI version (most recent before deletion)
git show 2dc0c0c:feature/auth/ui/src/commonMain/kotlin/dev/rururu/cops/feature/auth/ui/AuthNavigationContributors.kt
```

---

## Key Takeaway

The migration is **incomplete** because:

1. ✅ Katana framework introduced
2. ✅ Some modules migrated (SupabaseModule, AuthScreen)
3. ❌ Navigation infrastructure not migrated
4. ❌ Contributors deleted but not recreated with new patterns
5. ❌ Katana_App not generating (missing dependencies)

**To complete**: Create navigation modules and contributors using **Katana patterns** (`@Module`, `@Provides`).
