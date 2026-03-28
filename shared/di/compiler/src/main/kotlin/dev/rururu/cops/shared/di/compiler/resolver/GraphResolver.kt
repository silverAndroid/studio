package dev.rururu.cops.shared.di.compiler.resolver

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSType
import dev.rururu.cops.shared.di.compiler.model.BindingKind
import dev.rururu.cops.shared.di.compiler.model.BindingRef
import dev.rururu.cops.shared.di.compiler.model.ComponentRootRef
import dev.rururu.cops.shared.di.compiler.model.DependencyRef
import dev.rururu.cops.shared.di.compiler.model.GraphIr
import dev.rururu.cops.shared.di.compiler.model.KeyRef
import dev.rururu.cops.shared.di.compiler.model.QualifierRef
import dev.rururu.cops.shared.di.compiler.model.RootRequestRef

private const val ANNO_COMPONENT = "dev.rururu.cops.shared.di.annotations.Component"
private const val ANNO_CONTRIB_BINDING = "dev.rururu.cops.shared.di.annotations.ContributesBinding"
private const val ANNO_CONTRIB_INTO_SET = "dev.rururu.cops.shared.di.annotations.ContributesIntoSet"
private const val ANNO_INJECT = "dev.rururu.cops.shared.di.annotations.Inject"
private const val ANNO_QUALIFIER = "dev.rururu.cops.shared.di.annotations.Qualifier"
private const val ANNO_NAMED = "dev.rururu.cops.shared.di.annotations.Named"

class GraphResolver(private val logger: KSPLogger) {
  fun resolve(resolver: Resolver): GraphIr {
    val contributesBinding =
      resolver
        .getSymbolsWithAnnotation(ANNO_CONTRIB_BINDING)
        .filterIsInstance<KSClassDeclaration>()
        .mapNotNull { bindingForContributesBinding(it) }
        .toList()

    val contributesIntoSet =
      resolver
        .getSymbolsWithAnnotation(ANNO_CONTRIB_INTO_SET)
        .filterIsInstance<KSClassDeclaration>()
        .mapNotNull { bindingForContributesIntoSet(it) }
        .toList()

    val injectConstructors =
      resolver
        .getSymbolsWithAnnotation(ANNO_INJECT)
        .filterIsInstance<KSFunctionDeclaration>()
        .filter { it.simpleName.asString() == "<init>" }
        .mapNotNull { bindingForInjectConstructor(it) }
        .toList()

    val roots =
      resolver
        .getSymbolsWithAnnotation(ANNO_COMPONENT)
        .filterIsInstance<KSClassDeclaration>()
        .mapNotNull { rootForComponent(it) }
        .toList()

    val isAggregatorModule = roots.isNotEmpty()

    return GraphIr(
      bindings = (contributesBinding + injectConstructors).distinctBy { it.key.id + it.scope },
      setBindings = contributesIntoSet.distinctBy { it.implementationType + it.scope },
      roots = roots,
      isAggregatorModule = isAggregatorModule,
    )
  }

  private fun bindingForContributesBinding(type: KSClassDeclaration): BindingRef? {
    val scope = scopeFrom(type, ANNO_CONTRIB_BINDING) ?: return null
    val exposedType =
      type.superTypes
        .map { it.resolve().declaration.qualifiedName?.asString().orEmpty() }
        .firstOrNull { it.isNotBlank() && it != "kotlin.Any" }
        ?: type.qualifiedName?.asString()
        ?: return null
    val key = KeyRef(type = exposedType, qualifier = qualifierFrom(type.annotations))
    val deps = constructorDependencies(type)
    return BindingRef(
      key = key,
      implementationType = type.qualifiedName!!.asString(),
      scope = scope,
      kind = BindingKind.CONTRIBUTES_BINDING,
      dependencies = deps,
      source = type.qualifiedName!!.asString(),
      contributesToSet = false,
      isObject = type.classKind == ClassKind.OBJECT,
    )
  }

  private fun bindingForContributesIntoSet(type: KSClassDeclaration): BindingRef? {
    val scope = scopeFrom(type, ANNO_CONTRIB_INTO_SET) ?: return null
    val exposedType =
      type.superTypes
        .map { it.resolve().declaration.qualifiedName?.asString().orEmpty() }
        .firstOrNull { it.isNotBlank() && it != "kotlin.Any" } ?: return null
    val key = KeyRef(type = exposedType, qualifier = qualifierFrom(type.annotations))
    return BindingRef(
      key = key,
      implementationType = type.qualifiedName!!.asString(),
      scope = scope,
      kind = BindingKind.CONTRIBUTES_INTO_SET,
      dependencies = constructorDependencies(type),
      source = type.qualifiedName!!.asString(),
      contributesToSet = true,
      isObject = type.classKind == ClassKind.OBJECT,
    )
  }

