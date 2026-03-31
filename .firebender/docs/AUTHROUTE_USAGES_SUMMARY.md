# AuthRoute & NavigationContract - Usages Reference Map

**Generated**: March 30, 2026

---

## AuthRoute - All Usages

### 1. **Definition**
- **File**: `shared/navigation/api/src/commonMain/kotlin/.../NavigationContract.kt:12`
- **Code**: `@Serializable @SerialName("auth") data object AuthRoute : AppRoute`
- **Status**: ✅ Active and correct

### 2. **Test - NavKeySerializerContributor Test**
- **File**: `shared/navigation/api/src/commonTest/kotlin/.../NavKeySerializerContributorTest.kt`
- **Usage**: Testing route serialization, backstack management, and navigator
- **Lines**: 20, 30, 34, 36-37, 43, 50-51, 65-66, 73, 77, 83, 93
- **Status**: ✅ Tests verify serialization and routing work

### 3. **Test - NavigationContract Test**
- **File**: `shared/navigation/api/src/commonTest/kotlin/.../NavigationContractTest.kt:9`
- **Usage**: `assertEquals(AuthRoute, AuthRoute)` - equality test
- **Status**: ✅ Trivial test verifies data object works

### 4. **AuthScreen - Route Annotation**
- **File**: `feature/auth/ui/src/commonMain/kotlin/.../AuthScreen.kt:32`
- **Import**: `import dev.rururu.cops.shared.navigation.api.AuthRoute`
- **Usage Line 37**: `@Screen(navKey = AuthRoute::class)`
- **Status**: ✅ Uses Katana `@Screen` annotation with `AuthRoute::class`
- **Impact**: Marks screen as navigable target, but needs contributor to register

### 5. **MainActivity - Navigation Parameter**
- **File**: `androidApp/src/main/kotlin/dev/rururu/cops/MainActivity.kt:7`
- **Import**: `import dev.rururu.cops.shared.navigation.api.AuthRoute`
- **Usage Line 20**: `setContent { Katana_App(AuthRoute) }`
- **Status**: ⚠️ References `AuthRoute` as start route for generated `Katana_App`
- **Issue**: `Katana_App` doesn't exist (not generated)

### 6. **Migration Summary - AuthRouteSerializerContributor Reference**
- **File**: `DI_MIGRATION_SUMMARY.md:208`
- **Reference**: Documents `AuthRouteSerializerContributor` as missing/deleted contributor class
- **Status**: 📋 Documentation of problem (not active code)

---

## NavigationContract - All Usages

### Active Usages (Still in Use)

#### 1. **Definition Interface**
- **File**: `shared/navigation/api/src/commonMain/kotlin/.../NavigationContract.kt`
- **Interfaces Defined**:
  - `AppRoute` (line 10)
  - `AuthRoute` (line 12) - implements `AppRoute`
  - `Navigator` (line 14-20)
  - `NavKeySerializerContributor` (line 22-24)
  - `NavKeySerializerRegistry` (line 26-31)
  - `StartRouteProvider` (line 33-35)
  - `NavHostConfigProvider` (line 37-41)
  - `DestinationEntryProvider` (line 43-45)
  - `DestinationEntryContributor` (line 47-51)
  - `NavigatorFactory` (line 53-55)

**Status**: ✅ All interfaces still valid for Katana

#### 2. **Test Usage**
- **File**: `shared/navigation/api/src/commonTest/kotlin/.../NavKeySerializerContributorTest.kt`
- **Status**: ✅ Tests all contracts work correctly
- **Key Tests**:
  - `contributorRegistersAuthRouteSerializer()` - Tests contributor pattern
  - `backStackManipulation()` - Tests navigation
  - `supportedRouteResolution()` - Tests provider pattern
  - `navigationConfiguration()` - Tests config

#### 3. **Missing Implementations** (Should Implement for Katana)

| Interface | Status | Current Implementation | Needed For |
|-----------|--------|------------------------|------------|
| `NavKeySerializerContributor` | 🗑️ Deleted | `AuthRouteSerializerContributor` (was in deleted file) | Route serialization/persistence |
| `DestinationEntryContributor` | 🗑️ Deleted | `AuthDestinationEntryContributor` (was in deleted file) | Route → Screen mapping |
| `NavKeySerializerRegistry` | ⚠️ No impl | Needs implementation | Registry for route serializers |
| `DestinationEntryProvider` | ⚠️ No impl | Needs implementation | Central provider for screens |
| `NavHostConfigProvider` | ⚠️ No impl | Needs implementation | Navigation host configuration |
| `NavigatorFactory` | ⚠️ No impl | Needs implementation | Navigator instance creation |

---

## Deleted Contributor Classes

### 1. **AuthDestinationEntryContributor**

