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

/** Specifies the component(s) in which the annotated module should be installed. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class InstallIn(val value: KClass<*>)

/** Marks a ViewModel for injection and lifecycle management. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class KatanaViewModel

/** Marks a Composable for scoped dependency injection (e.g., within Navigation 3). */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class Screen(val navKey: KClass<*>, val viewModel: KClass<*> = Any::class)
