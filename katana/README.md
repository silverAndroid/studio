# Katana

Katana is an experimental Hilt-inspired dependency injection toolkit for Kotlin Multiplatform and Compose Multiplatform.

## What it provides

- Hilt-style annotations such as `@Inject`, `@Module`, `@Provides`, `@InstallIn`
- Compose-first runtime APIs like `katanaInject()` and `katanaViewModel()`
- KSP-based code generation via `katana-processor`
- Navigation 3 screen wiring via `@Screen`

## Modules

- `katana-core`: Public annotations and runtime APIs
- `katana-processor`: KSP processor that validates graphs and generates component code
- `library`: Example KMP library module consuming Katana
- `sample`: Compose Multiplatform sample app showing usage patterns

## Quick start

### 1) Add modules/dependencies

Use `katana-core` in common code and wire KSP to `katana-processor` for each target.

### 2) Define modules and dependencies

Use `@Module` + `@Provides` for provided types and `@Inject` constructors for injectable classes.

### 3) Mark ViewModels and screens

Use `@KatanaViewModel` on `ViewModel` classes and `@Screen(navKey=..., viewModel=...)` on composables.

### 4) Mark app entry

Annotate your top-level composable with `@KatanaApp`.

## Core API example

```kotlin
@Module
@InstallIn(SingletonComponent::class)
class AppModule {
    @Provides
    fun provideMessage(): String = "Hello Katana"
}

@KatanaViewModel
class HomeViewModel @Inject constructor(
    private val message: String
) : ViewModel()

@Screen(navKey = SampleNavKey.Home::class, viewModel = HomeViewModel::class)
@Composable
fun homeScreen(viewModel: HomeViewModel) {
    val text = katanaInject<String>()
}

@KatanaApp
@Composable
fun app() {}
```

## Docs

- [Getting started](docs/getting-started.md)
- [Developer guide](docs/developer-guide.md)
- [Architecture](docs/architecture.md)
- [Agent handbook](docs/agents.md)

## Agent quick rules

If you are using an AI coding agent, see [AGENTS.md](AGENTS.md) first.

## Current status

This project is evolving quickly and APIs/generation details may change.