**File**: `feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt` (🗑️ DELETED)

**Last Implementation**:
```kotlin
@ContributesIntoSet(AppRootScope::class)
object AuthDestinationEntryContributor : DestinationEntryContributor {
  override fun supports(key: NavKey): Boolean = key == AuthRoute
  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
}
```

**Why Deleted**: Used old DI annotation `@ContributesIntoSet(AppRootScope::class)` incompatible with Katana

**What It Did**: Registered `AuthRoute` → `AuthScreen` mapping for navigation

**Katana Replacement Needed**:
```kotlin
@Module
class AuthNavigationModule {
  @Provides
  fun authDestinationEntryContributor(): DestinationEntryContributor =
    AuthDestinationEntryContributor
}
```

---

### 2. **AuthRouteSerializerContributor**

**File**: `feature/auth/ui/src/commonMain/kotlin/.../AuthNavigationContributors.kt` (🗑️ DELETED)

**Last Implementation**:
```kotlin
@ContributesIntoSet(AppRootScope::class)
object AuthRouteSerializerContributor : NavKeySerializerContributor {
  override fun register(registry: NavKeySerializerRegistry) {
    registry.register(AuthRoute::class, AuthRoute.serializer())
  }
}
```

**Why Deleted**: Used old DI annotation `@ContributesIntoSet(AppRootScope::class)` incompatible with Katana

**What It Did**: Registered `AuthRoute` serializer for JSON serialization/deserialization

**Katana Replacement Needed**:
```kotlin
@Module
class AuthNavigationModule {
  @Provides
  fun authRouteSerializerContributor(): NavKeySerializerContributor =
    AuthRouteSerializerContributor
}
```

---

## NavigationContract Contributors - Implementation Status

### Missing Implementations (Must Create)

#### 1. **Navigation Provider Implementations** (Create in `composeApp`)

| Class | Interface | Purpose | Status |
|-------|-----------|---------|--------|
| `NavKeySerializerRegistryImpl` | `NavKeySerializerRegistry` | Holds route serializers | 🗑️ Missing |
| `DestinationEntryProviderImpl` | `DestinationEntryProvider` | Aggregates destination contributors | 🗑️ Missing |
| `NavHostConfigProviderImpl` | `NavHostConfigProvider` | Navigation host configuration | 🗑️ Missing |
| `NavigatorImpl` | `Navigator` | Navigation command executor | 🗑️ Missing |
| `NavigatorFactoryImpl` | `NavigatorFactory` | Navigator factory | 🗑️ Missing |

#### 2. **Feature Contributors** (Create in feature modules)

| Module | Class | Interface | Status |
|--------|-------|-----------|--------|
| `feature/auth/ui` | `AuthDestinationEntryContributor` | `DestinationEntryContributor` | 🗑️ Deleted |
| `feature/auth/ui` | `AuthRouteSerializerContributor` | `NavKeySerializerContributor` | 🗑️ Deleted |

---

## Dependency Graph - What Needs AuthRoute

```
AuthRoute (definition)
  ↓
  ├─→ AuthScreen (@Screen annotation)
  │    └─→ Needs: AuthDestinationEntryContributor (deleted)
  │    └─→ Needs: AuthViewModel (via katanaViewModel)
  │
  ├─→ MainActivity.onCreate()
  │    └─→ Uses: Katana_App(AuthRoute)
  │    └─→ Needs: Katana_App generation (blocked)
  │
  ├─→ Navigation system
  │    ├─→ Needs: AuthDestinationEntryContributor (deleted)
  │    ├─→ Needs: AuthRouteSerializerContributor (deleted)
  │    └─→ Needs: NavHostConfigProvider implementation
  │
  └─→ Test verification
       └─→ ✅ Works (tests pass)
```

---

## What's Blocking `AuthRoute` from Appearing in KatanaComponent

### Chain of Missing Dependencies

```
1. KatanaComponent Generation
   └─→ Blocked by: No complete @Module providing navigation
       └─→ Missing: NavHostConfigProvider
       └─→ Missing: DestinationEntryProvider
       └─→ Missing: NavigatorFactory

2. AuthRoute Registration
   └─→ Blocked by: AuthDestinationEntryContributor (deleted)
       └─→ Cannot map AuthRoute → AuthScreen
       └─→ Cannot serialize AuthRoute

3. AuthRouteSerializerContributor
   └─→ Blocked by: File deletion
       └─→ No serialization registration
       └─→ Route state cannot persist

4. MainActivity's Katana_App
   └─→ Blocked by: KatanaComponent not complete
       └─→ Generated code references all dependencies
       └─→ KSP processor fails without complete graph
```

---

## Feature Module Status

### feature/auth/impl

**Files**:
- `src/commonMain/kotlin/.../SupabaseModule.kt` ✅

