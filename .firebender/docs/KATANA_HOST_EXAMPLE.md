# Katana DI – Host Project Integration Example

This document walks through integrating Katana DI into an existing Kotlin Multiplatform host project.

---

## Step 1: Update Your Module's `build.gradle.kts`

Add `katana-core` as a dependency and wire the KSP processor for all target platforms.

**Before:**
```kotlin
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
}

kotlin {
    android { namespace = "your.package" }
    iosArm64()
    iosSimulatorArm64()
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
        }
    }
}
```

**After:**
```kotlin
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.ksp)  // Add KSP plugin
    alias(libs.plugins.androidLibrary)
}

kotlin {
    android {
        namespace = "your.package"
        compileSdk = 36
        minSdk = 24
    }
    iosArm64()
    iosSimulatorArm64()
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(projects.shared.katana.core)  // Add this
        }
    }
}

// Add KSP processor wiring
dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspJvm", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    add("kspIosArm64", projects.shared.katana.compiler)
    add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

**Key Points:**
- Add `alias(libs.plugins.ksp)` to plugins
- Add `projects.shared.katana.core` to `commonMain.dependencies`
- Wire processor to all KSP targets: `kspCommonMainMetadata`, `kspAndroid`, `kspJvm`, `kspIos*`

**Reference:** `shared/katana/library/build.gradle.kts` (exact pattern to follow)

---

## Step 2: Create a Module with Providers

Create a file to define your application's root-level dependencies:

**File:** `src/commonMain/kotlin/yourpackage/DI.kt`

```kotlin
package yourpackage

import katana.Module
import katana.Provides
import katana.InstallIn
import katana.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.CoroutineContext

@Module
@InstallIn(SingletonComponent::class)
class AppModule {
    @Provides
    fun provideApiBaseUrl(): String = "https://api.example.com"

    @Provides
    fun provideMainDispatcher(): CoroutineContext = Dispatchers.Main

    @Provides
    fun provideUserRepository(baseUrl: String): UserRepository =
        UserRepository(baseUrl)
}
```

**Key Points:**
- Use `@Module` to mark the class
- Use `@InstallIn(SingletonComponent::class)` for app-wide singleton scope
- Use `@Provides` on functions to declare provided types
- Providers can depend on other providers (e.g., `UserRepository` depends on `String`)

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/SampleData.kt` (lines 8–21)

---

## Step 3: Define Injectable Classes

If you have classes that should be injectable singletons, mark them with `@Inject`:

**File:** `src/commonMain/kotlin/yourpackage/UserRepository.kt`

```kotlin
package yourpackage

import katana.Inject

@Inject
class UserRepository @Inject constructor(
    private val baseUrl: String
) {
    fun getUser(id: String): String = "User $id from $baseUrl"
}
```

**Key Points:**
- Annotate the class with `@Inject`
- Annotate the constructor with `@Inject`
- Constructor parameters must be provided by `@Provides` or other `@Inject` classes

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/SampleData.kt` (lines 18–21)

---

## Step 4: Create ViewModels with `@KatanaViewModel`

Mark your ViewModel classes for dependency injection:

**File:** `src/commonMain/kotlin/yourpackage/HomeViewModel.kt`

```kotlin
package yourpackage

import androidx.lifecycle.ViewModel
import katana.KatanaViewModel
import katana.Inject

@KatanaViewModel
class HomeViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val apiBaseUrl: String
) : ViewModel() {
    fun loadUsers(): String {
        return userRepository.getUser("123")
    }

    fun getApiUrl(): String = apiBaseUrl
}
```

**Key Points:**
- Must extend `androidx.lifecycle.ViewModel`
- Must have `@Inject` constructor
- Constructor parameters auto-resolved from `@Provides` / `@Inject` classes
- Processor validates all dependencies at compile-time

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 36–41)

---

## Step 5: Register Screens with `@Screen`

Mark your composable screens for navigation and ViewModel injection:

**File:** `src/commonMain/kotlin/yourpackage/Screens.kt`

```kotlin
package yourpackage

import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import katana.Screen
import katana.katanaInject

@Screen(navKey = NavKey.Home::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel) {
    val injectedUrl = katanaInject<String>()  // Resolves from AppModule.provideApiBaseUrl()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "Home: ${viewModel.getApiUrl()}")
    }
}

// Define your navigation key
sealed class NavKey {
    data object Home : NavKey()
}
```

**Key Points:**
- Use `@Screen(navKey = ..., viewModel = ?)` to register a composable
- `viewModel` parameter is optional; processor resolves `YourScreenViewModel` by default
- Use `katanaInject<T>()` inside composables to resolve dependencies
- `@Screen` must be on a `@Composable` function

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/ValidViewModel.kt` (lines 51–73)

---

## Step 6: Mark App Entry Point with `@KatanaApp`

Create your root composable and mark it with `@KatanaApp`:

**File:** `src/commonMain/kotlin/yourpackage/App.kt`

```kotlin
package yourpackage

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import katana.KatanaApp

@KatanaApp
@Composable
fun App() {
    MaterialTheme {
        // Your navigation structure here
        HomeScreen(viewModel = katanaViewModel())
    }
}
```

