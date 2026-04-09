package katana.processor.validation

import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSClassDeclaration
import katana.processor.KatanaProcessorException
import katana.processor.model.BindingEntry
import katana.processor.model.BindingKey
import katana.processor.model.BindingScope
import katana.processor.model.ScreenInfo
import katana.processor.util.findQualifier
import katana.processor.util.getAnnotationsByType

class GraphValidator(private val logger: KSPLogger) {
  fun getProvidedBindings(modules: List<KSClassDeclaration>): Set<BindingEntry> {
    val entries = linkedSetOf<BindingEntry>()
    modules.forEach { module ->
      val installInAnnotations = module.getAnnotationsByType("katana.InstallIn").toList()
      val hasSingleton = module.getAnnotationsByType("katana.Singleton").any()
      val installInTargetDecl =
        installInAnnotations
          .firstOrNull()
          ?.arguments
          ?.firstOrNull { it.name?.asString() == "value" }
          ?.value
          ?.let { value ->
            when (value) {
              is com.google.devtools.ksp.symbol.KSType ->
                value.declaration.qualifiedName?.asString()

              else -> value.toString()
            }
          }
      val isInstallInSingleton = installInTargetDecl == "katana.SingletonComponent"
      val moduleScope =
        if (isInstallInSingleton || hasSingleton) BindingScope.SINGLETON else BindingScope.SCREEN

      if (hasSingleton && installInAnnotations.isNotEmpty() && !isInstallInSingleton) {
        val message =
          "[Katana] @Singleton module '${module.qualifiedName?.asString()}' must be installed in SingletonComponent when @InstallIn is present."
        logger.error(message, module)
        throw KatanaProcessorException(message)
      }

      module.getDeclaredFunctions().forEach { function ->
        if (function.getAnnotationsByType("katana.Provides").any()) {
          val resolved = function.returnType?.resolve()
          val returnType = resolved?.declaration?.qualifiedName?.asString()
          if (resolved == null || resolved.isError || returnType == null) {
            val message =
              "[Katana] Unresolved @Provides return type for '${module.qualifiedName?.asString()}.${function.simpleName.asString()}'."
            logger.error(message, function)
            throw KatanaProcessorException(message)
          }

          val functionHasSingleton = function.getAnnotationsByType("katana.Singleton").any()
          val functionScope = if (functionHasSingleton) BindingScope.SINGLETON else moduleScope
          if (functionHasSingleton && installInAnnotations.isNotEmpty() && !isInstallInSingleton) {
            val message =
              "[Katana] @Singleton @Provides '${module.qualifiedName?.asString()}.${function.simpleName.asString()}' cannot be installed in non-singleton component '${installInTargetDecl ?: "unknown"}'."
            logger.error(message, function)
            throw KatanaProcessorException(message)
          }

          entries.add(
            BindingEntry(
              key = BindingKey(returnType, findQualifier(function)),
              scope = functionScope,
            )
          )
        }
      }
    }
    return entries
  }

  fun validateGraph(
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
    providedTypes: Set<String>,
    externalProviderKeys: Set<BindingKey>,
    screenInfos: List<ScreenInfo>,
  ) {
    val localInjectables =
      (injectedClasses + viewModels)
        .mapNotNull { it.qualifiedName?.asString()?.let { type -> BindingKey(type, null) } }
        .toSet()

    val parsedProvidedTypes = providedTypes.mapNotNull(::parseBindingKey).toSet()

    validateRestrictedInjectionTargets(modules, injectedClasses, viewModels)

    injectedClasses.forEach {
      validateConstructor(
        it,
        parsedProvidedTypes,
        externalProviderKeys,
        screenInfos,
        localInjectables,
        allowNavigatorDependencyWithoutBinding = false,
      )
    }

    viewModels.forEach { vm ->
      val superTypes = vm.superTypes.map { it.resolve().declaration.qualifiedName?.asString() }
      if (
        !superTypes.contains("androidx.lifecycle.ViewModel") &&
          !superTypes.contains("org.jetbrains.androidx.lifecycle.ViewModel")
      ) {
        val message =
          "@KatanaViewModel annotated class '${vm.qualifiedName?.asString()}' must inherit from 'androidx.lifecycle.ViewModel'"
        logger.error(message, vm)
        throw KatanaProcessorException(message)
      }

      val hasInjectConstructor =
        vm.primaryConstructor?.getAnnotationsByType("katana.Inject")?.any() ?: false
      if (!hasInjectConstructor) {
        val message =
          "@KatanaViewModel annotated class '${vm.qualifiedName?.asString()}' must have an @Inject constructor"
        logger.error(message, vm)
        throw KatanaProcessorException(message)
      }

      validateConstructor(
        vm,
        parsedProvidedTypes,
        externalProviderKeys,
        screenInfos,
        localInjectables,
        allowNavigatorDependencyWithoutBinding = true,
      )
    }
  }

