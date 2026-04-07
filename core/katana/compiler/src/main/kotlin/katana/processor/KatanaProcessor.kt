package katana.processor

import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.getDeclaredProperties
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.validate
import java.io.File
import java.io.OutputStream
import kotlin.math.absoluteValue

class KatanaProcessor(
  private val codeGenerator: CodeGenerator,
  private val logger: KSPLogger,
  private val options: Map<String, String>,
) : SymbolProcessor {

  data class ScreenInfo(
    val name: String,
    val packageName: String,
    val navKeyQualifiedName: String,
    val navKeySimpleName: String,
    val viewModelQualifiedName: String,
    val viewModelSimpleName: String,
    val isFunction: Boolean,
  )

  data class BindingKey(val type: String, val qualifier: String?) {
    fun asStorageKey(): String = if (qualifier.isNullOrBlank()) type else "$type|$qualifier"
  }

  data class AndroidEntryPointInfo(
    val packageName: String,
    val className: String,
    val qualifiedName: String,
    val injectableProperties: List<InjectablePropertyInfo>,
  )

  data class InjectablePropertyInfo(
    val propertyName: String,
    val typeQualifiedName: String,
    val typeSimpleName: String,
    val qualifier: String?,
  )

  data class SubcomponentDescriptor(
    val sourceModuleId: String,
    val sourceMetadata: String,
    val subcomponentQualifiedName: String,
    val exportedProviderKeys: List<String>,
    val exportedViewModelKeys: List<String>,
    val screens: List<ScreenInfo>,
  )

  data class AggregatedMetadata(val subcomponents: List<SubcomponentDescriptor>)

  override fun process(resolver: Resolver): List<KSAnnotated> {
    val modules =
      resolver
        .getSymbolsWithAnnotation("katana.Module")
        .filterIsInstance<KSClassDeclaration>()
        .filter { it.validate() }
        .toList()

    val injectedClasses =
      resolver
        .getSymbolsWithAnnotation("katana.Inject")
        .filterIsInstance<KSClassDeclaration>()
        .filter { it.validate() }
        .toList()

    val viewModels =
      resolver
        .getSymbolsWithAnnotation("katana.KatanaViewModel")
        .filterIsInstance<KSClassDeclaration>()
        .filter { it.validate() }
        .toList()

    val screens =
      resolver.getSymbolsWithAnnotation("katana.Screen").filter { it.validate() }.toList()

    val katanaApps =
      resolver.getSymbolsWithAnnotation("katana.KatanaApp").filter { it.validate() }.toList()

    val reportError = { message: String ->
      logger.error(message)
      throw KatanaProcessorException(message)
    }

    val sourceModuleId = inferSourceModuleId(resolver)
    val localScreens = validateAndCollectScreens(screens, viewModels)
    val androidEntryPoints = collectAndroidEntryPoints(resolver)

    val localProviderKeys = getProvidedTypes(modules)
    val externalProviderKeys =
      getAggregatedMetadata(resolver) { warning -> logger.warn(warning) }
        .subcomponents
        .flatMap { it.exportedProviderKeys }
        .mapNotNull { parseBindingKey(it) }
        .toSet()
    validateGraph(
      modules,
      injectedClasses,
      viewModels,
      localProviderKeys,
      externalProviderKeys,
      localScreens,
      androidEntryPoints,
    )

    val localDescriptor =
      if (
        modules.isNotEmpty() ||
          injectedClasses.isNotEmpty() ||
          viewModels.isNotEmpty() ||
          localScreens.isNotEmpty()
      ) {
        val featureSourcePackage =
          inferFeatureSourcePackage(
            modules = modules,
            injectedClasses = injectedClasses,
            viewModels = viewModels,
            screens = localScreens,
            androidEntryPoints = androidEntryPoints,
          )
            ?: reportError(
              "[Katana] Unable to infer feature source package for module '$sourceModuleId' while generating subcomponent hash seed. Ensure local symbols are declared in a package."
            )

        val subcomponentFqcn =
          generateFeatureSubcomponent(
            sourceModuleId = sourceModuleId,
            featureSourcePackage = featureSourcePackage,
            modules = modules,
            injectedClasses = injectedClasses,
            viewModels = viewModels,
            screens = localScreens,
            androidEntryPoints = androidEntryPoints,
          )
        SubcomponentDescriptor(
          sourceModuleId = sourceModuleId,
          sourceMetadata = "local",
          subcomponentQualifiedName = subcomponentFqcn,
          exportedProviderKeys =
            (localProviderKeys +
                injectedClasses.mapNotNull {
                  it.qualifiedName?.asString()?.let { type ->
                    BindingKey(type, null).asStorageKey()
                  }
                })
              .distinct()
              .sorted(),
          exportedViewModelKeys =
            viewModels.mapNotNull { it.qualifiedName?.asString() }.distinct().sorted(),
          screens = localScreens,
        )
      } else {
        null
      }

    if (localDescriptor != null) {
      generateMetadata(localDescriptor)
    }

    if (katanaApps.isNotEmpty()) {
      val aggregated = getAggregatedMetadata(resolver, reportError)
      val allDescriptors =
        (aggregated.subcomponents + listOfNotNull(localDescriptor))
          .distinctBy { it.subcomponentQualifiedName }
          .sortedBy { "${it.sourceModuleId}:${it.subcomponentQualifiedName}" }

      val descriptors =
        allDescriptors.filter { descriptor ->
          descriptor == localDescriptor ||
            resolver.getClassDeclarationByName(
              resolver.getKSNameFromString(descriptor.subcomponentQualifiedName)
            ) != null
        }

      allDescriptors
        .filterNot { it in descriptors }
        .forEach { skipped ->
          logger.warn(
            "[Katana] Skipping aggregated subcomponent '${skipped.subcomponentQualifiedName}' because it is not resolvable on the current compilation classpath."
          )
        }

      validateDescriptorConflicts(descriptors, reportError)

      val sourceFiles =
        (modules + injectedClasses + viewModels + katanaApps.filterIsInstance<KSDeclaration>())
          .mapNotNull { it.containingFile }
          .distinct()

      generateRootComponent(
        descriptors = descriptors,
        katanaApps = katanaApps,
        sourceFiles = sourceFiles,
        supportsNavigatorProvision = hasNavigationNavigatorSymbols(resolver),
      )
    }

    return emptyList()
  }

  private fun inferSourceModuleId(resolver: Resolver): String {
    val explicit = options["katana.module.id"]?.trim().orEmpty()
    if (explicit.isNotEmpty()) return explicit

    val samplePath = pickSourceFilePath(resolver).orEmpty()
    if (samplePath.isBlank()) return "unknown-module"

    val srcIndex = samplePath.indexOf("/src/")
    if (srcIndex > 0) {
      return samplePath.substring(0, srcIndex).substringAfterLast('/')
    }
    return samplePath.substringAfterLast('/').substringBefore('.')
  }

  private fun inferFeatureSourcePackage(
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
    screens: List<ScreenInfo>,
    androidEntryPoints: List<AndroidEntryPointInfo>,
  ): String? {
    val candidates =
      buildList {
          addAll(modules.map { it.packageName.asString() })
          addAll(injectedClasses.map { it.packageName.asString() })
          addAll(viewModels.map { it.packageName.asString() })
          addAll(screens.map { it.packageName })
          addAll(androidEntryPoints.map { it.packageName })
        }
        .map { it.trim() }
        .filter { it.isNotEmpty() && it != "<root>" }
        .distinct()
        .sorted()

    return candidates.firstOrNull()
  }

  private fun validateDescriptorConflicts(
    descriptors: List<SubcomponentDescriptor>,
    onAggregationError: (String) -> Unit,
  ) {
    val bySubcomponent = mutableMapOf<String, String>()
    val byProvider = mutableMapOf<String, String>()
    val byViewModel = mutableMapOf<String, String>()
    val byScreen = mutableMapOf<String, String>()
    val byNavKey = mutableMapOf<String, String>()

    descriptors.forEach { descriptor ->
      val owner = "${descriptor.sourceModuleId} (${descriptor.subcomponentQualifiedName})"

      bySubcomponent[descriptor.subcomponentQualifiedName]?.let { existing ->
        onAggregationError(
          "[Katana] Duplicate generated subcomponent '${descriptor.subcomponentQualifiedName}' across modules: $existing vs $owner."
        )
      } ?: run { bySubcomponent[descriptor.subcomponentQualifiedName] = owner }

      descriptor.exportedProviderKeys.sorted().forEach { key ->
        byProvider[key]?.let { existing ->
          onAggregationError(
            "[Katana] Duplicate exported provider key '$key' across subcomponents: $existing vs $owner. Qualify or namespace this provider."
          )
        } ?: run { byProvider[key] = owner }
      }

      descriptor.exportedViewModelKeys.sorted().forEach { key ->
        byViewModel[key]?.let { existing ->
          onAggregationError(
            "[Katana] Duplicate exported viewmodel key '$key' across subcomponents: $existing vs $owner. Keep each ViewModel key unique."
          )
        } ?: run { byViewModel[key] = owner }
      }

      descriptor.screens
        .sortedBy { "${it.packageName}.${it.name}" }
        .forEach { screen ->
          val screenKey = "${screen.packageName}.${screen.name}"
          byScreen[screenKey]?.let { existing ->
            onAggregationError(
              "[Katana] Duplicate exported screen '$screenKey' across subcomponents: $existing vs $owner. Each screen must be exported once."
            )
          } ?: run { byScreen[screenKey] = owner }

          byNavKey[screen.navKeyQualifiedName]?.let { existing ->
            onAggregationError(
              "[Katana] Duplicate nav key registration '${screen.navKeyQualifiedName}' across subcomponents: $existing vs $owner. Keep nav keys uniquely owned."
            )
          } ?: run { byNavKey[screen.navKeyQualifiedName] = owner }
        }
    }
  }

  private fun getProvidedTypes(modules: List<KSClassDeclaration>): Set<String> {
    val keys = linkedSetOf<String>()
    modules.forEach { module ->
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
          keys.add(BindingKey(returnType, findQualifier(function)).asStorageKey())
        }
      }
    }
    return keys
  }

  private fun validateGraph(
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
    providedTypes: Set<String>,
    externalProviderKeys: Set<BindingKey>,
    screenInfos: List<ScreenInfo>,
    androidEntryPoints: List<AndroidEntryPointInfo>,
  ) {
    val localInjectables =
      (injectedClasses + viewModels)
        .mapNotNull { it.qualifiedName?.asString()?.let { type -> BindingKey(type, null) } }
        .toSet()

    val parsedProvidedTypes = providedTypes.mapNotNull(::parseBindingKey).toSet()

    validateRestrictedInjectionTargets(modules, injectedClasses, viewModels, androidEntryPoints)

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

    androidEntryPoints.forEach { entryPoint ->
      entryPoint.injectableProperties.forEach { property ->
        val bindingKey = BindingKey(property.typeQualifiedName, property.qualifier)
        if (
          !parsedProvidedTypes.contains(bindingKey) &&
            !externalProviderKeys.contains(bindingKey) &&
            !localInjectables.contains(bindingKey) &&
            !localInjectables.contains(BindingKey(property.typeQualifiedName, null))
        ) {
          val message =
            "[Katana] Missing binding for @Inject property '${entryPoint.qualifiedName}.${property.propertyName}' (${property.typeQualifiedName})${property.qualifier?.let { " qualified by '$it'" } ?: ""}."
          logger.error(message)
          throw KatanaProcessorException(message)
        }
      }
    }
  }

  private fun validateRestrictedInjectionTargets(
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
    androidEntryPoints: List<AndroidEntryPointInfo>,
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

    androidEntryPoints.forEach { entryPoint ->
      entryPoint.injectableProperties.forEach { property ->
        restrictedTypes.forEach { restricted ->
          if (property.typeQualifiedName == restricted.qualifiedName) {
            val message =
              "[Katana] ${restricted.label} can only be injected into @KatanaViewModel classes. Found @Inject property '${entryPoint.qualifiedName}.${property.propertyName}'."
            logger.error(message)
            throw KatanaProcessorException(message)
          }
        }
      }
    }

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

  private fun validateAndCollectScreens(
    screens: List<KSAnnotated>,
    viewModels: List<KSClassDeclaration>,
  ): List<ScreenInfo> {
    val infos = mutableListOf<ScreenInfo>()
    screens.forEach { screen ->
      val screenAnnotation = screen.annotations.first { it.shortName.asString() == "Screen" }

      val navKeyType =
        screenAnnotation.arguments.first { it.name?.asString() == "navKey" }.value as KSType
      val navKeyQualifiedName = navKeyType.declaration.qualifiedName?.asString() ?: ""
      val navKeySimpleName = navKeyType.declaration.simpleName.asString()

      val explicitVm =
        screenAnnotation.arguments.firstOrNull { it.name?.asString() == "viewModel" }?.value
          as? KSType
      val explicitVmName = explicitVm?.declaration?.qualifiedName?.asString()

      val screenName =
        when (screen) {
          is KSClassDeclaration -> screen.simpleName.asString()
          is KSFunctionDeclaration -> screen.simpleName.asString()
          else -> "Unknown"
        }

      val screenPackage =
        when (screen) {
          is KSClassDeclaration -> screen.packageName.asString()
          is KSFunctionDeclaration -> screen.packageName.asString()
          else -> ""
        }

      val candidates = mutableListOf<KSClassDeclaration>()
      if (explicitVmName != null && explicitVmName != "kotlin.Any") {
        val found = viewModels.find { it.qualifiedName?.asString() == explicitVmName }
        if (found != null) {
          candidates += found
        } else {
          val message =
            "Explicitly provided ViewModel '$explicitVmName' for @Screen '$screenName' is not a local @KatanaViewModel."
          logger.error(message, screen)
          throw KatanaProcessorException(message)
        }
      } else {
        val byName = viewModels.find { it.simpleName.asString() == "${screenName}ViewModel" }
        if (byName != null) {
          candidates += byName
        } else {
          candidates += viewModels.filter { it.packageName.asString() == screenPackage }
        }
      }

      val unique = candidates.distinct()
      when {
        unique.size > 1 -> {
          val message =
            "ViewModel ambiguity for @Screen '$screenName' in package '$screenPackage': ${unique.map { it.simpleName.asString() }.joinToString(", ")}. Use @Screen(viewModel = ...)."
          logger.error(message, screen)
          throw KatanaProcessorException(message)
        }

        unique.isEmpty() -> {
          val message =
            "No @KatanaViewModel found for @Screen '$screenName' in package '$screenPackage'."
          logger.error(message, screen)
          throw KatanaProcessorException(message)
        }

        else -> {
          val vm = unique.first()
          infos +=
            ScreenInfo(
              name = screenName,
              packageName = screenPackage,
              navKeyQualifiedName = navKeyQualifiedName,
              navKeySimpleName = navKeySimpleName,
              viewModelQualifiedName = vm.qualifiedName?.asString() ?: "",
              viewModelSimpleName = vm.simpleName.asString(),
              isFunction = screen is KSFunctionDeclaration,
            )
        }
      }
    }
    return infos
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

  private fun generateFeatureSubcomponent(
    sourceModuleId: String,
    featureSourcePackage: String,
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
    screens: List<ScreenInfo>,
    androidEntryPoints: List<AndroidEntryPointInfo>,
  ): String {
    val packageName = "katana.generated"
    val hashSeed = "$sourceModuleId|$featureSourcePackage"
    val className = "KatanaSubcomponent_${hashSeed.hashCode().absoluteValue.toString(16)}"

    val file: OutputStream =
      try {
        codeGenerator.createNewFile(
          dependencies =
            Dependencies(
              false,
              *(modules + injectedClasses + viewModels)
                .mapNotNull { it.containingFile }
                .toTypedArray(),
            ),
          packageName = packageName,
          fileName = className,
        )
      } catch (_: Exception) {
        return "$packageName.$className"
      }

    val injectableByFqcn =
      (injectedClasses + viewModels)
        .mapNotNull { decl -> decl.qualifiedName?.asString()?.let { it to decl } }
        .toMap()

    val providerByReturnType =
      linkedMapOf<BindingKey, Pair<KSClassDeclaration, KSFunctionDeclaration>>()
    modules.forEach { module ->
      module.getDeclaredFunctions().forEach { fn ->
        if (fn.getAnnotationsByType("katana.Provides").any()) {
          val returnType = fn.returnType?.resolve()?.declaration?.qualifiedName?.asString()
          if (returnType != null) {
            providerByReturnType[BindingKey(returnType, findQualifier(fn))] = module to fn
          }
        }
      }
    }

    file.use { outputStream ->
      val writer = outputStream.bufferedWriter()
      writer.write("package $packageName\n\n")
      writer.write(
        """
        import androidx.lifecycle.ViewModel
        import androidx.lifecycle.ViewModelProvider
        import androidx.lifecycle.viewmodel.CreationExtras
        import androidx.navigation3.runtime.EntryProviderScope
        import androidx.navigation3.runtime.NavKey
        import katana.KatanaComponent
        import katana.KatanaCreationExtras
        import katana.KatanaSubcomponent
        import katana.katanaViewModel
        import kotlinx.serialization.modules.PolymorphicModuleBuilder
        import kotlinx.serialization.serializer
        import kotlin.reflect.KClass
        """
          .trimIndent()
      )
      writer.write("\n")

      val generatedImports = linkedSetOf<String>()
      (modules + injectedClasses + viewModels).forEach { decl ->
        decl.qualifiedName?.asString()?.let { generatedImports += it }
      }
      screens.forEach { screen ->
        generatedImports += "${screen.packageName}.${screen.name}"
        generatedImports += screen.navKeyQualifiedName
      }
      androidEntryPoints.forEach { entryPoint ->
        generatedImports += entryPoint.qualifiedName
        entryPoint.injectableProperties.forEach { property ->
          generatedImports += property.typeQualifiedName
        }
      }
      generatedImports.forEach { fqcn -> writer.write("import $fqcn\n") }
      writer.write("\n")

      val hasAndroidDependencies =
        androidEntryPoints.isNotEmpty() ||
          modules.any { module ->
            module.getDeclaredFunctions().any { fn ->
              fn.parameters.any { param ->
                val paramFqcn = param.type.resolve().declaration.qualifiedName?.asString()
                paramFqcn == "android.content.Context" || paramFqcn == "android.app.Activity"
              }
            }
          } ||
          providerByReturnType.keys.any { key ->
            key.type == "android.content.Context" || key.type == "android.app.Activity"
          }

      writer.write("class $className : KatanaSubcomponent {\n")
      writer.write("    override val sourceModuleId: String = \"$sourceModuleId\"\n\n")

      modules.forEach { module ->
        val moduleName = module.simpleName.asString()
        val varName = moduleName.replaceFirstChar { it.lowercase() }
        val initializer = if (module.classKind == ClassKind.OBJECT) moduleName else "$moduleName()"
        writer.write("    private val $varName = $initializer\n")
      }
      if (modules.isNotEmpty()) writer.write("\n")

      modules.forEach { module ->
        val moduleName = module.simpleName.asString()
        val varName = moduleName.replaceFirstChar { it.lowercase() }
        module.getDeclaredFunctions().forEach { fn ->
          if (fn.getAnnotationsByType("katana.Provides").any()) {
            val fnName = fn.simpleName.asString()
            val returnType = fn.returnType?.resolve()?.declaration?.qualifiedName?.asString()
            if (returnType != null) {
              val providerParams =
                fn.parameters.joinToString(", ") { param ->
                  val resolved = param.type.resolve()
                  val paramFqcn = resolved.declaration.qualifiedName?.asString()
                  val paramSimple = resolved.declaration.simpleName.asString()
                  val paramQualifier = findQualifier(param)
                  when {
                    paramFqcn == "android.content.Context" &&
                      paramQualifier == "katana.ApplicationContext" ->
                      "extras[KatanaCreationExtras.APPLICATION_CONTEXT] as $paramFqcn"

                    paramFqcn == "android.content.Context" &&
                      paramQualifier == "katana.ActivityContext" ->
                      "extras[KatanaCreationExtras.ACTIVITY_CONTEXT] as $paramFqcn"

                    paramFqcn == "android.app.Activity" ->
                      "extras[KatanaCreationExtras.ACTIVITY] as $paramFqcn"

                    paramFqcn != null &&
                      providerByReturnType.containsKey(BindingKey(paramFqcn, paramQualifier)) -> {
                      val providerFn =
                        providerByReturnType
                          .getValue(BindingKey(paramFqcn, paramQualifier))
                          .second
                          .simpleName
                          .asString()
                      "$providerFn(extras)"
                    }

                    paramFqcn != null &&
                      providerByReturnType.containsKey(BindingKey(paramFqcn, null)) -> {
                      val providerFn =
                        providerByReturnType
                          .getValue(BindingKey(paramFqcn, null))
                          .second
                          .simpleName
                          .asString()
                      "$providerFn(extras)"
                    }

                    paramFqcn != null && injectableByFqcn.containsKey(paramFqcn) ->
                      "provide$paramSimple(extras)"

                    paramFqcn != null ->
                      "(extras[KatanaCreationExtras.COMPONENT] as KatanaComponent).inject($paramFqcn::class)"

                    else -> {
                      val message =
                        "[Katana] Unable to resolve @Provides parameter type for '${module.qualifiedName?.asString()}.${fn.simpleName.asString()}'."
                      logger.error(message, fn)
                      throw KatanaProcessorException(message)
                    }
                  }
                }
              writer.write(
                "    private fun $fnName(extras: CreationExtras): $returnType = $varName.$fnName($providerParams)\n"
              )
            }
          }
        }
      }
      if (modules.isNotEmpty()) writer.write("\n")

      (injectedClasses + viewModels).forEach { klass ->
        val fnName = "provide${klass.simpleName.asString()}"
        val simpleName = klass.simpleName.asString()
        val params =
          klass.primaryConstructor?.parameters?.joinToString(", ") { param ->
            val resolved = param.type.resolve()
            val paramFqcn = resolved.declaration.qualifiedName?.asString()
            val paramSimple = resolved.declaration.simpleName.asString()
            val paramQualifier = findQualifier(param)
            val navForVm =
              screens.find { it.viewModelQualifiedName == klass.qualifiedName?.asString() }
            when {
              navForVm != null && paramFqcn == navForVm.navKeyQualifiedName ->
                "extras.get(KatanaCreationExtras.NAV_KEY) as $paramSimple"

              paramFqcn != null &&
                providerByReturnType.containsKey(BindingKey(paramFqcn, paramQualifier)) -> {
                val providerFn =
                  providerByReturnType
                    .getValue(BindingKey(paramFqcn, paramQualifier))
                    .second
                    .simpleName
                    .asString()
                "$providerFn(extras)"
              }

              paramFqcn != null &&
                providerByReturnType.containsKey(BindingKey(paramFqcn, null)) -> {
                val providerFn =
                  providerByReturnType
                    .getValue(BindingKey(paramFqcn, null))
                    .second
                    .simpleName
                    .asString()
                "$providerFn(extras)"
              }

              paramFqcn != null && injectableByFqcn.containsKey(paramFqcn) ->
                "provide$paramSimple(extras)"

              else ->
                if (paramFqcn != null) {
                  "(extras[KatanaCreationExtras.COMPONENT] as KatanaComponent).inject($paramFqcn::class)"
                } else {
                  val message =
                    "[Katana] Unable to resolve constructor parameter type for '${klass.qualifiedName?.asString()}' parameter '${param.name?.asString()}'."
                  logger.error(message, klass)
                  throw KatanaProcessorException(message)
                }
            }
          } ?: ""
        writer.write(
          "    private fun $fnName(extras: CreationExtras): $simpleName = $simpleName($params)\n"
        )
      }

      val providerKeys =
        (providerByReturnType.keys.map { it.asStorageKey() } +
            injectedClasses.mapNotNull {
              it.qualifiedName?.asString()?.let { type -> BindingKey(type, null).asStorageKey() }
            })
          .distinct()
          .sorted()
      val viewModelKeys = viewModels.mapNotNull { it.qualifiedName?.asString() }.distinct().sorted()

      writer.write("\n")
      writer.write(
        "    override fun canProvide(typeKey: String): Boolean = typeKey in EXPORTED_PROVIDER_KEYS\n"
      )
      writer.write("\n")
      writer.write(
        "    override fun provide(typeKey: String, extras: CreationExtras): Any = when (typeKey) {\n"
      )
      if (hasAndroidDependencies) {
        if (
          !providerByReturnType.containsKey(
            BindingKey("android.content.Context", "katana.ApplicationContext")
          )
        ) {
          writer.write(
            "        \"android.content.Context|katana.ApplicationContext\" -> extras[KatanaCreationExtras.APPLICATION_CONTEXT] as Any\n"
          )
        }
        if (
          !providerByReturnType.containsKey(
            BindingKey("android.content.Context", "katana.ActivityContext")
          )
        ) {
          writer.write(
            "        \"android.content.Context|katana.ActivityContext\" -> extras[KatanaCreationExtras.ACTIVITY_CONTEXT] as Any\n"
          )
        }
        if (!providerByReturnType.containsKey(BindingKey("android.content.Context", null))) {
          writer.write(
            "        \"android.content.Context\" -> extras[KatanaCreationExtras.APPLICATION_CONTEXT] as Any\n"
          )
        }
        if (!providerByReturnType.containsKey(BindingKey("android.app.Activity", null))) {
          writer.write(
            "        \"android.app.Activity\" -> extras[KatanaCreationExtras.ACTIVITY] as Any\n"
          )
        }
      }
      providerByReturnType.forEach { (key, value) ->
        writer.write(
          "        \"${key.asStorageKey()}\" -> ${value.second.simpleName.asString()}(extras)\n"
        )
      }
      injectedClasses.forEach { injected ->
        val key =
          injected.qualifiedName?.asString()?.let { BindingKey(it, null).asStorageKey() }
            ?: return@forEach
        writer.write("        \"$key\" -> provide${injected.simpleName.asString()}(extras)\n")
      }
      writer.write(
        "        else -> error(\"Unknown provider key: ${'$'}{typeKey} in subcomponent $className\")\n"
      )
      writer.write("    }\n\n")

      writer.write(
        "    override fun canCreateViewModel(modelClassName: String): Boolean = modelClassName in EXPORTED_VIEWMODEL_KEYS\n\n"
      )
      writer.write(
        "    override fun getFactory(modelClassName: String, extras: CreationExtras): ViewModelProvider.Factory? = when (modelClassName) {\n"
      )
      viewModels.forEach { vm ->
        val key = vm.qualifiedName?.asString() ?: return@forEach
        val simple = vm.simpleName.asString()
        writer.write("        \"$key\" -> object : ViewModelProvider.Factory {\n")
        writer.write("            @Suppress(\"UNCHECKED_CAST\")\n")
        writer.write(
          "            override fun <T : ViewModel> create(modelClass: KClass<T>, creationExtras: CreationExtras): T {\n"
        )
        writer.write(
          "                val scopedExtras = androidx.lifecycle.viewmodel.MutableCreationExtras(extras).apply {\n"
        )
        writer.write(
          "                    set(katana.KatanaCreationExtras.COMPONENT, extras[katana.KatanaCreationExtras.COMPONENT] ?: creationExtras[katana.KatanaCreationExtras.COMPONENT] ?: error(\"Missing Katana component in CreationExtras\"))\n"
        )
        writer.write(
          "                    creationExtras[katana.KatanaCreationExtras.NAV_KEY]?.let { set(katana.KatanaCreationExtras.NAV_KEY, it) }\n"
        )
        writer.write(
          "                    creationExtras[katana.KatanaCreationExtras.APPLICATION_CONTEXT]?.let { set(katana.KatanaCreationExtras.APPLICATION_CONTEXT, it) }\n"
        )
        writer.write(
          "                    creationExtras[katana.KatanaCreationExtras.ACTIVITY_CONTEXT]?.let { set(katana.KatanaCreationExtras.ACTIVITY_CONTEXT, it) }\n"
        )
        writer.write(
          "                    creationExtras[katana.KatanaCreationExtras.ACTIVITY]?.let { set(katana.KatanaCreationExtras.ACTIVITY, it) }\n"
        )
        writer.write(
          "                    creationExtras[katana.KatanaCreationExtras.ANDROID_ENTRY_INSTANCE]?.let { set(katana.KatanaCreationExtras.ANDROID_ENTRY_INSTANCE, it) }\n"
        )
        writer.write("                }\n")
        writer.write("                return provide$simple(scopedExtras) as T\n")
        writer.write("            }\n")
        writer.write("        }\n")
      }
      writer.write("        else -> null\n")
      writer.write("    }\n\n")

      writer.write(
        "    override fun registerEntries(scope: EntryProviderScope<NavKey>, component: KatanaComponent) {\n"
      )
      screens.forEach { screen ->
        writer.write("        scope.entry<${screen.navKeySimpleName}> { navKey ->\n")
        writer.write(
          "            val viewModel = katanaViewModel(${screen.viewModelSimpleName}::class, component, navKey)\n"
        )
        writer.write("            ${screen.name}(viewModel = viewModel)\n")
        writer.write("        }\n")
      }
      writer.write("    }\n\n")

      writer.write(
        "    override fun registerNavKeySubclasses(builder: PolymorphicModuleBuilder<NavKey>) {\n"
      )
      screens
        .map { it.navKeySimpleName to it.navKeyQualifiedName }
        .distinctBy { it.second }
        .forEach { (simpleName, _) ->
          writer.write("        builder.subclass($simpleName::class, $simpleName.serializer())\n")
        }
      writer.write("    }\n\n")

      writer.write(
        "    override fun injectAndroidEntry(entryClassName: String, target: Any, extras: CreationExtras) {\n"
      )
      writer.write("        when (entryClassName) {\n")
      androidEntryPoints.forEach { entryPoint ->
        writer.write("            \"${entryPoint.qualifiedName}\" -> {\n")
        writer.write("                val entry = target as ${entryPoint.className}\n")
        entryPoint.injectableProperties.forEach { property ->
          val bindingKey = BindingKey(property.typeQualifiedName, property.qualifier).asStorageKey()
          writer.write(
            "                entry.${property.propertyName} = provide(\"$bindingKey\", extras) as ${property.typeSimpleName}\n"
          )
        }
        writer.write("            }\n")
      }
      writer.write("            else -> Unit\n")
      writer.write("        }\n")
      writer.write("    }\n\n")

      writer.write("    companion object {\n")
      writer.write("        private val EXPORTED_PROVIDER_KEYS: Set<String> = setOf(\n")
      providerKeys.forEachIndexed { index, key ->
        writer.write("            \"$key\"")
        if (index < providerKeys.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("        )\n")
      writer.write("\n")
      writer.write("        private val EXPORTED_VIEWMODEL_KEYS: Set<String> = setOf(\n")
      viewModelKeys.forEachIndexed { index, key ->
        writer.write("            \"$key\"")
        if (index < viewModelKeys.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("        )\n")
      writer.write("    }\n")
      writer.write("}\n")
      writer.flush()
    }

    return "$packageName.$className"
  }

  private fun generateRootComponent(
    descriptors: List<SubcomponentDescriptor>,
    katanaApps: List<KSAnnotated>,
    sourceFiles: List<KSFile>,
    supportsNavigatorProvision: Boolean,
  ) {
    val packageName = "katana.generated"
    val className = "KatanaComponent"

    val file: OutputStream =
      try {
        codeGenerator.createNewFile(
          dependencies = Dependencies(false, *sourceFiles.toTypedArray()),
          packageName = packageName,
          fileName = className,
        )
      } catch (_: Exception) {
        return
      }

    file.use { outputStream ->
      val writer = outputStream.bufferedWriter()
      writer.write("package $packageName\n\n")
      writer.write(
        """
        import androidx.compose.runtime.Composable
        import androidx.compose.runtime.remember
        import androidx.compose.runtime.CompositionLocalProvider
        import androidx.lifecycle.ViewModel
        import androidx.lifecycle.ViewModelProvider
        import androidx.lifecycle.viewmodel.CreationExtras
        import androidx.lifecycle.viewmodel.MutableCreationExtras
        import androidx.navigation3.runtime.EntryProviderScope
        import androidx.navigation3.runtime.NavKey
        import androidx.navigation3.runtime.rememberNavBackStack
        import androidx.navigation3.ui.NavDisplay
        import androidx.navigation3.runtime.entryProvider
        import androidx.savedstate.serialization.SavedStateConfiguration
        import katana.KatanaCreationExtras
        import katana.KatanaSubcomponent
        import katana.ViewModelFactoryProvider
        import kotlinx.serialization.modules.SerializersModule
        import kotlinx.serialization.modules.polymorphic
        import kotlin.reflect.KClass
        """
          .trimIndent()
      )
      writer.write("\n")

      descriptors
        .map { it.subcomponentQualifiedName }
        .distinct()
        .forEach { fqcn -> writer.write("import $fqcn\n") }
      if (supportsNavigatorProvision) {
        writer.write("import dev.rururu.navigation.api.LocalNavigator\n")
        writer.write("import dev.rururu.navigation.api.Navigator\n")
        writer.write("import dev.rururu.navigation.impl.NavigatorRuntimeHolder\n")
      }
      writer.write("\n")

      writer.write("class $className : katana.KatanaComponent, ViewModelFactoryProvider {\n")
      writer.write("    internal val subcomponents: List<KatanaSubcomponent> = listOf(\n")
      descriptors.forEachIndexed { index, descriptor ->
        val simple = descriptor.subcomponentQualifiedName.substringAfterLast('.')
        writer.write("        $simple()")
        if (index < descriptors.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("    )\n\n")

      writer.write(
        "    private fun componentExtras(base: CreationExtras): CreationExtras = MutableCreationExtras(base).apply { set(KatanaCreationExtras.COMPONENT, this@$className) }\n\n"
      )

      writer.write(
        "    fun injectAndroidEntry(target: Any, extras: CreationExtras = CreationExtras.Empty) {\n"
      )
      writer.write("        val entryClassName = target::class.qualifiedName ?: return\n")
      writer.write("        val scopedExtras = componentExtras(extras)\n")
      writer.write(
        "        subcomponents.forEach { it.injectAndroidEntry(entryClassName, target, scopedExtras) }\n"
      )
      writer.write("    }\n\n")

      writer.write(
        "    fun createAndroidEntryExtras(applicationContext: Any, activityContext: Any, activity: Any, entryInstance: Any = activity): CreationExtras = MutableCreationExtras().apply {\n"
      )
      writer.write("        set(KatanaCreationExtras.COMPONENT, this@$className)\n")
      writer.write("        set(KatanaCreationExtras.ACTIVITY, activity)\n")
      writer.write("        set(KatanaCreationExtras.ACTIVITY_CONTEXT, activityContext)\n")
      writer.write("        set(KatanaCreationExtras.APPLICATION_CONTEXT, applicationContext)\n")
      writer.write("        set(KatanaCreationExtras.ANDROID_ENTRY_INSTANCE, entryInstance)\n")
      writer.write("    }\n\n")

      writer.write("    fun registerEntries(scope: EntryProviderScope<NavKey>) {\n")
      writer.write("        subcomponents.forEach { it.registerEntries(scope, this) }\n")
      writer.write("    }\n\n")

      writer.write("    @Suppress(\"UNCHECKED_CAST\")\n")
      writer.write("    override fun <T : Any> inject(clazz: KClass<T>): T {\n")
      writer.write(
        "        val key = clazz.qualifiedName ?: error(\"Cannot inject unnamed class: ${'$'}{clazz}\")\n"
      )
      writer.write("        val owner = subcomponents.firstOrNull { it.canProvide(key) }\n")
      writer.write("            ?: error(\"Unknown dependency class: ${'$'}{key}\")\n")
      writer.write(
        "        return owner.provide(key, componentExtras(CreationExtras.Empty)) as T\n"
      )
      writer.write("    }\n\n")

      writer.write(
        "    override fun <T : ViewModel> getFactory(modelClass: KClass<T>, extras: CreationExtras): ViewModelProvider.Factory {\n"
      )
      writer.write(
        "        val key = modelClass.qualifiedName ?: error(\"Cannot create unnamed ViewModel: ${'$'}{modelClass}\")\n"
      )
      writer.write("        val owner = subcomponents.firstOrNull { it.canCreateViewModel(key) }\n")
      writer.write("            ?: error(\"Unknown ViewModel class: ${'$'}{key}\")\n")
      writer.write("        return owner.getFactory(key, componentExtras(extras))\n")
      writer.write(
        "            ?: error(\"No factory returned for ViewModel class: ${'$'}{key}\")\n"
      )
      writer.write("    }\n")
      writer.write("}\n\n")

      writer.write(
        "fun EntryProviderScope<NavKey>.getKatanaEntryProvider(component: katana.KatanaComponent) {\n"
      )
      writer.write("    val katanaComponent = component as $className\n")
      writer.write("    katanaComponent.registerEntries(this)\n")
      writer.write("}\n\n")

      writer.write(
        "fun getKatanaSavedStateConfiguration(component: $className): SavedStateConfiguration {\n"
      )
      writer.write("    return SavedStateConfiguration {\n")
      writer.write("        serializersModule = SerializersModule {\n")
      writer.write("            polymorphic(NavKey::class) {\n")
      writer.write(
        "                component.subcomponents.forEach { it.registerNavKeySubclasses(this) }\n"
      )
      writer.write("            }\n")
      writer.write("        }\n")
      writer.write("    }\n")
      writer.write("}\n\n")

      katanaApps.filterIsInstance<KSFunctionDeclaration>().forEach { appFunction ->
        val appName = appFunction.simpleName.asString()
        val appPackage = appFunction.packageName.asString()
        val signature = resolveKatanaAppSignature(appFunction)
        if (signature == KatanaAppSignature.INVALID) return@forEach

        writer.write("@Composable\n")
        writer.write("fun rememberKatanaComponent(): $className = remember { $className() }\n\n")

        writer.write("@Composable\n")
        writer.write(
          "fun Katana_$appName(component: $className = rememberKatanaComponent(), vararg initialBackStack: NavKey) {\n"
        )
        writer.write("    val config = remember { getKatanaSavedStateConfiguration(component) }\n")
        writer.write("    val backStack = rememberNavBackStack(config, *initialBackStack)\n")
        if (supportsNavigatorProvision) {
          writer.write(
            "    val navigatorFactory = remember(component) { component.inject(Navigator.Factory::class) }\n"
          )
          writer.write(
            "    val navigator = remember(component, backStack) { navigatorFactory.create(backStack) }\n"
          )
          writer.write("    NavigatorRuntimeHolder.publish(navigator)\n")
        }
        writer.write("    component.Provide {\n")
        if (supportsNavigatorProvision) {
          writer.write("        CompositionLocalProvider(LocalNavigator provides navigator) {\n")
        }

        when (signature) {
          KatanaAppSignature.NO_ARGS -> {
            writer.write("        NavDisplay(\n")
            writer.write("            backStack = backStack,\n")
            writer.write(
              "            onBack = { if (backStack.size > 1) backStack.removeLast() },\n"
            )
            writer.write(
              "            entryProvider = entryProvider { getKatanaEntryProvider(component) }\n"
            )
            writer.write("        )\n")
            writer.write("        $appPackage.$appName()\n")
          }

          KatanaAppSignature.CONTENT_LAMBDA -> {
            writer.write("        $appPackage.$appName {\n")
            writer.write("            NavDisplay(\n")
            writer.write("                backStack = backStack,\n")
            writer.write(
              "                onBack = { if (backStack.size > 1) backStack.removeLast() },\n"
            )
            writer.write(
              "                entryProvider = entryProvider { getKatanaEntryProvider(component) }\n"
            )
            writer.write("            )\n")
            writer.write("        }\n")
          }
        }

        if (supportsNavigatorProvision) {
          writer.write("        }\n")
        }
        writer.write("    }\n")
        writer.write("}\n\n")
      }

      writer.flush()
    }
  }

  private enum class KatanaAppSignature {
    NO_ARGS,
    CONTENT_LAMBDA,
    INVALID,
  }

  private fun resolveKatanaAppSignature(appFunction: KSFunctionDeclaration): KatanaAppSignature {
    val parameters = appFunction.parameters
    if (parameters.isEmpty()) {
      return KatanaAppSignature.NO_ARGS
    }

    val firstParam = parameters.singleOrNull()
    if (firstParam != null && firstParam.name?.asString() == "content") {
      val type = firstParam.type.resolve()
      val declarationQualifiedName = type.declaration.qualifiedName?.asString()
      if (declarationQualifiedName == "kotlin.Function0") {
        val returnTypeQualifiedName =
          type.arguments.firstOrNull()?.type?.resolve()?.declaration?.qualifiedName?.asString()
        if (returnTypeQualifiedName == "kotlin.Unit") {
          return KatanaAppSignature.CONTENT_LAMBDA
        }
      }
    }

    val message =
      "@KatanaApp function '${appFunction.qualifiedName?.asString()}' must have either no parameters or exactly one parameter named 'content' with type '@Composable () -> Unit'."
    logger.error(message, appFunction)
    throw KatanaProcessorException(message)
  }

  private fun getAggregatedMetadata(
    resolver: Resolver,
    onAggregationError: (String) -> Unit,
  ): AggregatedMetadata {
    val descriptors = mutableListOf<SubcomponentDescriptor>()

    val manualPaths =
      options["katana.metadata.paths"]?.split(";")?.map { it.trim() }?.filter { it.isNotEmpty() }
        ?: emptyList()

    val manualFiles =
      manualPaths.mapNotNull { path ->
        val file = File(path)
        if (!file.exists()) {
          logger.warn("[Katana] Skipping missing metadata path: $path")
          null
        } else {
          file
        }
      }

    val discoveredFiles = discoverConventionalMetadataFiles(resolver)

    val classLoaders =
      listOfNotNull(Thread.currentThread().contextClassLoader, this.javaClass.classLoader)
        .distinct()

    val classpathResources =
      classLoaders
        .flatMap { classLoader ->
          listOf("META-INF/katana/metadata.json", "katana/metadata.json").flatMap { path ->
            classLoader.getResources(path).asSequence().toList()
          }
        }
        .distinct()

    val fileSources =
      (manualFiles + discoveredFiles).distinctBy { it.absolutePath }.map { it.toURI().toURL() }

    val resources = classpathResources + fileSources

    resources.forEach { url ->
      val source = url.toString()
      val content = url.readText()
      val itemRegex =
        Regex(
          "\\{\\s*\"sourceModuleId\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"sourceMetadata\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"subcomponentQualifiedName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"exportedProviderKeys\"\\s*:\\s*\\[(.*?)]\\s*,\\s*\"exportedViewModelKeys\"\\s*:\\s*\\[(.*?)]\\s*,\\s*\"screens\"\\s*:\\s*\\[(.*?)]\\s*,\\s*\"capabilities\"\\s*:\\s*\\{.*?}\\s*\\}",
          RegexOption.DOT_MATCHES_ALL,
        )

      itemRegex.findAll(content).forEach { match ->
        val sourceModuleId = match.groupValues[1]
        val sourceMetadata = match.groupValues[2].ifBlank { source }
        val subcomponent = match.groupValues[3]
        val providerKeys = parseQuotedArray(match.groupValues[4])
        val viewModelKeys = parseQuotedArray(match.groupValues[5])
        val screens = parseScreens(match.groupValues[6])

        val descriptor =
          SubcomponentDescriptor(
            sourceModuleId = sourceModuleId,
            sourceMetadata = sourceMetadata,
            subcomponentQualifiedName = subcomponent,
            exportedProviderKeys = providerKeys,
            exportedViewModelKeys = viewModelKeys,
            screens = screens,
          )

        val existing =
          descriptors.find { it.subcomponentQualifiedName == descriptor.subcomponentQualifiedName }
        if (existing != null) {
          onAggregationError(
            "[Katana] Duplicate subcomponent descriptor '${descriptor.subcomponentQualifiedName}' from '${existing.sourceMetadata}' and '${descriptor.sourceMetadata}'."
          )
        } else {
          descriptors += descriptor
        }
      }
    }

    return AggregatedMetadata(subcomponents = descriptors)
  }

  private fun discoverConventionalMetadataFiles(resolver: Resolver): List<File> {
    val roots = linkedSetOf<File>()

    val firstPath = pickSourceFilePath(resolver).orEmpty()
    if (firstPath.isNotBlank()) {
      val marker = "/src/"
      val idx = firstPath.indexOf(marker)
      if (idx > 0) {
        val moduleDir = File(firstPath.substring(0, idx))
        var cursor: File? = moduleDir
        repeat(5) {
          if (cursor != null) {
            roots += cursor!!
            cursor = cursor?.parentFile
          }
        }
      }
    }

    options["ksp.projectBaseDir"]?.let { roots += File(it) }
    options["projectDir"]?.let { roots += File(it) }
    options["user.dir"]?.let { roots += File(it) }
    System.getProperty("user.dir")?.let { roots += File(it) }

    val result = linkedSetOf<File>()
    roots
      .filter { it.exists() && it.isDirectory }
      .forEach { root ->
        root
          .walkTopDown()
          .onEnter { dir ->
            val name = dir.name
            name != ".gradle" && name != "build-logic" && name != ".git" && name != "build"
          }
          .maxDepth(4)
          .filter { moduleDir ->
            moduleDir.isDirectory && moduleDir.resolve("build/generated/ksp").exists()
          }
          .forEach { moduleDir ->
            val candidates =
              listOf(
                moduleDir.resolve(
                  "build/generated/ksp/metadata/commonMain/resources/katana/metadata.json"
                ),
                moduleDir.resolve(
                  "build/generated/ksp/android/androidMain/resources/katana/metadata.json"
                ),
                moduleDir.resolve("build/generated/ksp/jvm/jvmMain/resources/katana/metadata.json"),
              )
            candidates.filter { it.exists() && it.isFile }.forEach { result += it }
          }
      }

    return result.toList()
  }

  private fun hasNavigationNavigatorSymbols(resolver: Resolver): Boolean {
    val navigatorClass =
      resolver.getClassDeclarationByName(
        resolver.getKSNameFromString("dev.rururu.navigation.api.Navigator")
      )
    val appRouteClass =
      resolver.getClassDeclarationByName(
        resolver.getKSNameFromString("dev.rururu.navigation.api.AppRoute")
      )
    val navigatorHolderClass =
      resolver.getClassDeclarationByName(
        resolver.getKSNameFromString("dev.rururu.navigation.impl.NavigatorRuntimeHolder")
      )
    return navigatorClass != null && appRouteClass != null && navigatorHolderClass != null
  }

  private fun pickSourceFilePath(resolver: Resolver): String? =
    resolver
      .getAllFiles()
      .map { it.filePath }
      .firstOrNull { path -> path.contains("/src/") && !path.contains("/build/") }
      ?: resolver.getAllFiles().firstOrNull()?.filePath

  private fun parseQuotedArray(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return raw.split(',').map { it.trim().removeSurrounding("\"") }.filter { it.isNotBlank() }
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

  private fun parseScreens(raw: String): List<ScreenInfo> {
    if (raw.isBlank()) return emptyList()
    val regex =
      Regex(
        "\\{\\s*\"name\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"packageName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"navKeyQualifiedName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"navKeySimpleName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"viewModelQualifiedName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"viewModelSimpleName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"isFunction\"\\s*:\\s*(true|false)\\s*\\}",
        RegexOption.DOT_MATCHES_ALL,
      )
    return regex
      .findAll(raw)
      .map { match ->
        ScreenInfo(
          name = match.groupValues[1],
          packageName = match.groupValues[2],
          navKeyQualifiedName = match.groupValues[3],
          navKeySimpleName = match.groupValues[4],
          viewModelQualifiedName = match.groupValues[5],
          viewModelSimpleName = match.groupValues[6],
          isFunction = match.groupValues[7].toBoolean(),
        )
      }
      .toList()
  }

  private fun generateMetadata(descriptor: SubcomponentDescriptor) {
    val file: OutputStream =
      try {
        codeGenerator.createNewFile(
          dependencies = Dependencies(true),
          packageName = "",
          fileName = "katana/metadata",
          extensionName = "json",
        )
      } catch (_: Exception) {
        return
      }

    file.use { outputStream ->
      val writer = outputStream.bufferedWriter()
      writer.write("{\n")
      writer.write("  \"schemaVersion\": 2,\n")
      writer.write("  \"subcomponents\": [\n")
      writer.write("    {\n")
      writer.write("      \"sourceModuleId\": \"${descriptor.sourceModuleId}\",\n")
      writer.write("      \"sourceMetadata\": \"${descriptor.sourceMetadata}\",\n")
      writer.write(
        "      \"subcomponentQualifiedName\": \"${descriptor.subcomponentQualifiedName}\",\n"
      )

      writer.write("      \"exportedProviderKeys\": [\n")
      descriptor.exportedProviderKeys.forEachIndexed { index, key ->
        writer.write("        \"$key\"")
        if (index < descriptor.exportedProviderKeys.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("      ],\n")

      writer.write("      \"exportedViewModelKeys\": [\n")
      descriptor.exportedViewModelKeys.forEachIndexed { index, key ->
        writer.write("        \"$key\"")
        if (index < descriptor.exportedViewModelKeys.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("      ],\n")

      writer.write("      \"screens\": [\n")
      descriptor.screens.forEachIndexed { index, screen ->
        writer.write("        {\n")
        writer.write("          \"name\": \"${screen.name}\",\n")
        writer.write("          \"packageName\": \"${screen.packageName}\",\n")
        writer.write("          \"navKeyQualifiedName\": \"${screen.navKeyQualifiedName}\",\n")
        writer.write("          \"navKeySimpleName\": \"${screen.navKeySimpleName}\",\n")
        writer.write(
          "          \"viewModelQualifiedName\": \"${screen.viewModelQualifiedName}\",\n"
        )
        writer.write("          \"viewModelSimpleName\": \"${screen.viewModelSimpleName}\",\n")
        writer.write("          \"isFunction\": ${screen.isFunction}\n")
        writer.write("        }")
        if (index < descriptor.screens.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("      ],\n")

      writer.write("      \"capabilities\": {\n")
      writer.write(
        "        \"providers\": [${descriptor.exportedProviderKeys.joinToString(",") { "\"$it\"" }}],\n"
      )
      writer.write(
        "        \"viewModels\": [${descriptor.exportedViewModelKeys.joinToString(",") { "\"$it\"" }}],\n"
      )
      writer.write(
        "        \"screens\": [${descriptor.screens.joinToString(",") { "\"${it.packageName}.${it.name}\"" }}],\n"
      )
      writer.write(
        "        \"navKeys\": [${descriptor.screens.map { it.navKeyQualifiedName }.distinct().joinToString(",") { "\"$it\"" }}]\n"
      )
      writer.write("      }\n")

      writer.write("    }\n")
      writer.write("  ]\n")
      writer.write("}\n")
      writer.flush()
    }
  }

  private fun collectAndroidEntryPoints(resolver: Resolver): List<AndroidEntryPointInfo> =
    resolver
      .getSymbolsWithAnnotation("katana.KatanaAndroidEntryPoint")
      .filterIsInstance<KSClassDeclaration>()
      .filter { it.validate() }
      .map { declaration ->
        val injectableProperties =
          declaration
            .getDeclaredProperties()
            .filter { property ->
              property.isMutable && property.getAnnotationsByType("katana.Inject").any()
            }
            .map { property ->
              val resolved = property.type.resolve()
              val typeQualifiedName = resolved.declaration.qualifiedName?.asString()
              if (typeQualifiedName == null) {
                val message =
                  "[Katana] Unresolved @Inject property type '${property.simpleName.asString()}' in '${declaration.qualifiedName?.asString()}'."
                logger.error(message, property)
                throw KatanaProcessorException(message)
              }
              InjectablePropertyInfo(
                propertyName = property.simpleName.asString(),
                typeQualifiedName = typeQualifiedName,
                typeSimpleName = resolved.declaration.simpleName.asString(),
                qualifier = findQualifier(property),
              )
            }
            .toList()
        AndroidEntryPointInfo(
          packageName = declaration.packageName.asString(),
          className = declaration.simpleName.asString(),
          qualifiedName = declaration.qualifiedName?.asString().orEmpty(),
          injectableProperties = injectableProperties,
        )
      }
      .toList()

  private fun findQualifier(symbol: KSAnnotated): String? =
    symbol.annotations.firstNotNullOfOrNull { annotation ->
      val annotationType = annotation.annotationType.resolve().declaration as? KSClassDeclaration
      val isQualifier = annotationType?.getAnnotationsByType("katana.Qualifier")?.any() == true
      if (isQualifier) annotationType.qualifiedName?.asString() else null
    }

  private fun KSAnnotated.getAnnotationsByType(qualifiedName: String): Sequence<KSAnnotation> =
    annotations.filter {
      it.annotationType.resolve().declaration.qualifiedName?.asString() == qualifiedName
    }
}

private class KatanaProcessorException(message: String) : IllegalStateException(message)

class KatanaProcessorProvider : SymbolProcessorProvider {
  override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
    KatanaProcessor(
      codeGenerator = environment.codeGenerator,
      logger = environment.logger,
      options = environment.options,
    )
}
