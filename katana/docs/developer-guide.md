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
- `@KatanaAndroidEntryPoint`: marks Android classes (like Activities) for automated member injection

## Runtime APIs

- `katanaInject<T>()`: resolve dependencies from current `KatanaComponent` inside Composable functions
- `katanaViewModel<T>(navKey?)`: resolve ViewModels through generated `ViewModelFactoryProvider`
- `katanaInject()`: generated extension function on classes annotated with `@KatanaAndroidEntryPoint` to perform member injection
- `Context.katanaComponent`: generated extension property on `Context` to retrieve or create the cached root component

## Android Entry Points

For classes annotated with `@KatanaAndroidEntryPoint` (e.g. `MainActivity`):

1. The processor generates `KatanaAndroidExtensions.kt` containing:
   - A file-private cached root component instance.
   - A `Context.katanaComponent` extension property that lazily creates and caches the root component (attaching the `applicationContext` as a dependency under `KatanaCreationExtras.APPLICATION_CONTEXT`).
2. The processor generates a class-specific `Foo_KatanaInject.kt` extension file:
   - If `Foo` is a subclass of `android.content.Context` (like Activities or Services), it generates `fun Foo.katanaInject()`.
   - If `Foo` does not inherit from `Context`, it generates `fun Foo.katanaInject(context: Context)`.
   - Calling `katanaInject()` automatically resolves and assigns all properties annotated with `@Inject` (with support for qualifiers like `@ApplicationContext`).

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
