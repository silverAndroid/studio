package katana.processor.codegen

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.ksp.writeTo
import katana.processor.model.KatanaAppModel
import katana.processor.model.SubcomponentDescriptor

class RootComponentGenerator(private val codeGenerator: CodeGenerator) {

  fun generate(
    descriptors: List<SubcomponentDescriptor>,
    katanaApps: List<KSAnnotated>,
    sourceFiles: List<KSFile>,
    supportsNavigatorProvision: Boolean,
    resolveKatanaAppSignature: (KSFunctionDeclaration) -> KatanaAppModel,
  ) {
    val packageName = "katana.generated"
    val className = "KatanaComponent"
    val componentClass = ClassName(packageName, className)

    val fileSpec =
      FileSpec.builder(packageName, className)
        .addImport("androidx.compose.runtime", "remember")
        .addImport("androidx.compose.runtime", "CompositionLocalProvider")
        .addImport("androidx.navigation3.runtime", "rememberNavBackStack")
        .addImport("androidx.navigation3.runtime", "entryProvider")
        .addImport("androidx.navigation3.ui", "NavDisplay")
        .addImport("kotlinx.serialization.modules", "SerializersModule")
        .addImport("kotlinx.serialization.modules", "polymorphic")
        .apply {
          if (supportsNavigatorProvision) {
            addImport("apps.totem.core.navigation.api", "LocalNavigator")
            addImport("apps.totem.core.navigation.api", "Navigator")
            addImport("apps.totem.core.navigation.impl", "NavigatorRuntimeHolder")
          }
        }
        .addType(buildRootType(componentClass, descriptors))
        .addFunction(buildEntryProviderFunction(componentClass))
        .addFunction(buildSavedStateFunction(componentClass))
        .addFunction(buildRememberComponentFunction(componentClass))
        .apply {
          katanaApps.filterIsInstance<KSFunctionDeclaration>().forEach { appFunction ->
            val appName = appFunction.simpleName.asString()
            val appPackage = appFunction.packageName.asString()
            val appModel = resolveKatanaAppSignature(appFunction)

            addFunction(
              buildKatanaAppWrapperFunction(
                className = className,
                appPackage = appPackage,
                appName = appName,
                appModel = appModel,
                supportsNavigatorProvision = supportsNavigatorProvision,
                includeForwardedParameters = false,
              )
            )

            if (appModel.forwardedParameters.isNotEmpty()) {
              addFunction(
                buildKatanaAppWrapperFunction(
                  className = className,
                  appPackage = appPackage,
                  appName = appName,
                  appModel = appModel,
                  supportsNavigatorProvision = supportsNavigatorProvision,
                  includeForwardedParameters = true,
                )
              )
            }
          }
        }
        .build()

    try {
      fileSpec.writeTo(
        codeGenerator = codeGenerator,
        aggregating = true,
        originatingKSFiles = sourceFiles,
      )
    } catch (_: Exception) {
      return
    }
  }

