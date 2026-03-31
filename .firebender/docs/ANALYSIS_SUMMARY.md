# AuthRoute & NavigationContract Analysis - Complete Summary

**Date**: March 30, 2026
**Analysis Scope**: All references/usages of `AuthRoute` and `NavigationContract` contributors
**Status**: **ANALYSIS COMPLETE** ✅

---

## Quick Answer

### Why doesn't AuthRoute appear in generated KatanaComponent?

**Because the navigation infrastructure that provides it was deleted and not recreated with Katana patterns.**

### What's deleted?

1. **`feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt`** (staged for deletion)
   - Contains: `AuthDestinationEntryContributor` (maps AuthRoute → AuthScreen)
   - Contains: `AuthRouteSerializerContributor` (registers AuthRoute serializer)
   - Used: Old `@ContributesIntoSet(AppRootScope::class)` annotation (incompatible with Katana)

2. **`composeApp/src/commonMain/kotlin/.../AppGraph.kt`** (staged for deletion)
   - Contains: `AppGraph` component interface
   - Used: Old `@Component` and `@ContributesBinding` annotations (incompatible with Katana)

### What needs to be created?

**3 new files** using **Katana patterns**:

1. **`composeApp/src/commonMain/kotlin/dev/rururu/cops/NavigationModule.kt`** (NEW)
   - `@Module` class providing all navigation infrastructure
   - Provides: `NavHostConfigProvider`, `DestinationEntryProvider`, `NavigatorFactory`, etc.

2. **`feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributorsModule.kt`** (RECREATE)
   - `@Module` class with `@Provides` methods
   - Provides: `AuthDestinationEntryContributor`, `AuthRouteSerializerContributor`

3. **`composeApp/src/commonMain/kotlin/dev/rururu/cops/AppNavigation.kt`** (NEW)
   - `@Composable` function rendering the navigation host
   - Displays the current screen based on navigation state

---

## Complete File Reference Map

### AuthRoute Usages (All Locations)

