# Getting Started with Katana

This guide helps you set up Katana in a Kotlin Multiplatform project.

## Prerequisites

- Kotlin Multiplatform project
- KSP enabled
- Compose Multiplatform + Lifecycle ViewModel usage (for ViewModel APIs)

## 1) Add dependencies

At minimum:

- Add `katana-core` to `commonMain`
- Add KSP processor dependency to all relevant targets (`kspCommonMainMetadata`, `kspAndroid`, iOS targets, etc.)

Follow the same target wiring pattern used in this repository's `library` and `sample` modules.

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

## Notes

- `@KatanaViewModel` classes must extend `ViewModel` and have an `@Inject` constructor.
- Missing dependencies are reported at compile-time by the processor.
- For screen-viewmodel ambiguity, specify `viewModel = ...` explicitly in `@Screen`.
