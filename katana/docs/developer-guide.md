# Developer Guide

This guide documents the day-to-day Katana usage model.

## Annotation model

- `@Inject`: marks injectable constructors/classes
- `@Module`: marks a provider container
- `@Provides`: marks provider methods inside a module
- `@Binds`: declares alias bindings (`ReturnType <- parameterType`) inside a module
- `@InstallIn`: declares component target (e.g., `SingletonComponent`)
- `@KatanaViewModel`: marks DI-enabled ViewModels
- `@Screen`: binds navigation key + composable screen + optional explicit ViewModel
- `@KatanaApp`: app entry composable marker

## Runtime APIs

- `katanaInject<T>()`: resolve dependencies from current `KatanaComponent`
- `katanaViewModel<T>(navKey?)`: resolve ViewModels through generated `ViewModelFactoryProvider`

## Screen and ViewModel mapping

For `@Screen`:

1. If `viewModel` is explicitly set, that class is used.
2. Else processor tries `<ScreenName>ViewModel`.
3. Else processor searches package-local `@KatanaViewModel` candidates.
4. If multiple candidates are found, build fails with ambiguity error.

## Dependency validation behavior

Compile-time checks include:

- ViewModel must inherit from `androidx.lifecycle.ViewModel`.
- ViewModel must have an `@Inject` constructor.
- Constructor parameters must be provided by:
  - a `@Provides` function, or
  - a `@Binds` alias, or
  - an `@Inject`-annotated class, or
  - the matching `navKey` (for screen-bound ViewModels).
- `@Binds` rules:
  - exactly one parameter
  - return type assignable from parameter type
  - cannot be combined with `@Provides` on the same method
  - participates in singleton/install validation like other bindings

## Common issues

- Missing provider:
  - Add `@Provides` or `@Inject` constructor.
- Screen ambiguity:
  - Set `viewModel = YourViewModel::class` in `@Screen`.
- Component not found in composition:
  - Ensure app is wrapped in generated Katana runtime entry.

## Multi-module notes

The processor writes metadata under `META-INF/katana/metadata.json` and aggregates module/injected symbols across modules.

To avoid generation collisions:

- Avoid duplicate simple names for `@Module` classes across modules.
- Avoid duplicate simple names for `@Inject` classes across modules.