  private fun buildRootType(
    componentClass: ClassName,
    descriptors: List<SubcomponentDescriptor>,
  ): TypeSpec {
    val listOfSubcomponents =
      ClassName("kotlin.collections", "List").parameterizedBy(CodegenPoetSupport.katanaSubcomponent)
    val setOfString = ClassName("kotlin.collections", "Set").parameterizedBy(STRING)
    val singletonInstancesType =
      ClassName("kotlin.collections", "MutableMap")
        .parameterizedBy(STRING, ClassName("kotlin", "Any"))

    val constructorSpec =
      FunSpec.constructorBuilder()
        .addParameter(
          ParameterSpec.builder("defaultExtras", CodegenPoetSupport.creationExtras)
            .defaultValue("%T.Empty", CodegenPoetSupport.creationExtras)
            .build()
        )
        .build()

    val rootTypeBuilder =
      TypeSpec.classBuilder(componentClass)
        .primaryConstructor(constructorSpec)
        .addSuperinterface(CodegenPoetSupport.katanaComponent)
        .addSuperinterface(CodegenPoetSupport.viewModelFactoryProvider)
        .addProperty(
          PropertySpec.builder(
              "defaultExtras",
              CodegenPoetSupport.creationExtras,
              KModifier.PRIVATE,
            )
            .initializer("defaultExtras")
            .build()
        )
        .addProperty(
          PropertySpec.builder("singletonInstances", singletonInstancesType, KModifier.PRIVATE)
            .initializer("mutableMapOf()")
            .build()
        )
        .addProperty(
          PropertySpec.builder("subcomponents", listOfSubcomponents)
            .addModifiers(KModifier.INTERNAL)
            .initializer(
              CodeBlock.builder()
                .add("listOf(\n")
                .apply {
                  descriptors.forEachIndexed { index, descriptor ->
                    add("  %T()", fqcnOrGuess(descriptor.subcomponentQualifiedName))
                    if (index < descriptors.lastIndex) add(",")
                    add("\n")
                  }
                }
                .add(")")
                .build()
            )
            .build()
        )

    val availableProviderKeys = descriptors.flatMap { it.exportedProviderKeys }.distinct().sorted()
    val singletonProviderKeys = descriptors.flatMap { it.singletonProviderKeys }.distinct().sorted()

    rootTypeBuilder.addProperty(
      PropertySpec.builder("availableProviderKeys", setOfString, KModifier.PRIVATE)
        .initializer(buildStringSetInitializer(availableProviderKeys))
        .build()
    )
    rootTypeBuilder.addProperty(
      PropertySpec.builder("singletonProviderKeys", setOfString, KModifier.PRIVATE)
        .initializer(buildStringSetInitializer(singletonProviderKeys))
        .build()
    )

    return rootTypeBuilder
      .addFunction(buildComponentExtrasFunction(componentClass))
      .addFunction(buildSingletonGetOrCreateFunction())
      .addFunction(buildRegisterEntriesFunction())
      .addFunction(buildInjectQualifiedFunction())
      .addFunction(buildInjectFunction())
      .addFunction(buildGetFactoryFunction())
      .build()
  }

  private fun buildStringSetInitializer(values: List<String>): CodeBlock =
    if (values.isEmpty()) {
      CodeBlock.of("emptySet()")
    } else {
      CodeBlock.builder()
        .add("setOf(\n")
        .apply {
          values.forEachIndexed { index, key ->
            add("  %S", key)
            if (index < values.lastIndex) add(",")
            add("\n")
          }
        }
        .add(")")
        .build()
    }

  private fun buildComponentExtrasFunction(componentClass: ClassName): FunSpec =
    FunSpec.builder("componentExtras")
      .addModifiers(KModifier.PRIVATE)
      .addParameter("base", CodegenPoetSupport.creationExtras)
      .returns(CodegenPoetSupport.creationExtras)
      .addCode(
        "return %T(base).apply { set(%T.COMPONENT, this@%T) }\n",
        CodegenPoetSupport.mutableCreationExtras,
        CodegenPoetSupport.katanaCreationExtras,
        componentClass,
      )
      .build()

  private fun buildSingletonGetOrCreateFunction(): FunSpec =
    FunSpec.builder("singletonGetOrCreate")
      .addTypeVariable(TypeVariableName("T", ClassName("kotlin", "Any")))
      .addModifiers(KModifier.PRIVATE)
      .addAnnotation(
        AnnotationSpec.builder(Suppress::class).addMember("%S", "UNCHECKED_CAST").build()
      )
      .addParameter("key", STRING)
      .addParameter(
        "create",
        ClassName("kotlin", "Function0").parameterizedBy(TypeVariableName("T")),
      )
      .returns(TypeVariableName("T"))
      .addCode("return singletonInstances.getOrPut(key) { create() } as T\n")
      .build()

