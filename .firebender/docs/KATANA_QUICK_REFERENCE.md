# Katana DI – Quick Reference

## TL;DR: 5-Minute Integration

### 1. Add to your `build.gradle.kts`:

```kotlin
dependencies {
    implementation(projects.shared.katana.core)
}
dependencies {
    add("kspCommonMainMetadata", projects.shared.katana.compiler)
    add("kspAndroid", projects.shared.katana.compiler)
    // ... repeat for other platforms
}
```

### 2. Define a module:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
class AppModule {
    @Provides
    fun provideSomething(): String = "value"
}
```

### 3. Mark a ViewModel:

```kotlin
@KatanaViewModel
class MyViewModel @Inject constructor(
    private val something: String
) : ViewModel()
```

### 4. Register a screen:

```kotlin
@Screen(navKey = NavKey.Home::class)
@Composable
fun Home(viewModel: MyViewModel) {
    val injected = katanaInject<String>()
}
```

### 5. Mark app entry:

```kotlin
@KatanaApp
@Composable
fun App() { }
```

### 6. Build: `./gradlew build`

---

## Key Annotations

| Annotation | Use |
|-----------|-----|
| `@Module` | Container for providers |
| `@Provides` | Provider method inside `@Module` |
| `@Inject` | Injectable constructor or class |
| `@InstallIn(SingletonComponent::class)` | Declare module scope |
| `@KatanaViewModel` | Mark ViewModel for injection (must extend `ViewModel`) |
| `@Screen(navKey = ..., viewModel = ?)` | Register composable screen |
| `@KatanaApp` | Mark top-level composable entry point |

---

## Key Functions

```kotlin
katanaInject<T>()                    // Get dependency in @Composable
katanaViewModel<T>(navKey?)          // Get ViewModel in @Composable
```

---

## File Structure

```
shared/katana/
├── core/           # Annotations + runtime APIs
├── compiler/       # KSP processor
├── library/        # Example multi-platform library
└── sample/         # Full example app
```

---

## Common Errors & Fixes

| Error | Fix |
|-------|-----|
| "No KatanaComponent provided" | Wrap app in `@KatanaApp` |
| "Missing provider" | Add `@Provides` or `@Inject` constructor |
| "Ambiguous ViewModel" | Set explicit `viewModel = YourViewModel::class` in `@Screen` |
| "ViewModel must extend ViewModel" | Inherit from `androidx.lifecycle.ViewModel` |
| "Naming collision" | Rename `@Module` / `@Inject` class to avoid duplicates across modules |

---

## Build & Debug

```bash
# Build all (triggers KSP)
./gradlew build

# Processor tests
./gradlew :shared:katana:compiler:test

# Generated code location
build/generated/ksp/*/kotlin/
```

---

## Multi-Module Example

**Library module** (`shared/katana/library/build.gradle.kts`):

```kotlin
@Module
@InstallIn(SingletonComponent::class)
class LibraryModule {
    @Provides
    fun provideLibraryMessage(): String = "Hello from Library!"
}
```

App automatically inherits library providers via metadata aggregation.

---

## References

- **Setup**: `shared/katana/docs/getting-started.md`
- **Usage**: `shared/katana/docs/developer-guide.md`
- **Internals**: `shared/katana/docs/architecture.md`
- **Examples**: `shared/katana/sample/src/commonMain/kotlin/katana/sample/`

---

**Status**: Experimental (APIs may change)
**KMP & Compose Multiplatform**: Supported
**Targets**: Android, iOS, JVM, JS, WASM
