# Katana

Katana is an experimental Hilt-inspired dependency injection toolkit for Kotlin Multiplatform and Compose Multiplatform.

## What it provides

- Hilt-style annotations such as `@Inject`, `@Module`, `@Provides`, `@InstallIn`.
- Compose-first runtime APIs like `katanaInject()` and `katanaViewModel()`.
- KSP-based code generation via the Katana compiler module.
- Navigation 3 screen wiring via `@Screen`.

## Modules

Only `:katana:core` and `:katana:compiler` are currently included in the root build.

- `core/`: public annotations and runtime APIs.
- `compiler/`: KSP processor that validates graphs and generates component code.
- `library/`: example KMP library module; reference material unless included in `settings.gradle.kts`.
- `sample/`: Compose Multiplatform sample app showing usage patterns; reference material unless included in `settings.gradle.kts`.
- `conductor/`: planning and design material.

## Quick start

### 1) Add modules/dependencies

Use `:katana:core` in common code and wire KSP to `:katana:compiler` for each target that needs generated Katana code.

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

## Useful checks

```bash
./gradlew :katana:compiler:test
./gradlew :katana:core:allTests
```

Verify current task paths against the root `settings.gradle.kts` before adding or documenting new Katana modules.

## Docs

- [Getting started](docs/getting-started.md)
- [Developer guide](docs/developer-guide.md)
- [Architecture](docs/architecture.md)
- [Agent handbook](docs/agents.md)

## Agent quick rules

If you are using an AI coding agent, see [AGENTS.md](AGENTS.md) first.

## Current status

This project is evolving quickly and APIs/generation details may change.