  private fun buildRegisterEntriesFunction(): FunSpec =
    FunSpec.builder("registerEntries")
      .addParameter(
        "scope",
        CodegenPoetSupport.entryProviderScope.parameterizedBy(CodegenPoetSupport.navKey),
      )
      .addCode("subcomponents.forEach { it.registerEntries(scope, this) }\n")
      .build()

  private fun buildInjectQualifiedFunction(): FunSpec =
    FunSpec.builder("injectQualified")
      .addModifiers(KModifier.OVERRIDE)
      .addTypeVariable(TypeVariableName("T", ClassName("kotlin", "Any")))
      .addAnnotation(
        AnnotationSpec.builder(Suppress::class).addMember("%S", "UNCHECKED_CAST").build()
      )
      .addParameter(
        "clazz",
        ClassName("kotlin.reflect", "KClass").parameterizedBy(TypeVariableName("T")),
      )
      .addParameter("qualifier", ClassName("kotlin", "String").copy(nullable = true))
      .returns(TypeVariableName("T"))
      .addCode(
        """
        val baseKey = clazz.simpleName ?: error("Cannot inject unnamed class: " + clazz)
        val key = if (qualifier.isNullOrBlank()) baseKey else "${'$'}baseKey|${'$'}qualifier"
        val owner = subcomponents.firstOrNull { it.canProvide(key) }
        if (owner == null) {
            val includedSubcomponents = subcomponents.joinToString { it.sourceModuleId }
            error("Unknown dependency class: " + key + ". Available provider keys: " + availableProviderKeys.joinToString() + ". Included subcomponents: " + includedSubcomponents)
        }
        return if (owner.isSingleton(key) || key in singletonProviderKeys) {
            singletonGetOrCreate(key) { owner.provide(key, componentExtras(defaultExtras)) as T }
        } else {
            owner.provide(key, componentExtras(defaultExtras)) as T
        }
        """
          .trimIndent() + "\n"
      )
      .build()

  private fun buildInjectFunction(): FunSpec =
    FunSpec.builder("inject")
      .addModifiers(KModifier.OVERRIDE)
      .addTypeVariable(TypeVariableName("T", ClassName("kotlin", "Any")))
      .addAnnotation(
        AnnotationSpec.builder(Suppress::class).addMember("%S", "UNCHECKED_CAST").build()
      )
      .addParameter(
        "clazz",
        ClassName("kotlin.reflect", "KClass").parameterizedBy(TypeVariableName("T")),
      )
      .returns(TypeVariableName("T"))
      .addCode("return injectQualified(clazz, null)\n")
      .build()

  private fun buildGetFactoryFunction(): FunSpec =
    FunSpec.builder("getFactory")
      .addModifiers(KModifier.OVERRIDE)
      .addTypeVariable(TypeVariableName("T", CodegenPoetSupport.viewModel))
      .addParameter(
        "modelClass",
        ClassName("kotlin.reflect", "KClass").parameterizedBy(TypeVariableName("T")),
      )
      .addParameter("extras", CodegenPoetSupport.creationExtras)
      .returns(CodegenPoetSupport.viewModelProvider.nestedClass("Factory"))
      .addCode(
        """
        val key = modelClass.simpleName ?: error("Cannot create unnamed ViewModel: " + modelClass)
        val owner = subcomponents.firstOrNull { it.canCreateViewModel(key) }
            ?: error("Unknown ViewModel class: " + key)
        return owner.getFactory(key, componentExtras(extras))
            ?: error("No factory returned for ViewModel class: " + key)
        """
          .trimIndent() + "\n"
      )
      .build()

  private fun buildEntryProviderFunction(componentClass: ClassName): FunSpec =
    FunSpec.builder("getKatanaEntryProvider")
      .receiver(CodegenPoetSupport.entryProviderScope.parameterizedBy(CodegenPoetSupport.navKey))
      .addParameter("component", CodegenPoetSupport.katanaComponent)
      .addCode(
        """
        val katanaComponent = component as %T
        katanaComponent.registerEntries(this)
        """
          .trimIndent() + "\n",
        componentClass,
      )
      .build()