**Key Points:**
- `@KatanaApp` **MUST** be on your top-level composable
- Triggers KSP processor to generate `KatanaComponent`
- Processor auto-provides component to Compose tree via `LocalKatanaComponent`
- All dependencies in subtree can use `katanaInject()` and `katanaViewModel()`

**Reference:** `shared/katana/sample/src/commonMain/kotlin/katana/sample/App.kt`

---

## Step 7: Use Runtime APIs

In your composables, use the two main runtime functions:

### Using `katanaInject<T>()`

Resolve a dependency of type `T`:

```kotlin
@Composable
fun MyScreen() {
    val apiUrl: String = katanaInject()  // Type parameter inferred
    val repo: UserRepository = katanaInject()
}
```

### Using `katanaViewModel<T>()`

Resolve a ViewModel of type `T`:

```kotlin
@Composable
fun MyScreen() {
    val viewModel: HomeViewModel = katanaViewModel()
}
```

**Reference:**
- `shared/katana/core/src/commonMain/kotlin/katana/HiltContext.kt` (lines 45–51)
- `shared/katana/core/src/commonMain/kotlin/katana/HiltViewModel.kt` (lines 32–68)

---

## Step 8: Build and Verify

Trigger the build to run KSP code generation:

```bash
./gradlew build
```

**What happens:**
1. KSP processor scans all `@Module`, `@Inject`, `@KatanaViewModel`, `@Screen`, `@KatanaApp` symbols
2. Validates dependency graph (compile-time safety)
3. Generates `KatanaComponent` implementation in `build/generated/ksp/`
4. Generates metadata for multi-module aggregation

**If build fails:**
- Check compiler output for missing providers or unresolved dependencies
- Ensure all ViewModel constructor parameters are provided
- Verify `@KatanaApp` is present in your app module

---

## Example: Complete Integration Checklist

- [ ] **Gradle setup**: Added `ksp` plugin, `katana-core` dependency, processor wiring for all targets
- [ ] **Root module**: Created `@Module` + `@Provides` for app-level dependencies
- [ ] **Injectable classes**: Marked with `@Inject` if needed
- [ ] **ViewModels**: Created with `@KatanaViewModel` + `@Inject` constructor
- [ ] **Screens**: Registered with `@Screen(navKey = ..., viewModel = ?)`
- [ ] **App entry**: Marked top-level composable with `@KatanaApp`
- [ ] **Runtime**: Used `katanaInject<T>()` and `katanaViewModel<T>()` in composables
- [ ] **Build**: Run `./gradlew build` and verified no errors

---

## Troubleshooting

### "No KatanaComponent provided. Did you forget to wrap your app in KatanaApp { ... }?"

**Cause**: `katanaInject()` or `katanaViewModel()` called outside `@KatanaApp` scope

**Fix**: Ensure your root composable is marked with `@KatanaApp`

### "Missing provider for Type: UserRepository"

**Cause**: Constructor parameter not provided

**Fix**:
- Add `@Provides fun provideUserRepository(...): UserRepository` in a `@Module`
- OR mark the class with `@Inject` class UserRepository

### "Ambiguous ViewModel for Screen Home"

**Cause**: Multiple `@KatanaViewModel` classes match the screen name

**Fix**: Set explicit `viewModel = HomeViewModel::class` in `@Screen` annotation

### "Duplicate @Module found: com.example.AppModule is already defined in another module"

**Cause**: Two modules with same name across different modules

**Fix**: Rename one to avoid collision (e.g., `AppModule` → `MyFeatureModule`)

---

## Multi-Module Setup

If your project has multiple feature modules:

**feature-auth/build.gradle.kts:**
```kotlin
dependencies {
    add("kspAndroid", projects.shared.katana.compiler)
    // ... all targets
}
```

**feature-auth/DI.kt:**
```kotlin
@Module
@InstallIn(SingletonComponent::class)
class AuthModule {
    @Provides
    fun provideAuthService(): AuthService = AuthService()
}
```

**Main app** (with `@KatanaApp`):
- Automatically inherits `AuthService` from `feature-auth`
- Processor aggregates metadata across all modules
- No explicit wiring needed!

---

## Migration from Manual DI

If you have existing manual DI:

```kotlin
// Before: Manual
val repo = UserRepository("https://api.example.com")
val viewModel = HomeViewModel(repo)

// After: Katana
val viewModel = katanaViewModel<HomeViewModel>()  // Auto-wired!
```

**Benefits:**
- ✅ Compile-time validation
- ✅ Automatic multi-module aggregation
- ✅ Type-safe dependency resolution
- ✅ No reflection overhead

---

## Next Steps

1. Follow the **integration checklist** above
2. Refer to `shared/katana/docs/getting-started.md` for detailed setup
3. Check `shared/katana/docs/developer-guide.md` for annotation/API details
4. Run `./gradlew build` and fix any validation errors
5. Use `katanaInject<T>()` and `katanaViewModel<T>()` throughout your app

---

**Framework Status**: Experimental
**Kotlin Version**: 2.3.20
**KSP Version**: 2.3.6
**Platforms**: Android, iOS, JVM, JS, WASM
