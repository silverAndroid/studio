package katana

import kotlin.reflect.KClass

/** Marks the top-level @Composable function as the Katana entry point. */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class KatanaApp

/** Identifies injectable constructors, methods, and fields. */
@Target(
  AnnotationTarget.CONSTRUCTOR,
  AnnotationTarget.FUNCTION,
  AnnotationTarget.FIELD,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.CLASS,
)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class Inject

/** Marks a class as a Katana module. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class Module

/** Marks a function as a provider in a [Module]. */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class Provides

/**
 * Declares an alias binding in a [Module].
 *
 * The annotated function must have exactly one parameter whose type is assignable to the function
 * return type. Katana binds by signature (return type <- parameter type).
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class Binds

/** Specifies the component in which the annotated binding should be installed. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class InstallIn(val value: KClass<*>)

/**
 * Marks a binding as app-wide singleton.
 *
 * Scope precedence:
 * - `@InstallIn(SingletonComponent::class)` or `@Singleton` => singleton
 * - otherwise bindings are screen-scoped by default.
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class Singleton

/** Marks a ViewModel for injection and lifecycle management. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class KatanaViewModel

/** Meta-annotation for DI qualifier annotations. */
@Target(AnnotationTarget.ANNOTATION_CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class Qualifier

/** Qualifies an Android application [android.content.Context] binding. */
@Qualifier
@Target(
  AnnotationTarget.VALUE_PARAMETER,
  AnnotationTarget.FIELD,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.FUNCTION,
)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class ApplicationContext

/** Qualifies an Android activity [android.content.Context] binding. */
@Qualifier
@Target(
  AnnotationTarget.VALUE_PARAMETER,
  AnnotationTarget.FIELD,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.FUNCTION,
)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class ActivityContext

/** Marks an Android class (e.g. Activity) for generated member injection. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class KatanaAndroidEntryPoint

/** Marks a Composable for scoped dependency injection (e.g., within Navigation 3). */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class Screen(val navKey: KClass<*>, val viewModel: KClass<*> = Any::class)