  private fun bindingForInjectConstructor(ctor: KSFunctionDeclaration): BindingRef? {
    val owner = ctor.parentDeclaration as? KSClassDeclaration ?: return null
    if (
      owner.annotations.any {
        it.shortName.asString() == "ContributesBinding" ||
          it.shortName.asString() == "ContributesIntoSet"
      }
    ) {
      return null
    }
    val key =
      KeyRef(
        type = owner.qualifiedName?.asString() ?: return null,
        qualifier = qualifierFrom(owner.annotations),
      )
    val scope = "dev.rururu.cops.shared.di.runtime.AppRootScope"
    return BindingRef(
      key = key,
      implementationType = owner.qualifiedName!!.asString(),
      scope = scope,
      kind = BindingKind.INJECT_CONSTRUCTOR,
      dependencies =
        ctor.parameters.map { param ->
          DependencyRef(
            key =
              KeyRef(
                type = param.type.resolve().declaration.qualifiedName?.asString().orEmpty(),
                qualifier = qualifierFrom(param.annotations),
              ),
            lazy = isKotlinLazy(param.type.resolve()),
          )
        },
      source = owner.qualifiedName!!.asString(),
      contributesToSet = false,
      isObject = owner.classKind == ClassKind.OBJECT,
    )
  }

  private fun rootForComponent(component: KSClassDeclaration): ComponentRootRef? {
    val scope = scopeFrom(component, ANNO_COMPONENT) ?: return null
    val requests =
      component
        .getAllProperties()
        .mapNotNull { property -> rootRequestForProperty(property) }
        .toList()
    return ComponentRootRef(
      componentType = component.qualifiedName?.asString() ?: return null,
      scope = scope,
      requests = requests,
    )
  }

  private fun rootRequestForProperty(property: KSPropertyDeclaration): RootRequestRef? {
    val typeName = property.type.resolve().declaration.qualifiedName?.asString() ?: return null
    return RootRequestRef(
      propertyName = property.simpleName.asString(),
      key = KeyRef(type = typeName, qualifier = qualifierFrom(property.annotations)),
    )
  }

  private fun constructorDependencies(type: KSClassDeclaration): List<DependencyRef> {
    val primary = type.primaryConstructor ?: return emptyList()
    return primary.parameters.map { param ->
      val t = param.type.resolve()
      DependencyRef(
        key =
          KeyRef(
            type = t.declaration.qualifiedName?.asString().orEmpty(),
            qualifier = qualifierFrom(param.annotations),
          ),
        lazy = isKotlinLazy(t),
        setElementType = setElementTypeOf(t),
      )
    }
  }

  private fun isKotlinLazy(type: KSType): Boolean =
    type.declaration.qualifiedName?.asString() == "kotlin.Lazy" && type.arguments.isNotEmpty()

  private fun setElementTypeOf(type: KSType): String? {
    if (type.declaration.qualifiedName?.asString() != "kotlin.collections.Set") return null
    val element = type.arguments.firstOrNull()?.type?.resolve() ?: return null
    return element.declaration.qualifiedName?.asString()
  }

  private fun qualifierFrom(annotations: Sequence<KSAnnotation>): QualifierRef? {
    val named =
      annotations.firstOrNull {
        it.annotationType.resolve().declaration.qualifiedName?.asString() == ANNO_NAMED
      }
    if (named != null) {
      val value = named.arguments.firstOrNull { it.name?.asString() == "value" }?.value?.toString()
      return QualifierRef(type = ANNO_NAMED, namedValue = value)
    }

    val custom =
      annotations.firstOrNull {
        it.annotationType.resolve().declaration.annotations.any { meta ->
          meta.annotationType.resolve().declaration.qualifiedName?.asString() == ANNO_QUALIFIER
        }
      }
    return custom?.annotationType?.resolve()?.declaration?.qualifiedName?.asString()?.let {
      QualifierRef(it)
    }
  }

  private fun scopeFrom(type: KSClassDeclaration, annotationFqcn: String): String? {
    val annotation =
      type.annotations.firstOrNull {
        it.annotationType.resolve().declaration.qualifiedName?.asString() == annotationFqcn
      }

    val scopeArg = annotation?.arguments?.firstOrNull { it.name?.asString() == "scope" }?.value

    val scopeType =
      when (scopeArg) {
        is KSType -> scopeArg.declaration.qualifiedName?.asString()
        else -> scopeArg?.toString()?.removePrefix("class ")
      }

    if (scopeType == null) logger.error("Missing scope for ${type.qualifiedName?.asString()}")
    return scopeType
  }
}