  private fun buildSavedStateFunction(componentClass: ClassName): FunSpec =
    FunSpec.builder("getKatanaSavedStateConfiguration")
      .addParameter("component", componentClass)
      .returns(CodegenPoetSupport.savedStateConfiguration)
      .addCode(
        """
        return SavedStateConfiguration {
            serializersModule = SerializersModule {
                polymorphic(NavKey::class) {
                    component.subcomponents.forEach { it.registerNavKeySubclasses(this) }
                }
            }
        }
        """
          .trimIndent() + "\n"
      )
      .build()

  private fun buildRememberComponentFunction(componentClass: ClassName): FunSpec =
    FunSpec.builder("rememberKatanaComponent")
      .addAnnotation(AnnotationSpec.builder(CodegenPoetSupport.composable).build())
      .returns(componentClass)
      .addCode("return remember { %T() }\n", componentClass)
      .build()

  private fun buildKatanaAppWrapperFunction(
    className: String,
    appPackage: String,
    appName: String,
    appModel: KatanaAppModel,
    supportsNavigatorProvision: Boolean,
    includeForwardedParameters: Boolean,
  ): FunSpec {
    val componentClass = ClassName("katana.generated", className)
    val builder =
      FunSpec.builder("Katana_$appName")
        .addAnnotation(AnnotationSpec.builder(CodegenPoetSupport.composable).build())

    if (includeForwardedParameters) {
      appModel.forwardedParameters.forEach { parameter ->
        builder.addParameter(
          ParameterSpec.builder(parameter.name, fqcnOrGuess(parameter.type)).build()
        )
      }
    }

    builder.addParameter(
      ParameterSpec.builder("component", componentClass)
        .defaultValue("rememberKatanaComponent()")
        .build()
    )
    builder.addParameter(
      ParameterSpec.builder("initialBackStack", CodegenPoetSupport.navKey)
        .addModifiers(KModifier.VARARG)
        .build()
    )

    val forwardedParameters =
      if (includeForwardedParameters) appModel.forwardedParameters else emptyList()
    val contentParameter = appModel.contentParameter

    val body =
      CodeBlock.builder()
        .addStatement("val config = remember { getKatanaSavedStateConfiguration(component) }")
        .addStatement("val backStack = rememberNavBackStack(config, *initialBackStack)")

    if (supportsNavigatorProvision) {
      body
        .addStatement(
          "val navigatorFactory = remember(component) { component.inject(Navigator.Factory::class) }"
        )
        .addStatement(
          "val navigator = remember(component, backStack) { navigatorFactory.create(backStack) }"
        )
        .addStatement("NavigatorRuntimeHolder.publish(navigator)")
    }

    body.beginControlFlow("component.Provide")
    if (supportsNavigatorProvision) {
      body.beginControlFlow("CompositionLocalProvider(LocalNavigator provides navigator)")
    }

    if (contentParameter == null) {
      body.add("%L.%L(\n", appPackage, appName)
      forwardedParameters.forEach { parameter ->
        body.add("  %N = %N,\n", parameter.name, parameter.name)
      }
      body.add(")\n")
    } else {
      body.add("%L.%L(\n", appPackage, appName)
      forwardedParameters.forEach { parameter ->
        body.add("  %N = %N,\n", parameter.name, parameter.name)
      }
      body.add("  %N = {\n", contentParameter.name)
      body.add(
        """
        NavDisplay(
          backStack = backStack,
          onBack = { if (backStack.size > 1) backStack.removeLast() },
          entryProvider = entryProvider { getKatanaEntryProvider(component) }
        )
        """
          .trimIndent() + "\n"
      )
      body.add("  },\n")
      body.add(")\n")
    }

    if (supportsNavigatorProvision) {
      body.endControlFlow()
    }
    body.endControlFlow()

    builder.addCode(body.build())
    return builder.build()
  }
}
