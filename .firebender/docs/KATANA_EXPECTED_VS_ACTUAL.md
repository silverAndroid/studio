# Katana Component Generation: Expected vs Actual

## Current State (Actual)

The generated `KatanaComponent.kt` shows minimal content:

```kotlin
package katana.generated

// ... imports ...

class KatanaComponent : katana.KatanaComponent, katana.ViewModelFactoryProvider {

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any> inject(clazz: KClass<T>): T {
        return when (clazz) {
            else -> error("Unknown dependency class: ${clazz.qualifiedName}")
        }
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> getFactory(modelClass: KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): androidx.lifecycle.ViewModelProvider.Factory {
        return when (modelClass) {
            else -> error("Unknown ViewModel class: ${modelClass.qualifiedName}")
        } as ViewModelProvider.Factory
    }
}

// ← EMPTY! No entry provider entries
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(component: katana.KatanaComponent) {
    val katanaComponent = component as KatanaComponent
}

fun getKatanaSavedStateConfiguration(): SavedStateConfiguration {
    return SavedStateConfiguration {
        serializersModule = SerializersModule {
            polymorphic(NavKey::class) {
            }  // ← EMPTY! No NavKey subclasses registered
        }
    }
}

@Composable
fun Katana_App(vararg initialBackStack: NavKey) {
    val component = remember { KatanaComponent() }
    val config = remember { getKatanaSavedStateConfiguration() }
    val backStack = rememberNavBackStack(config, *initialBackStack)
    component.Provide {
        dev.rururu.cops.App {
            NavDisplay(
                backStack = backStack,
                onBack = { if (backStack.size > 1) backStack.removeLast() },
                entryProvider = entryProvider { getKatanaEntryProvider(component) }
            )
        }
    }
}
```

**Issues identified:**
- ❌ No ViewModels in `getFactory()` cases
- ❌ No dependencies in `inject()` cases
- ❌ No entry providers for routes
- ❌ No NavKey subclasses registered

---

## Expected State (What Should Be Generated)

If all dependencies were resolved correctly, the generated component would look like:

### **1. KatanaComponent Class**

```kotlin
class KatanaComponent : katana.KatanaComponent, katana.ViewModelFactoryProvider {

    // Module instances (line 355-359 in processor)
    private val authModule = AuthModule()

    // Provided types from @Module/@Provides (line 360-371)
    fun provideSupabaseClient(extras: androidx.lifecycle.viewmodel.CreationExtras): io.github.jan.supabase.SupabaseClient {
        return authModule.provideSupabaseClient()
    }

    // Injectable class providers (line 373-393)
    fun provideAuthViewModel(extras: androidx.lifecycle.viewmodel.CreationExtras): dev.rururu.cops.feature.auth.ui.AuthViewModel {
        return dev.rururu.cops.feature.auth.ui.AuthViewModel(
            provideSupabaseClient(extras)
        )
    }

    // DI injection endpoint (line 397-415)
    @Suppress("UNCHECKED_CAST")
    override fun <T : Any> inject(clazz: KClass<T>): T {
        return when (clazz) {
            // Would include any @Inject-annotated classes
            dev.rururu.cops.feature.auth.ui.AuthViewModel::class ->
                provideAuthViewModel(androidx.lifecycle.viewmodel.CreationExtras.Empty) as T
            io.github.jan.supabase.SupabaseClient::class ->
                provideSupabaseClient(androidx.lifecycle.viewmodel.CreationExtras.Empty) as T
            else -> error("Unknown dependency class: ${clazz.qualifiedName}")
        }
    }

    // ViewModel factory (line 419-431)
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> getFactory(
        modelClass: KClass<T>,
        extras: androidx.lifecycle.viewmodel.CreationExtras
    ): androidx.lifecycle.ViewModelProvider.Factory {
        return when (modelClass) {
            dev.rururu.cops.feature.auth.ui.AuthViewModel::class -> object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
                    return provideAuthViewModel(extras) as T
                }
            }
            else -> error("Unknown ViewModel class: ${modelClass.qualifiedName}")
        } as ViewModelProvider.Factory
    }
}
```

### **2. Navigation Entry Provider**

```kotlin
// Line 436-444 in processor
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(
    component: katana.KatanaComponent
) {
    val katanaComponent = component as KatanaComponent

    // ONE ENTRY FOR EACH @Screen ANNOTATION FOUND
    entry<dev.rururu.cops.shared.navigation.api.AuthRoute> { navKey ->
        val viewModel = katanaViewModel(
            dev.rururu.cops.feature.auth.ui.AuthViewModel::class,
            katanaComponent,
            navKey
        )
        dev.rururu.cops.feature.auth.ui.AuthScreen(viewModel = viewModel)
    }
}
```

