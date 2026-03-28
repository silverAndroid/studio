package dev.rururu.cops.shared.di.compiler.model

enum class BindingKind {
  CONTRIBUTES_BINDING,
  CONTRIBUTES_INTO_SET,
  INJECT_CONSTRUCTOR,
}

data class QualifierRef(val type: String, val namedValue: String? = null)

data class KeyRef(val type: String, val qualifier: QualifierRef? = null) {
  val id: String = qualifier?.let { "$type|${it.type}|${it.namedValue.orEmpty()}" } ?: type
}

data class DependencyRef(
  val key: KeyRef,
  val optional: Boolean = false,
  val lazy: Boolean = false,
  val setElementType: String? = null,
)

data class BindingRef(
  val key: KeyRef,
  val implementationType: String,
  val scope: String,
  val kind: BindingKind,
  val dependencies: List<DependencyRef>,
  val source: String,
  val contributesToSet: Boolean = false,
  val isObject: Boolean = false,
)

data class RootRequestRef(val propertyName: String, val key: KeyRef)

data class ComponentRootRef(
  val componentType: String,
  val scope: String,
  val requests: List<RootRequestRef>,
)

data class GraphIr(
  val bindings: List<BindingRef>,
  val setBindings: List<BindingRef>,
  val roots: List<ComponentRootRef>,
  val isAggregatorModule: Boolean,
)

data class GraphDiagnostic(val message: String, val source: String? = null)
