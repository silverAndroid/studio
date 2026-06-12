package katana.processor.validation

import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import katana.processor.KatanaProcessorException
import katana.processor.model.BindingEntry
import katana.processor.model.BindingKey
import katana.processor.model.BindingKind
import katana.processor.model.BindingScope
import katana.processor.model.ScreenInfo
import katana.processor.util.findQualifier
import katana.processor.util.getAnnotationsByType

class GraphValidator(private val logger: KSPLogger) {
  fun getProvidedBindings(modules: List<KSClassDeclaration>): Set<BindingEntry> {
    val entries = linkedSetOf<BindingEntry>()
    modules.forEach { module ->
      val moduleScope = resolveModuleScope(module)
      module.getDeclaredFunctions().forEach { function ->
        val hasProvides = function.getAnnotationsByType("katana.Provides").any()
        val hasBinds = function.getAnnotationsByType("katana.Binds").any()
        if (!hasProvides && !hasBinds) return@forEach

        if (hasProvides && hasBinds) {
          val message =
            "[Katana] Method '${module.qualifiedName?.asString()}.${function.simpleName.asString()}' cannot use both @Provides and @Binds."
          logger.error(message, function)
          throw KatanaProcessorException(message)
        }

        if (hasProvides) {
          val returnType =
            resolveReturnTypeOrError(
              module = module,
              function = function,
              annotationName = "@Provides",
            )
          val functionScope = resolveBindingScope(module, function, moduleScope)
          entries.add(
            BindingEntry(
              key = BindingKey(returnType, findQualifier(function)),
              scope = functionScope,
              kind = BindingKind.PROVIDES,
            )
          )
        } else {
          val binds = validateAndCreateBindsBinding(module, function, moduleScope)
          entries.add(binds)
        }
      }
    }
    return entries
  }