  private fun validateRestrictedInjectionTargets(
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
  ) {
    data class RestrictedType(val qualifiedName: String, val label: String)

    val restrictedTypes =
      listOf(
        RestrictedType("dev.rururu.navigation.api.Navigator", "Navigator"),
        RestrictedType("dev.rururu.snackbar.api.SnackbarChannel", "SnackbarChannel"),
      )

    fun checkConstructor(target: KSClassDeclaration, isViewModel: Boolean) {
      target.primaryConstructor?.parameters?.forEach { param ->
        val type = param.type.resolve().declaration.qualifiedName?.asString() ?: return@forEach
        restrictedTypes.forEach { restricted ->
          if (type == restricted.qualifiedName && !isViewModel) {
            val message =
              "[Katana] ${restricted.label} can only be injected into @KatanaViewModel classes. Found in '${target.qualifiedName?.asString()}'."
            logger.error(message, param)
            throw KatanaProcessorException(message)
          }
        }
      }
    }

    injectedClasses.forEach { checkConstructor(it, isViewModel = false) }
    viewModels.forEach { checkConstructor(it, isViewModel = true) }

    modules.forEach { module ->
      module.getDeclaredFunctions().forEach { function ->
        if (!function.getAnnotationsByType("katana.Provides").any()) return@forEach
        function.parameters.forEach { param ->
          val type = param.type.resolve().declaration.qualifiedName?.asString() ?: return@forEach
          restrictedTypes.forEach { restricted ->
            if (type == restricted.qualifiedName) {
              val message =
                "[Katana] ${restricted.label} can only be injected into @KatanaViewModel classes. Found as @Provides parameter '${module.qualifiedName?.asString()}.${function.simpleName.asString()}'."
              logger.error(message, param)
              throw KatanaProcessorException(message)
            }
          }
        }
      }
    }
  }

  private fun validateConstructor(
    ksClass: KSClassDeclaration,
    providedTypes: Set<BindingKey>,
    externalProviderKeys: Set<BindingKey>,
    screenInfos: List<ScreenInfo>,
    localInjectables: Set<BindingKey>,
    allowNavigatorDependencyWithoutBinding: Boolean,
  ) {
    ksClass.primaryConstructor?.parameters?.forEach { param ->
      val paramType = param.type.resolve()
      if (paramType.isError) {
        val message =
          "[Katana] Unresolved constructor dependency type '${param.type}' in '${ksClass.qualifiedName?.asString()}'."
        logger.error(message, param)
        throw KatanaProcessorException(message)
      }
      val qualified = paramType.declaration.qualifiedName?.asString()
      val paramQualifier = findQualifier(param)
      val isNavKey =
        screenInfos.any {
          it.viewModelQualifiedName == ksClass.qualifiedName?.asString() &&
            it.navKeyQualifiedName == qualified
        }
      if (qualified != null) {
        val qualifiedKey = BindingKey(qualified, paramQualifier)
        val fallbackKey = BindingKey(qualified, null)
        val isNavigatorDependencyWithoutBinding =
          allowNavigatorDependencyWithoutBinding &&
            qualified == "dev.rururu.navigation.api.Navigator" &&
            paramQualifier == null
        if (
          !providedTypes.contains(qualifiedKey) &&
            !externalProviderKeys.contains(qualifiedKey) &&
            !providedTypes.contains(fallbackKey) &&
            !externalProviderKeys.contains(fallbackKey) &&
            !localInjectables.contains(fallbackKey) &&
            !isNavKey &&
            !isNavigatorDependencyWithoutBinding
        ) {
          val message = buildString {
            append("\n[Katana] Dependency injection error!\n")
            append("----------------------------------------------------------------\n")
            append("Type '$qualified' is required by '${ksClass.qualifiedName?.asString()}'")
            if (!paramQualifier.isNullOrBlank()) {
              append(" with qualifier '$paramQualifier'")
            }
            append("\n")
            append(
              "but it is not provided by local @Module/@Inject bindings in this feature subcomponent.\n\n"
            )
            append("Fix options:\n")
            append("1. Add an @Inject class for '$qualified' in this module.\n")
            append("2. Add a @Provides method for '$qualified' in a local @Module.\n")
            append("----------------------------------------------------------------\n")
          }
          logger.error(message, ksClass)
          throw KatanaProcessorException(message)
        }
      }
    }
  }

  private fun parseBindingKey(raw: String): BindingKey? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    val parts = trimmed.split('|', limit = 2)
    val type = parts.firstOrNull()?.trim().orEmpty()
    if (type.isBlank()) return null
    val qualifier = parts.getOrNull(1)?.trim()?.ifBlank { null }
    return BindingKey(type = type, qualifier = qualifier)
  }
}
