package dev.rururu.cops.shared.di.annotations

import kotlin.reflect.KClass

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class Component(val scope: KClass<*>)

@Target(AnnotationTarget.CLASS) @Retention(AnnotationRetention.BINARY) annotation class Module

@Target(AnnotationTarget.FUNCTION) @Retention(AnnotationRetention.BINARY) annotation class Provides

@Target(AnnotationTarget.FUNCTION) @Retention(AnnotationRetention.BINARY) annotation class Binds

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
annotation class IntoSet

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class ContributesBinding(val scope: KClass<*>)

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class ContributesIntoSet(val scope: KClass<*>)

@Target(AnnotationTarget.CLASS, AnnotationTarget.CONSTRUCTOR)
@Retention(AnnotationRetention.BINARY)
annotation class Inject

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.BINARY)
annotation class Assisted

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class AssistedFactory

@Target(AnnotationTarget.ANNOTATION_CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class Qualifier

@Target(AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.FIELD, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
annotation class Named(val value: String)

@Target(AnnotationTarget.CLASS) @Retention(AnnotationRetention.BINARY) annotation class GraphRoot

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class GeneratedSetContributionIndex