### **3. SavedState Configuration**

```kotlin
// Line 447-457 in processor
fun getKatanaSavedStateConfiguration(): SavedStateConfiguration {
    return SavedStateConfiguration {
        serializersModule = SerializersModule {
            polymorphic(NavKey::class) {
                // ONE SUBCLASS REGISTRATION FOR EACH ROUTE
                subclass(dev.rururu.cops.shared.navigation.api.AuthRoute::class)
            }
        }
    }
}
```

### **4. KatanaApp Wrapper**

```kotlin
// Line 469-501 in processor
@Composable
fun Katana_App(vararg initialBackStack: NavKey) {
    val component = remember { KatanaComponent() }
    val config = remember { getKatanaSavedStateConfiguration() }
    val backStack = rememberNavBackStack(config, *initialBackStack)
    component.Provide {
        dev.rururu.cops.App {
            // Navigation 3 Display
            NavDisplay(
                backStack = backStack,
                onBack = { if (backStack.size > 1) backStack.removeLast() },
                entryProvider = entryProvider { getKatanaEntryProvider(component) }
            )
        }
    }
}
```

---

## Side-by-Side Comparison

### Current Empty Entry Provider

```kotlin
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(component: katana.KatanaComponent) {
    val katanaComponent = component as KatanaComponent
}
```

### Expected With Routes

```kotlin
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(component: katana.KatanaComponent) {
    val katanaComponent = component as KatanaComponent
    entry<AuthRoute> { navKey ->
        val viewModel = katanaViewModel(AuthViewModel::class, katanaComponent, navKey)
        AuthScreen(viewModel = viewModel)
    }
    // ... more entries for additional routes ...
}
```

---

## What's Missing in Current Generation?

### Missing from KatanaComponent.inject()

```kotlin
// CURRENT - EMPTY
return when (clazz) {
    else -> error("Unknown dependency class: ${clazz.qualifiedName}")
}

// EXPECTED - Should have:
return when (clazz) {
    AuthViewModel::class -> provideAuthViewModel(extras) as T
    SupabaseClient::class -> provideSupabaseClient(extras) as T
    // ... other dependencies
    else -> error("Unknown dependency class: ${clazz.qualifiedName}")
}
```

### Missing from KatanaComponent.getFactory()

```kotlin
// CURRENT - EMPTY
return when (modelClass) {
    else -> error("Unknown ViewModel class: ${modelClass.qualifiedName}")
} as ViewModelProvider.Factory

// EXPECTED - Should have:
return when (modelClass) {
    AuthViewModel::class -> object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
            return provideAuthViewModel(extras) as T
        }
    }
    // ... other ViewModels
    else -> error("Unknown ViewModel class: ${modelClass.qualifiedName}")
} as ViewModelProvider.Factory
```

### Missing from getKatanaSavedStateConfiguration()

```kotlin
// CURRENT - EMPTY
return SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
        }
    }
}

// EXPECTED - Should have:
return SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(AuthRoute::class)
            // ... other routes
        }
    }
}
```

### Completely Missing from KatanaComponent

```kotlin
// EXPECTED - Should have provider methods like:

fun provideSupabaseClient(extras: CreationExtras): SupabaseClient {
    return authModule.provideSupabaseClient()
}

fun provideAuthViewModel(extras: CreationExtras): AuthViewModel {
    return AuthViewModel(
        provideSupabaseClient(extras)
    )
}
```

---

## Why This Matters

### Current Behavior (Empty Component)

```kotlin
// App tries to use Katana
component.Provide {
    NavDisplay(
        backStack = backStack,
        entryProvider = entryProvider { getKatanaEntryProvider(component) }
    )
}

// When user navigates to AuthRoute:
entry<AuthRoute> { ... }  // ← NOT FOUND - Empty provider!
// RESULT: Navigation fails, screen doesn't load
```

### Expected Behavior (Full Component)

```kotlin
// App uses fully generated Katana
component.Provide {
    NavDisplay(
        backStack = backStack,
        entryProvider = entryProvider { getKatanaEntryProvider(component) }
    )
}

// When user navigates to AuthRoute:
entry<AuthRoute> { navKey ->
    val viewModel = katanaViewModel(AuthViewModel::class, component, navKey)
    AuthScreen(viewModel = viewModel)
}
// RESULT: ViewModel is instantiated, dependencies injected, screen loads ✓
```

---

## Generation Checklist

For the component to be generated with routes, **ALL** of these must pass:

