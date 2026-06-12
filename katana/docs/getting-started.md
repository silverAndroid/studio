# Getting Started with Katana

This guide helps you set up Katana in a Kotlin Multiplatform project.

## Prerequisites

- Kotlin Multiplatform project.
- KSP enabled.
- Compose Multiplatform + Lifecycle ViewModel usage for ViewModel APIs.

## 1) Add dependencies

At minimum:

- Add the Katana runtime module (`:katana:core` in this repository) to `commonMain`.
- Add the Katana compiler module (`:katana:compiler` in this repository) as a KSP processor dependency to all relevant targets, such as `kspCommonMainMetadata`, `kspAndroid`, and iOS targets.

Follow the same target wiring pattern used by currently included repository modules such as `composeApp` and feature UI modules.

## 2) Define your dependencies

Use `@Module` and `@Provides` for provided objects:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
class AppModule {
    @Provides
    fun provideBaseUrl(): String = "https://api.example.com"
}
```

Use `@Inject` constructors for classes:

```kotlin
@Inject
class UserRepository @Inject constructor(
    private val baseUrl: String
)
```

## 3) Create a ViewModel

```kotlin
@KatanaViewModel
class HomeViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel()
```

## 4) Register screens

```kotlin
@Screen(navKey = AppNavKey.Home::class, viewModel = HomeViewModel::class)
@Composable
fun homeScreen(viewModel: HomeViewModel) {
    val message = katanaInject<String>()
}
```

## 5) Mark app entry point

```kotlin
@KatanaApp
@Composable
fun app() {}
```

## 6) Build

Run a build so KSP can generate component and navigation wiring.

Useful checks for the currently included Katana modules:

```bash
./gradlew :katana:compiler:test
./gradlew :katana:core:allTests
```

## 7) Android integration (Optional)

To inject dependencies into Android framework classes like Activities:

1. Enable KSP in your Android application module (e.g. `androidApp/build.gradle.kts`):
   ```kotlin
   plugins {
       alias(libs.plugins.ksp)
   }
   dependencies {
       ksp(projects.katana.compiler)
   }
   ```
2. Annotate your Activity with `@KatanaAndroidEntryPoint` and annotate target properties with `@Inject`:
   ```kotlin
   @KatanaAndroidEntryPoint
   class MainActivity : ComponentActivity() {
       @Inject lateinit var tokenStorage: TokenStorage

       override fun onCreate(savedInstanceState: Bundle?) {
           // Triggers member injection automatically
           katanaInject()
           super.onCreate(savedInstanceState)

           setContent {
               // Access the cached root component via katanaComponent extension
               Katana_App(component = katanaComponent)
           }
       }
   }
   ```

## Notes

- `@KatanaViewModel` classes must extend `ViewModel` and have an `@Inject` constructor.
- Missing dependencies are reported at compile time by the compiler module.
- For screen-viewmodel ambiguity, specify `viewModel = ...` explicitly in `@Screen`.
- Verify module paths against the root `settings.gradle.kts` before documenting or running new Katana tasks.