  fun validateGraph(
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
    localBindings: Set<BindingEntry>,
    providedTypes: Set<String>,
    externalProviderKeys: Set<BindingKey>,
    screenInfos: List<ScreenInfo>,
  ) {
    val localInjectables =
      (injectedClasses + viewModels)
        .mapNotNull { it.qualifiedName?.asString()?.let { type -> BindingKey(type, null) } }
        .toSet()

    val parsedProvidedTypes = providedTypes.mapNotNull(::parseBindingKey).toMutableSet()
    parsedProvidedTypes += localBindings.map { it.key }
    parsedProvidedTypes += resolveAliasBindingKeys(localBindings)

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
      val hasInjectOnClass = vm.getAnnotationsByType("katana.Inject").any()
      if (!hasInjectConstructor && !hasInjectOnClass) {
        val message =
          "@KatanaViewModel annotated class '${vm.qualifiedName?.asString()}' must have @Inject on the class or constructor"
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

  private fun resolveModuleScope(module: KSClassDeclaration): BindingScope {
    val installInAnnotations = module.getAnnotationsByType("katana.InstallIn").toList()
    val hasSingleton = module.getAnnotationsByType("katana.Singleton").any()
    val installInTargetDecl = resolveInstallInTarget(module)
    val isInstallInSingleton = installInTargetDecl == "katana.SingletonComponent"

    if (hasSingleton && installInAnnotations.isNotEmpty() && !isInstallInSingleton) {
      val message =
        "[Katana] @Singleton module '${module.qualifiedName?.asString()}' must be installed in SingletonComponent when @InstallIn is present."
      logger.error(message, module)
      throw KatanaProcessorException(message)
    }

    return if (isInstallInSingleton || hasSingleton) BindingScope.SINGLETON else BindingScope.SCREEN
  }

  private fun resolveInstallInTarget(module: KSClassDeclaration): String? =
    module
      .getAnnotationsByType("katana.InstallIn")
      .firstOrNull()
      ?.arguments
      ?.firstOrNull { it.name?.asString() == "value" }
      ?.value
      ?.let { value ->
        when (value) {
          is com.google.devtools.ksp.symbol.KSType -> value.declaration.qualifiedName?.asString()
          else -> value.toString()
        }
      }

  private fun resolveBindingScope(
    module: KSClassDeclaration,
    function: KSFunctionDeclaration,
    moduleScope: BindingScope,
  ): BindingScope {
    val functionHasSingleton = function.getAnnotationsByType("katana.Singleton").any()
    val installInTargetDecl = resolveInstallInTarget(module)
    val hasInstallIn = module.getAnnotationsByType("katana.InstallIn").any()
    val isInstallInSingleton = installInTargetDecl == "katana.SingletonComponent"

    if (functionHasSingleton && hasInstallIn && !isInstallInSingleton) {
      val message =
        "[Katana] @Singleton binding '${module.qualifiedName?.asString()}.${function.simpleName.asString()}' cannot be installed in non-singleton component '${installInTargetDecl ?: "unknown"}'."
      logger.error(message, function)
      throw KatanaProcessorException(message)
    }

    return if (functionHasSingleton) BindingScope.SINGLETON else moduleScope
  }

  private fun resolveReturnTypeOrError(
    module: KSClassDeclaration,
    function: KSFunctionDeclaration,
    annotationName: String,
  ): String {
    val resolved = function.returnType?.resolve()
    val returnType = resolved?.declaration?.qualifiedName?.asString()
    if (resolved == null || resolved.isError || returnType == null) {
      val message =
        "[Katana] Unresolved $annotationName return type for '${module.qualifiedName?.asString()}.${function.simpleName.asString()}'."
      logger.error(message, function)
      throw KatanaProcessorException(message)
    }
    return returnType
  }

  private fun validateAndCreateBindsBinding(
    module: KSClassDeclaration,
    function: KSFunctionDeclaration,
    moduleScope: BindingScope,
  ): BindingEntry {
    val functionName = "${module.qualifiedName?.asString()}.${function.simpleName.asString()}"
    if (function.parameters.size != 1) {
      val message = "[Katana] @Binds method '$functionName' must declare exactly one parameter."
      logger.error(message, function)
      throw KatanaProcessorException(message)
    }

    val returnType = resolveReturnTypeOrError(module, function, "@Binds")
    val returnResolved = function.returnType?.resolve()
    val parameter = function.parameters.single()
    val parameterResolved = parameter.type.resolve()
    val parameterType = parameterResolved.declaration.qualifiedName?.asString()

    if (
      parameterResolved.isError ||
        parameterType == null ||
        returnResolved == null ||
        returnResolved.isError
    ) {
      val message =
        "[Katana] @Binds method '$functionName' has unresolved parameter or return type."
      logger.error(message, function)
      throw KatanaProcessorException(message)
    }

    if (!returnResolved.isAssignableFrom(parameterResolved)) {
      val message =
        "[Katana] @Binds method '$functionName' must bind assignable types. Parameter '$parameterType' is not assignable to return '$returnType'."
      logger.error(message, function)
      throw KatanaProcessorException(message)
    }

    val functionScope = resolveBindingScope(module, function, moduleScope)
    return BindingEntry(
      key = BindingKey(returnType, findQualifier(function)),
      scope = functionScope,
      kind = BindingKind.BINDS,
      aliasTarget = BindingKey(parameterType, findQualifier(parameter)),
    )
  }

  private fun validateRestrictedInjectionTargets(
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
  ) {
    data class RestrictedType(val qualifiedName: String, val label: String)

    val restrictedTypes =
      listOf(RestrictedType("dev.rururu.snackbar.api.SnackbarChannel", "SnackbarChannel"))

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
        val hasBindingAnnotation =
          function.getAnnotationsByType("katana.Provides").any() ||
            function.getAnnotationsByType("katana.Binds").any()
        if (!hasBindingAnnotation) return@forEach
        function.parameters.forEach { param ->
          val type = param.type.resolve().declaration.qualifiedName?.asString() ?: return@forEach
          restrictedTypes.forEach { restricted ->
            if (type == restricted.qualifiedName) {
              val message =
                "[Katana] ${restricted.label} can only be injected into @KatanaViewModel classes. Found as binding parameter '${module.qualifiedName?.asString()}.${function.simpleName.asString()}'."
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
          qualified == "apps.totem.core.navigation.api.Navigator" && paramQualifier == null
        val isAndroidContextOrActivity =
          qualified == "android.content.Context" || qualified == "android.app.Activity"
        if (
          !providedTypes.contains(qualifiedKey) &&
            !externalProviderKeys.contains(qualifiedKey) &&
            !providedTypes.contains(fallbackKey) &&
            !externalProviderKeys.contains(fallbackKey) &&
            !localInjectables.contains(fallbackKey) &&
            !isNavKey &&
            !isNavigatorDependencyWithoutBinding &&
            !isAndroidContextOrActivity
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

  private fun resolveAliasBindingKeys(localBindings: Set<BindingEntry>): Set<BindingKey> {
    val providerByKey = localBindings.associateBy { it.key }

    fun resolve(key: BindingKey, seen: Set<BindingKey> = emptySet()): BindingKey? {
      if (key in seen) {
        val message =
          "[Katana] Detected @Binds alias cycle while validating '${key.asStorageKey()}'."
        logger.error(message)
        throw KatanaProcessorException(message)
      }

      val entry = providerByKey[key] ?: return key
      return when (entry.kind) {
        BindingKind.PROVIDES -> key

        BindingKind.BINDS -> {
          val aliasTarget = entry.aliasTarget ?: return key
          val exact = resolve(aliasTarget, seen + key)
          exact ?: resolve(BindingKey(aliasTarget.type, null), seen + key)
        }
      }
    }

    return localBindings
      .filter { it.kind == BindingKind.BINDS }
      .mapNotNull { resolve(it.key) }
      .toSet()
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