**Status**: Partially migrated
- ✅ Uses Katana `@Module`
- ✅ Uses Katana `@Provides`
- ❌ Not wired to KSP processor (no `ksp` dependencies in `build.gradle.kts`)

**Build File**: `feature/auth/impl/build.gradle.kts`
- Missing: KSP processor configuration
- Should add:
  ```kotlin
  dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    add("kspIosArm64", projects.shared.katana.compiler)
    add("kspIosSimulatorArm64", projects.shared.katana.compiler)
  }
  ```

### feature/auth/ui

**Files**:
- `src/commonMain/kotlin/.../AuthScreen.kt` ✅ (uses `@Screen`)
- `src/commonMain/kotlin/.../AuthNavigationContributors.kt` 🗑️ (DELETED)

**Status**: Partially migrated
- ✅ Uses Katana `@Screen(navKey = AuthRoute::class)`
- ✅ Uses `katanaViewModel()`
- ❌ Missing navigation contributors
- ✅ Has KSP processor in `build.gradle.kts`

---

## Summary Table

| Item | Type | Status | Location | Impact |
|------|------|--------|----------|--------|
| **AuthRoute** | Class | ✅ Active | `shared/navigation/api` | Defined, used, tested |
| **@Screen(AuthRoute)** | Annotation | ✅ Active | `feature/auth/ui/AuthScreen.kt:37` | Marks screen but needs contributor |
| **AuthDestinationEntryContributor** | Class | 🗑️ Deleted | (was in auth/ui) | BLOCKS routing |
| **AuthRouteSerializerContributor** | Class | 🗑️ Deleted | (was in auth/ui) | BLOCKS serialization |
| **NavigationContract interfaces** | Interfaces | ✅ Active | `shared/navigation/api` | All still valid |
| **NavKeySerializerContributor** | Interface | ✅ Active | `shared/navigation/api` | Needs implementations |
| **DestinationEntryContributor** | Interface | ✅ Active | `shared/navigation/api` | Needs implementations |
| **SupabaseModule** | Module | ✅ Katana | `feature/auth/impl` | Correctly migrated |
| **Katana_App** | Generated | 🗑️ Missing | `katana.generated` (expected) | BLOCKS app startup |
| **App.kt** | Function | ⚠️ Incomplete | `composeApp` | Has `@KatanaApp` but no nav |
| **NavigationModule** | Module | 🗑️ Missing | (should be in composeApp) | BLOCKS navigation setup |

---

## Files to Create/Recreate (With Katana Patterns)

### HIGH PRIORITY

1. **`composeApp/.../NavigationModule.kt`** (NEW)
   - Provides: `NavHostConfigProvider`, `DestinationEntryProvider`, `NavigatorFactory`
   - Annotation: `@Module` + `@Provides`

2. **`feature/auth/ui/.../AuthNavigationContributors.kt`** (RECREATE)
   - Contents: `AuthDestinationEntryContributor`, `AuthRouteSerializerContributor`
   - Annotation: Wrapped in `@Module` + `@Provides` (not `@ContributesIntoSet`)

3. **`composeApp/.../AppNavigation.kt`** (NEW)
   - Renders: Navigation host with route display
   - Uses: `katanaInject<NavHostConfigProvider>()`

### MEDIUM PRIORITY

4. **`feature/auth/impl/.../build.gradle.kts`** (UPDATE)
   - Add: KSP processor dependencies

5. **`composeApp/.../App.kt`** (UPDATE)
   - Update: Call `NavigationHost()` instead of just theme wrapper

---

## References in Docs

These migration documents reference the missing pieces:

- **`DI_MIGRATION_SUMMARY.md:208`** - Lists `AuthRouteSerializerContributor` as missing
- **`DI_MIGRATION_SUMMARY.md:205`** - Lists `AuthDestinationEntryContributor` as missing
- **`KATANA_EXPLORATION_SUMMARY.txt`** - General Katana integration guide
- **`KATANA_HOST_EXAMPLE.md`** - Step-by-step setup instructions

---

## Quick Checklist for Fix

- [ ] Recreate `AuthNavigationContributors.kt` with Katana annotations
- [ ] Create `NavigationModule.kt` in `composeApp`
- [ ] Create `AppNavigation.kt` composable in `composeApp`
- [ ] Update `App.kt` to render navigation
- [ ] Add KSP processor to `feature/auth/impl/build.gradle.kts`
- [ ] Update `feature/auth/ui/build.gradle.kts` (already has it ✅)
- [ ] Build: `./gradlew clean build`
- [ ] Verify: `Katana_App` generates in `katana.generated` package
- [ ] Test: `AuthRoute` appears in generated `KatanaComponent`
- [ ] Run: `./gradlew :androidApp:installDebug` or similar
