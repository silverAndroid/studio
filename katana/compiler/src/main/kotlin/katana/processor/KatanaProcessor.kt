package katana.processor

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.Nullability
import com.google.devtools.ksp.symbol.Variance
import com.google.devtools.ksp.validate
import katana.processor.codegen.AndroidEntryPointGenerator
import katana.processor.codegen.FeatureSubcomponentGenerator
import katana.processor.codegen.RootComponentGenerator
import katana.processor.metadata.MetadataSupport
import katana.processor.model.BindingKey
import katana.processor.model.BindingScope
import katana.processor.model.KatanaAppModel
import katana.processor.model.KatanaAppParameter
import katana.processor.model.SubcomponentDescriptor
import katana.processor.symbols.ScreenCollector
import katana.processor.util.getAnnotationsByType
import katana.processor.validation.GraphValidator

class KatanaProcessor(
  codeGenerator: CodeGenerator,
  private val logger: KSPLogger,
  private val options: Map<String, String>,
) : SymbolProcessor {
  private val screenCollector = ScreenCollector(logger)
  private val graphValidator = GraphValidator(logger)
  private val metadataSupport = MetadataSupport(codeGenerator, logger, options)
  private val featureGenerator = FeatureSubcomponentGenerator(codeGenerator, logger)
  private val rootGenerator = RootComponentGenerator(codeGenerator)
  private val androidEntryPointGenerator = AndroidEntryPointGenerator(codeGenerator)

  override fun process(resolver: Resolver): List<KSAnnotated> {
    val modules =
      resolver
        .getSymbolsWithAnnotation("katana.Module")
        .filterIsInstance<KSClassDeclaration>()
        .filter { it.validate() }
        .toList()

    val injectedClassCandidates =
      resolver
        .getSymbolsWithAnnotation("katana.Inject")
        .mapNotNull { symbol ->
          when {
            symbol is KSClassDeclaration -> symbol

            symbol is KSFunctionDeclaration &&
              symbol.simpleName.asString() == "<init>" &&
              symbol.getAnnotationsByType("katana.Inject").any() ->
              symbol.parentDeclaration as? KSClassDeclaration

            else -> null
          }
        }
        .filter { it.validate() }
        .distinctBy { it.qualifiedName?.asString() ?: it.simpleName.asString() }
        .toList()

    val viewModels =
      resolver
        .getSymbolsWithAnnotation("katana.KatanaViewModel")
        .filterIsInstance<KSClassDeclaration>()
        .filter { it.validate() }
        .toList()

    val viewModelQualifiedNames = viewModels.mapNotNull { it.qualifiedName?.asString() }.toSet()
    val injectedClasses =
      injectedClassCandidates.filterNot { it.qualifiedName?.asString() in viewModelQualifiedNames }

    val screens =
      resolver.getSymbolsWithAnnotation("katana.Screen").filter { it.validate() }.toList()
    val katanaApps =
      resolver.getSymbolsWithAnnotation("katana.KatanaApp").filter { it.validate() }.toList()

    val reportError = { message: String ->
      logger.error(message)
      throw KatanaProcessorException(message)
    }

    val sourceModuleId = inferSourceModuleId(resolver)
    val localScreens = screenCollector.validateAndCollectScreens(screens, viewModels)

    val localBindings = graphValidator.getProvidedBindings(modules)
    val localProviderKeys = localBindings.map { it.asStorageKey() }.toSet()
    val localSingletonProviderKeys =
      localBindings.filter { it.scope == BindingScope.SINGLETON }.map { it.asStorageKey() }.toSet()
    val externalProviderKeys =
      metadataSupport
        .getAggregatedMetadata(resolver) { warning -> logger.warn(warning) }
        .subcomponents
        .flatMap { it.exportedProviderKeys }
        .mapNotNull { parseBindingKey(it) }
        .toSet()

    graphValidator.validateGraph(
      modules,
      injectedClasses,
      viewModels,
      localBindings,
      localProviderKeys,
      externalProviderKeys,
      localScreens,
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
          )
            ?: reportError(
              "[Katana] Unable to infer feature source package for module '$sourceModuleId' while generating subcomponent hash seed. Ensure local symbols are declared in a package."
            )

        val generatedSubcomponent =
          featureGenerator.generate(
            sourceModuleId = sourceModuleId,
            featureSourcePackage = featureSourcePackage,
            modules = modules,
            injectedClasses = injectedClasses,
            viewModels = viewModels,
            screens = localScreens,
          )

        SubcomponentDescriptor(
          sourceModuleId = sourceModuleId,
          sourceMetadata = "local",
          subcomponentQualifiedName = generatedSubcomponent.qualifiedName,
          exportedProviderKeys =
            (localProviderKeys +
                injectedClasses.mapNotNull {
                  it.qualifiedName?.asString()?.let { type ->
                    BindingKey(type, null).asStorageKey()
                  }
                })
              .distinct()
              .sorted(),
          singletonProviderKeys = localSingletonProviderKeys.distinct().sorted(),
          exportedViewModelKeys =
            viewModels.mapNotNull { it.qualifiedName?.asString() }.distinct().sorted(),
          screens = localScreens,
          requiredProviderKeys = generatedSubcomponent.requiredProviderKeys,
        )
      } else {
        null
      }

    if (localDescriptor != null) {
      metadataSupport.generateMetadata(localDescriptor)
    }

    if (katanaApps.isNotEmpty()) {
      val aggregated = metadataSupport.getAggregatedMetadata(resolver, reportError)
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

      val skippedDescriptors = allDescriptors.filterNot { it in descriptors }
      skippedDescriptors.forEach { skipped ->
        logger.warn(
          "[Katana] Skipping aggregated subcomponent '${skipped.subcomponentQualifiedName}' because it is not resolvable on the current compilation classpath."
        )
      }

      validateDescriptorConflicts(descriptors, reportError)
      validateRootProviderRequirements(
        includedDescriptors = descriptors,
        skippedDescriptors = skippedDescriptors,
        onAggregationError = reportError,
      )

      val sourceFiles =
        (modules + injectedClasses + viewModels + katanaApps.filterIsInstance<KSDeclaration>())
          .mapNotNull { it.containingFile }
          .distinct()

      rootGenerator.generate(
        descriptors = descriptors,
        katanaApps = katanaApps,
        sourceFiles = sourceFiles,
        supportsNavigatorProvision = hasNavigationNavigatorSymbols(resolver),
        resolveKatanaAppSignature = { appFunction -> resolveKatanaAppSignature(appFunction) },
      )
    }

    val entryPoints =
      resolver
        .getSymbolsWithAnnotation("katana.KatanaAndroidEntryPoint")
        .filterIsInstance<KSClassDeclaration>()
        .filter { it.validate() }
        .toList()

    if (entryPoints.isNotEmpty()) {
      androidEntryPointGenerator.generate(entryPoints)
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
    screens: List<katana.processor.model.ScreenInfo>,
  ): String? {
    val candidates =
      buildList {
          addAll(modules.map { it.packageName.asString() })
          addAll(injectedClasses.map { it.packageName.asString() })
          addAll(viewModels.map { it.packageName.asString() })
          addAll(screens.map { it.packageName })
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

  private fun validateRootProviderRequirements(
    includedDescriptors: List<SubcomponentDescriptor>,
    skippedDescriptors: List<SubcomponentDescriptor>,
    onAggregationError: (String) -> Unit,
  ) {
    val includedProviderOwners =
      includedDescriptors
        .flatMap { descriptor -> descriptor.exportedProviderKeys.map { key -> key to descriptor } }
        .toMap()
    val skippedProviderOwners =
      skippedDescriptors
        .flatMap { descriptor -> descriptor.exportedProviderKeys.map { key -> key to descriptor } }
        .toMap()

    includedDescriptors.forEach { descriptor ->
      descriptor.requiredProviderKeys.sorted().forEach { requiredKey ->
        if (requiredKey in includedProviderOwners) return@forEach
        val skippedProvider = skippedProviderOwners[requiredKey]
        val message =
          if (skippedProvider != null) {
            "[Katana] Root graph includes '${descriptor.subcomponentQualifiedName}' from module '${descriptor.sourceModuleId}', which requires provider '$requiredKey', but the provider subcomponent '${skippedProvider.subcomponentQualifiedName}' from module '${skippedProvider.sourceModuleId}' is not resolvable on the current compilation classpath. Add the provider module as a dependency of the app/root module, or expose the provider through a module that is included by the root graph."
          } else {
            "[Katana] Root graph includes '${descriptor.subcomponentQualifiedName}' from module '${descriptor.sourceModuleId}', which requires provider '$requiredKey', but no included subcomponent exports that provider. Add a binding for '$requiredKey' to the root graph or expose the provider module to the app/root module."
          }
        onAggregationError(message)
      }
    }
  }

  private fun hasNavigationNavigatorSymbols(resolver: Resolver): Boolean {
    val navigatorClass =
      resolver.getClassDeclarationByName(
        resolver.getKSNameFromString("apps.totem.core.navigation.api.Navigator")
      )
    val appRouteClass =
      resolver.getClassDeclarationByName(
        resolver.getKSNameFromString("apps.totem.core.navigation.api.AppRoute")
      )
    val navigatorHolderClass =
      resolver.getClassDeclarationByName(
        resolver.getKSNameFromString("apps.totem.core.navigation.impl.NavigatorRuntimeHolder")
      )
    return navigatorClass != null && appRouteClass != null && navigatorHolderClass != null
  }

  private fun pickSourceFilePath(resolver: Resolver): String? =
    resolver
      .getAllFiles()
      .map { it.filePath }
      .firstOrNull { path -> path.contains("/src/") && !path.contains("/build/") }
      ?: resolver.getAllFiles().firstOrNull()?.filePath

  private fun parseBindingKey(raw: String): BindingKey? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    val parts = trimmed.split('|', limit = 2)
    val type = parts.firstOrNull()?.trim().orEmpty()
    if (type.isBlank()) return null
    val qualifier = parts.getOrNull(1)?.trim()?.ifBlank { null }
    return BindingKey(type = type, qualifier = qualifier)
  }

  private fun resolveKatanaAppSignature(appFunction: KSFunctionDeclaration): KatanaAppModel {
    val parameterModels =
      appFunction.parameters.map { parameter ->
        val name =
          parameter.name?.asString()
            ?: run {
              val message =
                "@KatanaApp function '${appFunction.qualifiedName?.asString()}' cannot use unnamed parameters."
              logger.error(message, appFunction)
              throw KatanaProcessorException(message)
            }

        val type = parameter.type.resolve()
        val declarationQualifiedName = type.declaration.qualifiedName?.asString()
        val returnTypeQualifiedName =
          type.arguments.firstOrNull()?.type?.resolve()?.declaration?.qualifiedName?.asString()
        val isContentLambda =
          name == "content" &&
            declarationQualifiedName == "kotlin.Function0" &&
            returnTypeQualifiedName == "kotlin.Unit"

        KatanaAppParameter(
          name = name,
          type = renderType(type),
          hasDefault = parameter.hasDefault,
          isContentLambda = isContentLambda,
        )
      }

    parameterModels
      .filter { !it.isContentLambda }
      .firstOrNull { !it.hasDefault }
      ?.let { invalidParam ->
        val message =
          "@KatanaApp function '${appFunction.qualifiedName?.asString()}' has unsupported parameter '${invalidParam.name}'. Non-'content' parameters must declare default values."
        logger.error(message, appFunction)
        throw KatanaProcessorException(message)
      }

    return KatanaAppModel(parameterModels)
  }

  private fun renderType(type: KSType): String {
    val declarationName =
      type.declaration.qualifiedName?.asString() ?: type.declaration.simpleName.asString()
    val renderedArguments =
      type.arguments
        .map { argument ->
          val renderedType = argument.type?.resolve()?.let { renderType(it) }
          when {
            argument.variance == Variance.STAR -> "*"
            renderedType == null -> "*"
            argument.variance == Variance.CONTRAVARIANT -> "in $renderedType"
            argument.variance == Variance.COVARIANT -> "out $renderedType"
            else -> renderedType
          }
        }
        .joinToString(", ")

    val baseType =
      if (renderedArguments.isBlank()) {
        declarationName
      } else {
        "$declarationName<$renderedArguments>"
      }

    return if (type.nullability == Nullability.NULLABLE) "$baseType?" else baseType
  }
}

class KatanaProcessorException(message: String) : IllegalStateException(message)

class KatanaProcessorProvider : SymbolProcessorProvider {
  override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
    KatanaProcessor(
      codeGenerator = environment.codeGenerator,
      logger = environment.logger,
      options = environment.options,
    )
}
