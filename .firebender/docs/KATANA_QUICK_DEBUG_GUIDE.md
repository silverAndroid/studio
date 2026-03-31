# Katana KSP Generation - Quick Debug Guide

## 🔍 Problem: Empty Routes in Generated Component

```kotlin
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(...) {
    val katanaComponent = component as KatanaComponent
    // ← No entry<AuthRoute> { ... } !
}
```

---

## ✅ Quick Verification Checklist

### 1. **Annotation Presence** (2 minutes)

```bash
# Check @KatanaApp exists
grep -r "@KatanaApp" composeApp/src/

# Check @Screen exists
grep -r "@Screen" feature/auth/ui/src/

# Check @KatanaViewModel exists
grep -r "@KatanaViewModel" feature/auth/ui/src/

# Check @Inject constructor exists
grep -r "@Inject" feature/auth/ui/src/ | grep constructor
```

**Expected output**: All 4 grep commands return results ✓

---

### 2. **File Structure** (1 minute)

```
feature/auth/
├── api/
│   ├── src/
│   │   └── commonMain/
│   │       └── kotlin/
│   │           └── dev/rururu/cops/feature/auth/api/
│   │               └── [Auth public interfaces]
│   └── build.gradle.kts
├── impl/
│   ├── src/
│   │   └── commonMain/
│   │       └── kotlin/
│   │           └── dev/rururu/cops/feature/auth/impl/
│   │               └── AuthModule.kt ⚠️ LIKELY MISSING
│   └── build.gradle.kts ⚠️ CHECK KSP CONFIG
└── ui/
    ├── src/
    │   └── commonMain/
    │       └── kotlin/
    │           └── dev/rururu/cops/feature/auth/ui/
    │               ├── AuthScreen.kt ✓
    │               └── AuthViewModel.kt ✓
    └── build.gradle.kts ✓
```

---

### 3. **Gradle Configuration** (2 minutes)

```bash
# Check KSP in feature/auth/ui
grep -A5 "add.*ksp" feature/auth/ui/build.gradle.kts

# Check KSP in composeApp
grep -A5 "add.*ksp" composeApp/build.gradle.kts

# Check module included in settings
grep "feature:auth" settings.gradle.kts

# Check composeApp depends on auth.ui
grep "feature.auth" composeApp/build.gradle.kts
```

**Expected output**: All return results ✓

---

### 4. **Dependency Provider** (5 minutes)

```bash
# Check if SupabaseClient is provided
grep -r "provideSupabaseClient\|@Provides.*SupabaseClient" feature/auth/

# Check if @Module exists
grep -r "@Module" feature/auth/impl/

# Check if AuthModule exists
find feature/auth/impl -name "*Module.kt"
```

**Expected output**:
- At least one `@Provides fun provideSupabaseClient()` ✓
- At least one `@Module` class ✓
- At least one `Module.kt` file ✓

**If empty**: This is the likely problem! 👇

---

## 🛠️ Quick Fix (if dependencies missing)

### Step 1: Create AuthModule.kt

**File**: `feature/auth/impl/src/commonMain/kotlin/dev/rururu/cops/feature/auth/impl/AuthModule.kt`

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

### Step 2: Verify KSP in feature/auth/impl

**File**: `feature/auth/impl/build.gradle.kts`

Check if it has:

```kotlin
plugins {
  // ...
  alias(libs.plugins.ksp)  // ← Must be present
}

dependencies {
  add("kspCommonMainMetadata", projects.shared.katana.compiler)
  add("kspAndroid", projects.shared.katana.compiler)
  add("kspIosArm64", projects.shared.katana.compiler)
  add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

If missing, add it! Then rebuild.

### Step 3: Verify composeApp depends on impl module

**File**: `composeApp/build.gradle.kts`

Check if it has in `commonMain.dependencies`:

```kotlin
implementation(projects.feature.auth.impl)  // ← For modules
implementation(projects.feature.auth.ui)    // ← For screens
```

### Step 4: Rebuild

```bash
./gradlew clean build
```

### Step 5: Verify Success

```bash
cat composeApp/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaComponent.kt | grep -A10 "fun EntryProviderScope"
```

Should show:
```kotlin
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(component: katana.KatanaComponent) {
    val katanaComponent = component as KatanaComponent
    entry<AuthRoute> { navKey ->  ← THIS SHOULD NOW APPEAR!
        val viewModel = katanaViewModel(AuthViewModel::class, katanaComponent, navKey)
        AuthScreen(viewModel = viewModel)
    }
}
```

---

## 📊 Build Output Diagnostics

### Run with verbose output:

```bash
./gradlew clean composeApp:kspAndroid -i 2>&1 | grep -i katana
```

### Look for messages like:

```
[Katana] Processing round with X files.
[Katana] Local: modules=X, injected=X, viewModels=X, screens=X, apps=X
[Katana] Found @KatanaApp at: dev.rururu.cops.App
[Katana] Type 'SupabaseClient' is required by... but not provided!  ← ERROR
```

### If you see dependency error:

**Interpretation**:
- ✓ Annotations found
- ✗ Dependency not resolved
- **Fix**: Create @Module with @Provides

---

## 🔎 Advanced Debug Steps

### 1. Check Processor Logs

```bash
./gradlew clean composeApp:build -i --stacktrace 2>&1 | grep -A5 "hasFatalError"
```

If `hasFatalError = true`, generation was stopped.

### 2. Verify Metadata File

```bash
# Should exist after build
find composeApp/build -name "metadata.json" -path "*/META-INF/katana/*"