| # | File | Line | Usage | Status |
|---|------|------|-------|--------|
| 1 | `shared/navigation/api/NavigationContract.kt` | 12 | **Definition**: `@Serializable @SerialName("auth") data object AuthRoute : AppRoute` | ✅ Active |
| 2 | `feature/auth/ui/AuthScreen.kt` | 32 | **Import**: `import dev.rururu.cops.shared.navigation.api.AuthRoute` | ✅ Active |
| 3 | `feature/auth/ui/AuthScreen.kt` | 37 | **Annotation**: `@Screen(navKey = AuthRoute::class)` | ✅ Active |
| 4 | `androidApp/MainActivity.kt` | 7 | **Import**: `import dev.rururu.cops.shared.navigation.api.AuthRoute` | ✅ Active |
| 5 | `androidApp/MainActivity.kt` | 20 | **Parameter**: `setContent { Katana_App(AuthRoute) }` | ⚠️ Blocked (Katana_App doesn't exist) |
| 6 | `shared/navigation/api/NavKeySerializerContributorTest.kt` | 20, 30, 34, 36-37, 43, 50-51, 65-66, 73, 77, 83, 93 | **Test usage**: Serialization, routing, navigation tests | ✅ Tests pass |
| 7 | `shared/navigation/api/NavigationContractTest.kt` | 9 | **Test**: `assertEquals(AuthRoute, AuthRoute)` | ✅ Tests pass |
| 8 | `DI_MIGRATION_SUMMARY.md` | 208 | **Documentation**: References `AuthRouteSerializerContributor` as missing | 📋 Docs |

---

### NavigationContract Interfaces & Implementations

#### Active Interfaces (Still Valid)

| Interface | File | Line | Status | Has Implementation? |
|-----------|------|------|--------|-------------------|
| `AppRoute` | `shared/navigation/api/NavigationContract.kt` | 10 | ✅ Active | Yes: `AuthRoute` |
| `AuthRoute` | `shared/navigation/api/NavigationContract.kt` | 12 | ✅ Active | N/A (data object) |
| `Navigator` | `shared/navigation/api/NavigationContract.kt` | 14-20 | ✅ Active | ❌ Missing |
| `NavKeySerializerContributor` | `shared/navigation/api/NavigationContract.kt` | 22-24 | ✅ Active | ❌ Deleted: `AuthRouteSerializerContributor` |
| `NavKeySerializerRegistry` | `shared/navigation/api/NavigationContract.kt` | 26-31 | ✅ Active | ❌ Missing |
| `StartRouteProvider` | `shared/navigation/api/NavigationContract.kt` | 33-35 | ✅ Active | ❌ Missing |
| `NavHostConfigProvider` | `shared/navigation/api/NavigationContract.kt` | 37-41 | ✅ Active | ❌ Missing |
| `DestinationEntryProvider` | `shared/navigation/api/NavigationContract.kt` | 43-45 | ✅ Active | ❌ Missing |
| `DestinationEntryContributor` | `shared/navigation/api/NavigationContract.kt` | 47-51 | ✅ Active | ❌ Deleted: `AuthDestinationEntryContributor` |
| `NavigatorFactory` | `shared/navigation/api/NavigationContract.kt` | 53-55 | ✅ Active | ❌ Missing |

---

### Deleted Contributor Classes

#### 1. AuthDestinationEntryContributor

**File**: `feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt` (🗑️ STAGED DELETE)

**Git History**:
- Created: Commit 170a143 (Mar 26, 05:54)
- Modified: Commit cd9dc81 (Mar 26, 06:13) - visibility change
- Modified: Commit 2dc0c0c (Mar 27, 19:24) - Metro → Custom DI
- Deleted: Current (staged)

**Last Implementation**:
```kotlin
@ContributesIntoSet(AppRootScope::class)  // ❌ OLD (will be deleted)
object AuthDestinationEntryContributor : DestinationEntryContributor {
  override fun supports(key: NavKey): Boolean = key == AuthRoute
  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
}
```

**Replacement Pattern** (Katana):
```kotlin
@Module
class AuthNavigationContributorsModule {
  @Provides
  fun authDestinationEntryContributor(): DestinationEntryContributor =
    AuthDestinationEntryContributor
}

object AuthDestinationEntryContributor : DestinationEntryContributor {
  // Same implementation
}
```

---

#### 2. AuthRouteSerializerContributor

**File**: `feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt` (🗑️ STAGED DELETE)

**Last Implementation**:
```kotlin
@ContributesIntoSet(AppRootScope::class)  // ❌ OLD (will be deleted)
object AuthRouteSerializerContributor : NavKeySerializerContributor {
  override fun register(registry: NavKeySerializerRegistry) {
    registry.register(AuthRoute::class, AuthRoute.serializer())
  }
}
```

**Replacement Pattern** (Katana):
```kotlin
@Module
class AuthNavigationContributorsModule {
  @Provides
  fun authRouteSerializerContributor(): NavKeySerializerContributor =
    AuthRouteSerializerContributor
}

object AuthRouteSerializerContributor : NavKeySerializerContributor {
  // Same implementation
}
```

---

### Missing Provider Implementations

| Class | Interface | Purpose | Location | Status |
|-------|-----------|---------|----------|--------|
| `NavKeySerializerRegistryImpl` | `NavKeySerializerRegistry` | Collects route serializers | Should be in `composeApp/NavigationModule.kt` | 🗑️ Missing |
| `DestinationEntryProviderImpl` | `DestinationEntryProvider` | Provides screens for routes | Should be in `composeApp/NavigationModule.kt` | 🗑️ Missing |
| `NavHostConfigProviderImpl` | `NavHostConfigProvider` | Navigation host config | Should be in `composeApp/NavigationModule.kt` | 🗑️ Missing |
| `SimpleNavigator` | `Navigator` | Route navigation executor | Should be in `composeApp/NavigationModule.kt` | 🗑️ Missing |
| `DefaultStartRouteProvider` | `StartRouteProvider` | Start route (AuthRoute) | Should be in `composeApp/NavigationModule.kt` | 🗑️ Missing |

---

### Files Currently Using Katana (Partial Migration)

| Module | File | Status | Katana Usage |
|--------|------|--------|--------------|
| `composeApp` | `App.kt` | ⚠️ Incomplete | `@KatanaApp` (but no navigation) |
| `feature/auth/ui` | `AuthScreen.kt` | ✅ Complete | `@Screen(AuthRoute::class)` + `katanaViewModel()` |
| `feature/auth/impl` | `SupabaseModule.kt` | ✅ Complete | `@Module` + `@Provides` |
| `androidApp` | `MainActivity.kt` | ⚠️ Incomplete | References `Katana_App` (not generated) |

---

## Migration Status

### Old DI Framework (Being Removed)

**Modules**: `shared/di/*` (all staged for deletion)

**Annotations Being Deleted**:
- `@Component(scope)` ❌
- `@Module` (old version) ❌
- `@Provides` (old version) ❌
- `@ContributesIntoSet(scope)` ❌ **USED BY: AuthNavigationContributors**
- `@ContributesBinding(scope)` ❌ **USED BY: AppGraph**
- `@GraphRoot` ❌
- etc.

**Scopes Being Deleted**:
- `AppRootScope` ❌ **USED BY: AuthNavigationContributors, AppGraph**
- Other custom scopes ❌

---

### New Katana Framework (Being Adopted)

**Modules**: `shared/katana/*` (all active)

**Annotations Available**:
- `@Module` ✅ (NEW)
- `@Provides` ✅ (NEW)
- `@Inject` ✅
- `@InstallIn` ✅
- `@KatanaApp` ✅ (USED BY: App.kt)
- `@Screen` ✅ (USED BY: AuthScreen.kt)
- `@KatanaViewModel` ✅

**Runtime APIs Available**:
- `katanaInject<T>()` ✅ (USED BY: AuthScreen.kt)
- `katanaViewModel<T>()` ✅ (USED BY: AuthScreen.kt)
- `KatanaComponent` ✅
- `LocalKatanaComponent` ✅

---

## Dependency Chain - Why AuthRoute Isn't Generated

```
KatanaComponent Generation
│
└─→ BLOCKED: NavHostConfigProvider not provided
    ├─→ BLOCKED: NavigationModule doesn't exist
    │   └─→ NEEDS: @Module class with @Provides methods
    │
    ├─→ BLOCKED: NavKeySerializerRegistry not provided
    │   └─→ BLOCKED: AuthRouteSerializerContributor missing
    │       └─→ BLOCKED: AuthNavigationContributorsModule doesn't exist
    │           └─→ NEEDS: @Module with @Provides authRouteSerializerContributor()
    │
    ├─→ BLOCKED: DestinationEntryProvider not provided
    │   └─→ BLOCKED: AuthDestinationEntryContributor missing
    │       └─→ BLOCKED: AuthNavigationContributorsModule doesn't exist
    │           └─→ NEEDS: @Module with @Provides authDestinationEntryContributor()
    │
    └─→ BLOCKED: NavigatorFactory not provided
        └─→ NEEDS: @Module with @Provides navigatorFactory()

RESULT: Katana_App not generated
        └─→ MainActivity.kt fails to compile
            └─→ Cannot find import katana.generated.Katana_App
```

---

## What Needs to Be Done (Priority Order)

### 🔴 CRITICAL (Blocks compilation)

1. **Create `NavigationModule.kt`** in `composeApp`
   - Provide all navigation infrastructure
   - Make KatanaComponent complete

2. **Recreate `AuthNavigationContributors.kt`** in `feature/auth/ui`
   - Use Katana `@Module` + `@Provides` pattern
   - Register Auth route & serializer

3. **Create `AppNavigation.kt`** in `composeApp`
   - Render navigation host
   - Display screens based on routes

### 🟡 HIGH (Blocks full functionality)

4. **Update `App.kt`** in `composeApp`
   - Call `AppNavigation()` instead of just theme
   - Complete the app structure

### 🟠 MEDIUM (Cleanup)

5. **Update `build.gradle.kts`** in `feature/auth/impl`
   - Add KSP processor wiring
   - Allow module discovery

6. **Unstage old framework deletions**
   - `shared/di/*` modules will be removed later

---

## Files to Read/Reference

### Documentation Created in This Analysis

| File | Purpose | Read Time |
|------|---------|-----------|
| **`AUTHROUTE_KATANA_ANALYSIS.md`** | Deep dive: What's deleted, what's missing, why | 15 min |
| **`AUTHROUTE_USAGES_SUMMARY.md`** | Complete reference: Every usage of AuthRoute | 10 min |
| **`AUTHROUTE_IMPLEMENTATION_GUIDE.md`** | Step-by-step: How to fix it | 20 min |
| **`MIGRATION_GIT_HISTORY.md`** | Git history: How we got here | 10 min |
| **`ANALYSIS_SUMMARY.md`** | This file: Executive summary | 5 min |

### Implementation Guide

**Start with**: `AUTHROUTE_IMPLEMENTATION_GUIDE.md` (Step 1-8)

### Deep Dive

**If you want to understand why**: `AUTHROUTE_KATANA_ANALYSIS.md`

### Verification

**To verify you got it right**: `AUTHROUTE_USAGES_SUMMARY.md` (Quick Checklist)

---

## Expected Result After Fix

```kotlin
// In generated Katana_SingletonComponent:
interface Katana_SingletonComponent : KatanaComponent {
  fun navHostConfigProvider(): NavHostConfigProvider
  fun destinationEntryProvider(): DestinationEntryProvider
  fun navigatorFactory(): NavigatorFactory
  fun suprabaseClient(): SupabaseClient
  // ... other dependencies
}

// NavHostConfigProvider provides:
//   startRoute: AppRoute = AuthRoute ✅

// DestinationEntryProvider can resolve:
//   AuthRoute → AuthScreen ✅

// Navigation serializer can serialize:
//   AuthRoute (registered by AuthRouteSerializerContributor) ✅
```

---

## Key Statistics

### Code Analysis

- **Total AuthRoute usages**: 8 (3 active code, 3 tests, 2 imports)
- **NavigationContract interfaces**: 10 (all defined, 2 have implementations, 8 missing)
- **Deleted contributors**: 2 (`AuthDestinationEntryContributor`, `AuthRouteSerializerContributor`)
- **Missing modules**: 1 (`NavigationModule`)
- **Missing composables**: 1 (`AppNavigation`)
- **Partially migrated files**: 2 (`App.kt`, `MainActivity.kt`)
- **Fully migrated files**: 2 (`AuthScreen.kt`, `SupabaseModule.kt`)

### Git History

- **Commits touching AuthRoute contributors**: 4
  - 170a143: Creation
  - cd9dc81: Visibility refactor
  - 2dc0c0c: Metro → Custom DI
  - Current: Staged deletion

- **Time span**: Mar 26 - Mar 30 (4 days)

---

## Success Criteria

✅ **Complete when**:

1. `./gradlew clean build` succeeds with no errors
2. `Katana_App` appears in generated code (check `build/generated/ksp/metadata/commonMain/kotlin/katana/generated/`)
3. `MainActivity.kt` compiles (can find `Katana_App`)
4. App launches and shows `AuthScreen` as start destination
5. No missing dependency errors in Katana component

---

## Summary

| Item | Status | Impact |
|------|--------|--------|
| **AuthRoute definition** | ✅ Active | Works fine |
| **@Screen annotation** | ✅ Active | Works fine |
| **Navigation contributor** | 🗑️ Deleted | **BLOCKS** KatanaComponent |
| **Navigation infrastructure** | 🗑️ Missing | **BLOCKS** KatanaComponent |
| **Katana_App generation** | 🗑️ Blocked | **BLOCKS** app startup |
| **Navigation module** | 🗑️ Missing | **MUST CREATE** |
| **Auth contributors module** | 🗑️ Missing | **MUST RECREATE** |

**Time to Fix**: ~30-45 minutes following `AUTHROUTE_IMPLEMENTATION_GUIDE.md`

---

## Questions Answered

### ❓ Are there usages of AuthRoute?

✅ **Yes**: 8 usages found across 6 files (3 active, 3 tests, 2 imports)

### ❓ Which NavigationContract contributors are missing?

✅ **Found**:
- 2 deleted contributors (`AuthDestinationEntryContributor`, `AuthRouteSerializerContributor`)
- 5 missing provider implementations

### ❓ What needs to be implemented for AuthRoute to appear in KatanaComponent?

✅ **Found**:
- 1 module to create (`NavigationModule`)
- 1 module to recreate (`AuthNavigationContributorsModule`)
- 1 composable to create (`AppNavigation`)
- 1 file to update (`App.kt`)

### ❓ Which deleted files have migrations docs?

✅ **Found**:
- `DI_MIGRATION_SUMMARY.md` - Documents the migration
- `KATANA_*` docs - Explain Katana patterns
- Git history shows exact changes

---

**Analysis Complete** ✅