| Check | File | Status | Verification |
|-------|------|--------|--------------|
| @KatanaApp present | App.kt | ✅ | Line 13 has `@KatanaApp` |
| At least 1 @Screen | AuthScreen.kt | ✅ | Line 37 has `@Screen(...)` |
| @KatanaViewModel on ViewModel | AuthViewModel.kt | ✅ | Line 13 has `@KatanaViewModel` |
| @Inject constructor on ViewModel | AuthViewModel.kt | ✅ | Line 14 has `@Inject` |
| ViewModel extends ViewModel class | AuthViewModel.kt | ✅ | Line 14 extends `ViewModel` |
| All constructor params provided | AuthViewModel.kt | ❌ | `SupabaseClient` provider missing |
| KSP processor configured | build.gradle.kts | ✅ | Lines 72-75, 81-84 |
| Module included in settings | settings.gradle.kts | ✅ | Lines 40-44 |
| composeApp depends on feature module | build.gradle.kts | ✅ | Lines 48-49 |

**First failure point**: `SupabaseClient` not provided

---

## Step-by-Step to Fix

### 1. Verify SupabaseClient is not provided

```bash
grep -r "@Provides" feature/auth/ | grep -i supabase
# Should return: (nothing)
```

### 2. Create AuthModule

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

### 3. Configure KSP in feature/auth/impl

**File**: `feature/auth/impl/build.gradle.kts`

Add KSP configuration if not already present:

```kotlin
plugins {
  // ... existing plugins ...
  alias(libs.plugins.ksp)
}

dependencies {
  add("kspCommonMainMetadata", projects.shared.katana.compiler)
  add("kspAndroid", projects.shared.katana.compiler)
  add("kspIosArm64", projects.shared.katana.compiler)
  add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
```

### 4. Update composeApp dependencies

**File**: `composeApp/build.gradle.kts`

Add if not present:

```kotlin
commonMain {
  dependencies {
    implementation(projects.feature.auth.impl)  // ← Add this
    implementation(projects.feature.auth.ui)    // Already there
  }
}
```

### 5. Rebuild

```bash
./gradlew clean build
```

### 6. Verify

Check the generated file:

```bash
cat composeApp/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaComponent.kt
```

Should now show:
- ✅ `entry<AuthRoute> { ... }` in entry provider
- ✅ `provideSupabaseClient()` method
- ✅ `provideAuthViewModel()` method
- ✅ `AuthViewModel` in getFactory() when statement
- ✅ `AuthRoute` in polymorphic serializers module

---

## Success Criteria

Once fixed, you should see:

```kotlin
// SIGNATURE 1: Multiple cases in inject()
override fun <T : Any> inject(clazz: KClass<T>): T {
    return when (clazz) {
        AuthViewModel::class -> ...  // ← NEW
        SupabaseClient::class -> ...  // ← NEW
        else -> error(...)
    }
}

// SIGNATURE 2: Multiple cases in getFactory()
override fun <T : ViewModel> getFactory(modelClass: KClass<T>, ...): Factory {
    return when (modelClass) {
        AuthViewModel::class -> ...  // ← NEW
        else -> error(...)
    }
}

// SIGNATURE 3: Navigation entries
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(component: KatanaComponent) {
    val katanaComponent = component as KatanaComponent
    entry<AuthRoute> { navKey ->  // ← NEW
        val viewModel = katanaViewModel(...)
        AuthScreen(viewModel = viewModel)
    }
}

// SIGNATURE 4: Serialization configuration
fun getKatanaSavedStateConfiguration(): SavedStateConfiguration {
    return SavedStateConfiguration {
        serializersModule = SerializersModule {
            polymorphic(NavKey::class) {
                subclass(AuthRoute::class)  // ← NEW
            }
        }
    }
}
```

---

## Comparison Table

| Aspect | Current | Expected |
|--------|---------|----------|
| **Component Classes Count** | 0 | 1+ (@Module) |
| **Provider Methods** | 0 | 2+ (SupabaseClient, AuthViewModel) |
| **inject() cases** | 0 | 2+ |
| **getFactory() cases** | 0 | 1+ |
| **Navigation Entries** | 0 | 1+ |
| **NavKey Subclasses** | 0 | 1+ |
| **Can navigate to AuthRoute** | ❌ | ✅ |
| **AuthViewModel instantiated** | ❌ | ✅ |
| **SupabaseClient injected** | ❌ | ✅ |

---

## Conclusion

The empty component generation indicates that the dependency resolution phase failed before the generation phase completed. The missing `@Module` with `@Provides fun provideSupabaseClient()` is the most likely culprit. Once added and the build is cleaned and recompiled, the processor will successfully generate a complete and functional DI component with all routes registered.