# Should contain module and injected class info
cat composeApp/build/generated/ksp/android/androidMain/resources/META-INF/katana/metadata.json | jq .
```

### 3. Check Generated Component Size

```bash
wc -l composeApp/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaComponent.kt

# Expected: 60+ lines with routes
# Actual (empty): ~40 lines
```

### 4. Inspect Processor Code

**Key validation points**:
- Lines 172-193: ViewModel validation
- Lines 166-170: Dependency graph validation
- Lines 195-261: Screen collection and ViewModel matching
- Lines 538-592: Metadata aggregation

If generation fails, add debug breakpoints in KatanaProcessor.kt

---

## 📋 Full Checklist

### Presence Checks
- [ ] `App.kt` has `@KatanaApp` annotation
- [ ] `AuthScreen.kt` has `@Screen(navKey = AuthRoute::class)` annotation
- [ ] `AuthViewModel.kt` has `@KatanaViewModel` annotation
- [ ] `AuthViewModel.kt` has `@Inject` constructor annotation
- [ ] `NavigationContract.kt` defines `AuthRoute : AppRoute`

### Configuration Checks
- [ ] `feature/auth/ui/build.gradle.kts` has KSP configuration (lines 81-84)
- [ ] `feature/auth/impl/build.gradle.kts` has KSP configuration (or will be created)
- [ ] `composeApp/build.gradle.kts` has KSP configuration (lines 72-75)
- [ ] `composeApp/build.gradle.kts` depends on `feature.auth.ui` (line 49)
- [ ] `composeApp/build.gradle.kts` depends on `feature.auth.impl` (needed if impl has @Module)
- [ ] `settings.gradle.kts` includes `feature:auth:api` (line 40)
- [ ] `settings.gradle.kts` includes `feature:auth:impl` (line 41)
- [ ] `settings.gradle.kts` includes `feature:auth:ui` (line 42)

### Dependency Checks
- [ ] `AuthModule.kt` exists in `feature/auth/impl`
- [ ] `AuthModule` has `@Module` annotation
- [ ] `AuthModule` has `@InstallIn(SingletonComponent::class)`
- [ ] `provideSupabaseClient()` method exists with `@Provides`
- [ ] Return type matches `SupabaseClient`

### Verification Checks
- [ ] `./gradlew clean build` completes successfully
- [ ] No "hasFatalError" in build output
- [ ] `KatanaComponent.kt` has 60+ lines (not 40)
- [ ] Entry provider has `entry<AuthRoute> { ... }`
- [ ] SavedStateConfiguration has `subclass(AuthRoute::class)`
- [ ] `KatanaComponent` has `provideAuthViewModel()` method
- [ ] `getFactory()` has case for `AuthViewModel::class`

---

## 🎯 Most Common Issues

| Issue | Root Cause | Fix | Time |
|-------|-----------|-----|------|
| Empty entry provider | SupabaseClient not provided | Create AuthModule with @Provides | 5 min |
| Build fails with "Dependency unresolved" | Missing @Module/@Provides | Create @Module with all @Provides | 10 min |
| Module not found in generation | KSP not configured in module | Add KSP lines to build.gradle.kts | 2 min |
| Generated component has wrong types | Wrong @Screen navKey | Fix @Screen(navKey = ...) parameter | 2 min |
| Generation doesn't start | No @KatanaApp | Add @KatanaApp to entry point | 1 min |
| Serialization fails at runtime | Route not in polymorphic module | Already auto-generated if screen exists | N/A |

---

## 🚀 One-Command Check

```bash
# Complete diagnostic
echo "=== Annotations ===" && \
grep -r "@KatanaApp\|@Screen\|@KatanaViewModel" composeApp/src feature/auth/ui/src 2>/dev/null | wc -l && \
echo "=== Gradle KSP ===" && \
grep "add.*ksp" feature/auth/ui/build.gradle.kts composeApp/build.gradle.kts 2>/dev/null | wc -l && \
echo "=== Module Provider ===" && \
grep -r "@Module\|@Provides" feature/auth/impl/src 2>/dev/null | wc -l && \
echo "=== Generated Component ===" && \
wc -l composeApp/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaComponent.kt 2>/dev/null && \
echo "=== Entry Provider ===" && \
grep "entry<" composeApp/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaComponent.kt 2>/dev/null | wc -l
```

Expected output (working):
```
=== Annotations ===
4+
=== Gradle KSP ===
2+
=== Module Provider ===
2+
=== Generated Component ===
60+
=== Entry Provider ===
1+
```

---

## 📚 Documentation Files

- `KATANA_KSP_GENERATION_ANALYSIS.md` - Comprehensive technical analysis
- `KATANA_GENERATION_FLOW.md` - Visual flow diagrams and decision trees
- `KATANA_AUTHROUTE_ANALYSIS.md` - Project-specific trace and diagnostics
- `KATANA_EXPECTED_VS_ACTUAL.md` - Before/after comparison
- `KATANA_EXPLORATION_SUMMARY_FINAL.md` - Executive summary with all key points
