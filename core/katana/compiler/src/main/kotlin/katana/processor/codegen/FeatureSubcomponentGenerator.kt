package katana.processor.codegen

import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSValueParameter
import com.squareup.kotlinpoet.ANY
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.ksp.writeTo
import katana.processor.KatanaProcessorException
import katana.processor.model.BindingKey
import katana.processor.model.BindingScope
import katana.processor.model.ScreenInfo
import katana.processor.util.findQualifier
import katana.processor.util.getAnnotationsByType
import kotlin.math.absoluteValue

class FeatureSubcomponentGenerator(
  private val codeGenerator: CodeGenerator,
  private val logger: KSPLogger,
) {
  private data class ProviderEntry(val function: KSFunctionDeclaration, val scope: BindingScope)

  fun generate(
    sourceModuleId: String,
    featureSourcePackage: String,
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
    screens: List<ScreenInfo>,
  ): String {
    val packageName = "katana.generated"
    val hashSeed = "$sourceModuleId|$featureSourcePackage"
    val className = "KatanaSubcomponent_${hashSeed.hashCode().absoluteValue.toString(16)}"

    val injectableByFqcn =
      (injectedClasses + viewModels)
        .mapNotNull { decl -> decl.qualifiedName?.asString()?.let { it to decl } }
        .toMap()

    val providerByReturnType = linkedMapOf<BindingKey, ProviderEntry>()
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

      module.getDeclaredFunctions().forEach { fn ->
        if (fn.getAnnotationsByType("katana.Provides").any()) {
          val returnType = fn.returnType?.resolve()?.declaration?.qualifiedName?.asString()
          if (returnType != null) {
            val fnScope =
              if (fn.getAnnotationsByType("katana.Singleton").any()) {
                BindingScope.SINGLETON
              } else {
                moduleScope
              }
            providerByReturnType[BindingKey(returnType, findQualifier(fn))] =
              ProviderEntry(function = fn, scope = fnScope)
          }
        }
      }
    }

    val hasAndroidDependencies =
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

    val providerKeys =
      (providerByReturnType.keys.map { it.asStorageKey() } +
          injectedClasses.mapNotNull {
            it.qualifiedName?.asString()?.let { type -> BindingKey(type, null).asStorageKey() }
          })
        .distinct()
        .sorted()
    val singletonProviderKeys =
      providerByReturnType
        .filterValues { it.scope == BindingScope.SINGLETON }
        .keys
        .map { it.asStorageKey() }
        .distinct()
        .sorted()
    val viewModelKeys = viewModels.mapNotNull { it.qualifiedName?.asString() }.distinct().sorted()

    val fileSpec =
      FileSpec.builder(packageName, className)
        .addType(
          buildSubcomponentType(
            className = className,
            sourceModuleId = sourceModuleId,
            modules = modules,
            injectedClasses = injectedClasses,
            viewModels = viewModels,
            screens = screens,
            injectableByFqcn = injectableByFqcn,
            providerByReturnType = providerByReturnType,
            hasAndroidDependencies = hasAndroidDependencies,
            providerKeys = providerKeys,
            singletonProviderKeys = singletonProviderKeys,
            viewModelKeys = viewModelKeys,
          )
        )
        .build()

    try {
      fileSpec.writeTo(
        codeGenerator = codeGenerator,
        aggregating = false,
        originatingKSFiles =
          (modules + injectedClasses + viewModels).mapNotNull { it.containingFile },
      )
    } catch (_: Exception) {
      return "$packageName.$className"
    }

    return "$packageName.$className"
  }

  private fun buildSubcomponentType(
    className: String,
    sourceModuleId: String,
    modules: List<KSClassDeclaration>,
    injectedClasses: List<KSClassDeclaration>,
    viewModels: List<KSClassDeclaration>,
    screens: List<ScreenInfo>,
    injectableByFqcn: Map<String, KSClassDeclaration>,
    providerByReturnType: LinkedHashMap<BindingKey, ProviderEntry>,
    hasAndroidDependencies: Boolean,
    providerKeys: List<String>,
    singletonProviderKeys: List<String>,
    viewModelKeys: List<String>,
  ): TypeSpec {
    val typeBuilder =
      TypeSpec.classBuilder(className)
        .addSuperinterface(CodegenPoetSupport.katanaSubcomponent)
        .addProperty(
          PropertySpec.builder("sourceModuleId", STRING)
            .addModifiers(KModifier.OVERRIDE)
            .initializer("%S", sourceModuleId)
            .build()
        )

    modules.forEach { module ->
      val moduleName = module.simpleName.asString()
      val varName = moduleName.replaceFirstChar { it.lowercase() }
      val moduleType = fqcnOrGuess(module.qualifiedName?.asString() ?: moduleName)
      typeBuilder.addProperty(
        PropertySpec.builder(varName, moduleType, KModifier.PRIVATE)
          .initializer(
            if (module.classKind == ClassKind.OBJECT) {
              CodeBlock.of("%T", moduleType)
            } else {
              CodeBlock.of("%T()", moduleType)
            }
          )
          .build()
      )
    }

    modules.forEach { module ->
      val moduleName = module.simpleName.asString()
      val varName = moduleName.replaceFirstChar { it.lowercase() }

      module.getDeclaredFunctions().forEach { fn ->
        if (!fn.getAnnotationsByType("katana.Provides").any()) return@forEach

        val fnName = fn.simpleName.asString()
        val returnTypeFqcn =
          fn.returnType?.resolve()?.declaration?.qualifiedName?.asString() ?: return@forEach
        val returnType = fqcnOrGuess(returnTypeFqcn)

        val args =
          fn.parameters.map { param ->
            resolveProviderArgument(
              param = param,
              module = module,
              function = fn,
              injectableByFqcn = injectableByFqcn,
              providerByReturnType = providerByReturnType,
            )
          }

        val moduleCall =
          CodeBlock.builder()
            .add("%N.%N(", varName, fnName)
            .apply {
              args.forEachIndexed { index, argument ->
                if (index > 0) add(", ")
                add("%L", argument)
              }
            }
            .add(")")
            .build()

        typeBuilder.addFunction(
          FunSpec.builder(fnName)
            .addModifiers(KModifier.PRIVATE)
            .addParameter("extras", CodegenPoetSupport.creationExtras)
            .returns(returnType)
            .addStatement("return %L", moduleCall)
            .build()
        )
      }
    }

    (injectedClasses + viewModels).forEach { klass ->
      val fnName = "provide${klass.simpleName.asString()}"
      val simpleName = klass.simpleName.asString()
      val classType = fqcnOrGuess(klass.qualifiedName?.asString() ?: simpleName)

      val args =
        klass.primaryConstructor?.parameters?.map { param ->
          resolveConstructorArgument(
            param = param,
            owner = klass,
            screens = screens,
            injectableByFqcn = injectableByFqcn,
            providerByReturnType = providerByReturnType,
          )
        } ?: emptyList()

      val constructorCall =
        CodeBlock.builder()
          .add("%T(", classType)
          .apply {
            args.forEachIndexed { index, argument ->
              if (index > 0) add(", ")
              add("%L", argument)
            }
          }
          .add(")")
          .build()

      typeBuilder.addFunction(
        FunSpec.builder(fnName)
          .addModifiers(KModifier.PRIVATE)
          .addParameter("extras", CodegenPoetSupport.creationExtras)
          .returns(classType)
          .addStatement("return %L", constructorCall)
          .build()
      )
    }

    typeBuilder
      .addFunction(buildCanProvideFunction())
      .addFunction(buildIsSingletonFunction())
      .addFunction(
        buildProvideFunction(
          className = className,
          hasAndroidDependencies = hasAndroidDependencies,
          providerByReturnType = providerByReturnType,
          injectedClasses = injectedClasses,
        )
      )
      .addFunction(buildCanCreateViewModelFunction())
      .addFunction(buildGetFactoryFunction(viewModels))
      .addFunction(buildRegisterEntriesFunction(screens))
      .addFunction(buildRegisterNavKeySubclassesFunction(screens))
      .addType(
        TypeSpec.companionObjectBuilder()
          .addProperty(buildStringSetProperty("EXPORTED_PROVIDER_KEYS", providerKeys))
          .addProperty(buildStringSetProperty("SINGLETON_PROVIDER_KEYS", singletonProviderKeys))
          .addProperty(buildStringSetProperty("EXPORTED_VIEWMODEL_KEYS", viewModelKeys))
          .build()
      )

    return typeBuilder.build()
  }

  private fun resolveProviderArgument(
    param: KSValueParameter,
    module: KSClassDeclaration,
    function: KSFunctionDeclaration,
    injectableByFqcn: Map<String, KSClassDeclaration>,
    providerByReturnType: LinkedHashMap<BindingKey, ProviderEntry>,
  ): CodeBlock {
    val resolved = param.type.resolve()
    val paramFqcn = resolved.declaration.qualifiedName?.asString()
    val paramSimple = resolved.declaration.simpleName.asString()
    val paramQualifier = findQualifier(param)

    return when {
      paramFqcn == "android.content.Context" && paramQualifier == "katana.ApplicationContext" ->
        CodeBlock.of(
          "extras[%T.APPLICATION_CONTEXT] as %T",
          CodegenPoetSupport.katanaCreationExtras,
          fqcnOrGuess(paramFqcn),
        )

      paramFqcn == "android.content.Context" && paramQualifier == "katana.ActivityContext" ->
        CodeBlock.of(
          "extras[%T.ACTIVITY_CONTEXT] as %T",
          CodegenPoetSupport.katanaCreationExtras,
          fqcnOrGuess(paramFqcn),
        )

      paramFqcn == "android.app.Activity" ->
        CodeBlock.of(
          "extras[%T.ACTIVITY] as %T",
          CodegenPoetSupport.katanaCreationExtras,
          fqcnOrGuess(paramFqcn),
        )

      paramFqcn != null &&
        providerByReturnType.containsKey(BindingKey(paramFqcn, paramQualifier)) -> {
        val providerFn =
          providerByReturnType
            .getValue(BindingKey(paramFqcn, paramQualifier))
            .function
            .simpleName
            .asString()
        CodeBlock.of("%N(extras)", providerFn)
      }

      paramFqcn != null && providerByReturnType.containsKey(BindingKey(paramFqcn, null)) -> {
        val providerFn =
          providerByReturnType.getValue(BindingKey(paramFqcn, null)).function.simpleName.asString()
        CodeBlock.of("%N(extras)", providerFn)
      }

      paramFqcn != null && injectableByFqcn.containsKey(paramFqcn) ->
        CodeBlock.of("provide%L(extras)", paramSimple)

      paramFqcn != null ->
        CodeBlock.of(
          "(extras[%T.COMPONENT] as %T).inject(%T::class)",
          CodegenPoetSupport.katanaCreationExtras,
          CodegenPoetSupport.katanaComponent,
          fqcnOrGuess(paramFqcn),
        )

      else -> {
        val message =
          "[Katana] Unable to resolve @Provides parameter type for '${module.qualifiedName?.asString()}.${function.simpleName.asString()}'."
        logger.error(message, function)
        throw KatanaProcessorException(message)
      }
    }
  }

  private fun resolveConstructorArgument(
    param: KSValueParameter,
    owner: KSClassDeclaration,
    screens: List<ScreenInfo>,
    injectableByFqcn: Map<String, KSClassDeclaration>,
    providerByReturnType: LinkedHashMap<BindingKey, ProviderEntry>,
  ): CodeBlock {
    val resolved = param.type.resolve()
    val paramFqcn = resolved.declaration.qualifiedName?.asString()
    val paramSimple = resolved.declaration.simpleName.asString()
    val paramQualifier = findQualifier(param)
    val navForVm = screens.find { it.viewModelQualifiedName == owner.qualifiedName?.asString() }

    return when {
      navForVm != null && paramFqcn == navForVm.navKeyQualifiedName ->
        CodeBlock.of(
          "extras[%T.NAV_KEY] as %T",
          CodegenPoetSupport.katanaCreationExtras,
          fqcnOrGuess(paramFqcn),
        )

      paramFqcn != null &&
        providerByReturnType.containsKey(BindingKey(paramFqcn, paramQualifier)) -> {
        val providerFn =
          providerByReturnType
            .getValue(BindingKey(paramFqcn, paramQualifier))
            .function
            .simpleName
            .asString()
        CodeBlock.of("%N(extras)", providerFn)
      }

      paramFqcn != null && providerByReturnType.containsKey(BindingKey(paramFqcn, null)) -> {
        val providerFn =
          providerByReturnType.getValue(BindingKey(paramFqcn, null)).function.simpleName.asString()
        CodeBlock.of("%N(extras)", providerFn)
      }

      paramFqcn != null && injectableByFqcn.containsKey(paramFqcn) ->
        CodeBlock.of("provide%L(extras)", paramSimple)

      paramFqcn != null ->
        CodeBlock.of(
          "(extras[%T.COMPONENT] as %T).inject(%T::class)",
          CodegenPoetSupport.katanaCreationExtras,
          CodegenPoetSupport.katanaComponent,
          fqcnOrGuess(paramFqcn),
        )

      else -> {
        val message =
          "[Katana] Unable to resolve constructor parameter type for '${owner.qualifiedName?.asString()}' parameter '${param.name?.asString()}'."
        logger.error(message, owner)
        throw KatanaProcessorException(message)
      }
    }
  }

  private fun buildCanProvideFunction(): FunSpec =
    FunSpec.builder("canProvide")
      .addModifiers(KModifier.OVERRIDE)
      .addParameter("typeKey", STRING)
      .returns(Boolean::class)
      .addStatement("return typeKey in EXPORTED_PROVIDER_KEYS")
      .build()

  private fun buildIsSingletonFunction(): FunSpec =
    FunSpec.builder("isSingleton")
      .addModifiers(KModifier.OVERRIDE)
      .addParameter("typeKey", STRING)
      .returns(Boolean::class)
      .addStatement("return typeKey in SINGLETON_PROVIDER_KEYS")
      .build()

  private fun buildProvideFunction(
    className: String,
    hasAndroidDependencies: Boolean,
    providerByReturnType: LinkedHashMap<BindingKey, ProviderEntry>,
    injectedClasses: List<KSClassDeclaration>,
  ): FunSpec {
    val builder =
      FunSpec.builder("provide")
        .addModifiers(KModifier.OVERRIDE)
        .addParameter("typeKey", STRING)
        .addParameter("extras", CodegenPoetSupport.creationExtras)
        .returns(ANY)
        .beginControlFlow("return when (typeKey)")

    if (hasAndroidDependencies) {
      if (
        !providerByReturnType.containsKey(
          BindingKey("android.content.Context", "katana.ApplicationContext")
        )
      ) {
        builder.addStatement(
          "%S -> extras[%T.APPLICATION_CONTEXT] as %T",
          "android.content.Context|katana.ApplicationContext",
          CodegenPoetSupport.katanaCreationExtras,
          ANY,
        )
      }
      if (
        !providerByReturnType.containsKey(
          BindingKey("android.content.Context", "katana.ActivityContext")
        )
      ) {
        builder.addStatement(
          "%S -> extras[%T.ACTIVITY_CONTEXT] as %T",
          "android.content.Context|katana.ActivityContext",
          CodegenPoetSupport.katanaCreationExtras,
          ANY,
        )
      }
      if (!providerByReturnType.containsKey(BindingKey("android.content.Context", null))) {
        builder.addStatement(
          "%S -> extras[%T.APPLICATION_CONTEXT] as %T",
          "android.content.Context",
          CodegenPoetSupport.katanaCreationExtras,
          ANY,
        )
      }
      if (!providerByReturnType.containsKey(BindingKey("android.app.Activity", null))) {
        builder.addStatement(
          "%S -> extras[%T.ACTIVITY] as %T",
          "android.app.Activity",
          CodegenPoetSupport.katanaCreationExtras,
          ANY,
        )
      }
    }

    providerByReturnType.forEach { (key, value) ->
      builder.addStatement(
        "%S -> %N(extras)",
        key.asStorageKey(),
        value.function.simpleName.asString(),
      )
    }

    injectedClasses.forEach { injected ->
      val key =
        injected.qualifiedName?.asString()?.let { BindingKey(it, null).asStorageKey() }
          ?: return@forEach
      builder.addStatement("%S -> provide%L(extras)", key, injected.simpleName.asString())
    }

    builder.addStatement(
      "else -> error(%S + typeKey + %S)",
      "Unknown provider key: ",
      " in subcomponent $className",
    )

    return builder.endControlFlow().build()
  }

  private fun buildCanCreateViewModelFunction(): FunSpec =
    FunSpec.builder("canCreateViewModel")
      .addModifiers(KModifier.OVERRIDE)
      .addParameter("modelClassName", STRING)
      .returns(Boolean::class)
      .addStatement("return modelClassName in EXPORTED_VIEWMODEL_KEYS")
      .build()

  private fun buildGetFactoryFunction(viewModels: List<KSClassDeclaration>): FunSpec {
    val factoryType = CodegenPoetSupport.viewModelProvider.nestedClass("Factory")
    val kClassType = ClassName("kotlin.reflect", "KClass")

    val builder =
      FunSpec.builder("getFactory")
        .addModifiers(KModifier.OVERRIDE)
        .addParameter("modelClassName", STRING)
        .addParameter("extras", CodegenPoetSupport.creationExtras)
        .returns(factoryType.copy(nullable = true))
        .beginControlFlow("return when (modelClassName)")

    viewModels.forEach { vm ->
      val key = vm.qualifiedName?.asString() ?: return@forEach
      val simple = vm.simpleName.asString()

      builder.addCode("%S -> object : %T {\n", key, factoryType)
      builder.addCode("  @Suppress(\"UNCHECKED_CAST\")\n")
      builder.addCode(
        "  override fun <T : %T> create(modelClass: %T<T>, creationExtras: %T): T {\n",
        CodegenPoetSupport.viewModel,
        kClassType,
        CodegenPoetSupport.creationExtras,
      )
      builder.addCode(
        "    val scopedExtras = %T(extras).apply {\n",
        CodegenPoetSupport.mutableCreationExtras,
      )
      builder.addCode(
        "      set(%T.COMPONENT, extras[%T.COMPONENT] ?: creationExtras[%T.COMPONENT] ?: error(%S))\n",
        CodegenPoetSupport.katanaCreationExtras,
        CodegenPoetSupport.katanaCreationExtras,
        CodegenPoetSupport.katanaCreationExtras,
        "Missing Katana component in CreationExtras",
      )
      builder.addCode(
        "      creationExtras[%T.NAV_KEY]?.let { set(%T.NAV_KEY, it) }\n",
        CodegenPoetSupport.katanaCreationExtras,
        CodegenPoetSupport.katanaCreationExtras,
      )
      builder.addCode(
        "      creationExtras[%T.APPLICATION_CONTEXT]?.let { set(%T.APPLICATION_CONTEXT, it) }\n",
        CodegenPoetSupport.katanaCreationExtras,
        CodegenPoetSupport.katanaCreationExtras,
      )
      builder.addCode(
        "      creationExtras[%T.ACTIVITY_CONTEXT]?.let { set(%T.ACTIVITY_CONTEXT, it) }\n",
        CodegenPoetSupport.katanaCreationExtras,
        CodegenPoetSupport.katanaCreationExtras,
      )
      builder.addCode(
        "      creationExtras[%T.ACTIVITY]?.let { set(%T.ACTIVITY, it) }\n",
        CodegenPoetSupport.katanaCreationExtras,
        CodegenPoetSupport.katanaCreationExtras,
      )
      builder.addCode("    }\n")
      builder.addCode("    return provide%L(scopedExtras) as T\n", simple)
      builder.addCode("  }\n")
      builder.addCode("}\n")
    }

    builder.addStatement("else -> null")
    return builder.endControlFlow().build()
  }

  private fun buildRegisterEntriesFunction(screens: List<ScreenInfo>): FunSpec {
    val entryScopeType =
      CodegenPoetSupport.entryProviderScope.parameterizedBy(CodegenPoetSupport.navKey)
    val katanaViewModelMember = MemberName("katana", "katanaViewModel")

    val builder =
      FunSpec.builder("registerEntries")
        .addModifiers(KModifier.OVERRIDE)
        .addParameter("scope", entryScopeType)
        .addParameter("component", CodegenPoetSupport.katanaComponent)

    screens.forEach { screen ->
      val navKeyType = fqcnOrGuess(screen.navKeyQualifiedName)
      val viewModelType = fqcnOrGuess(screen.viewModelQualifiedName)
      val screenMember = MemberName(screen.packageName, screen.name)

      builder.beginControlFlow("scope.entry<%T> { navKey ->", navKeyType)
      builder.addStatement(
        "val viewModel = %M(%T::class, component, navKey)",
        katanaViewModelMember,
        viewModelType,
      )
      builder.addStatement("%M(viewModel = viewModel)", screenMember)
      builder.endControlFlow()
    }

    return builder.build()
  }

  private fun buildRegisterNavKeySubclassesFunction(screens: List<ScreenInfo>): FunSpec {
    val builderType =
      CodegenPoetSupport.polymorphicModuleBuilder.parameterizedBy(CodegenPoetSupport.navKey)

    val builder =
      FunSpec.builder("registerNavKeySubclasses")
        .addModifiers(KModifier.OVERRIDE)
        .addParameter(ParameterSpec.builder("builder", builderType).build())

    screens
      .map { it.navKeySimpleName to it.navKeyQualifiedName }
      .distinctBy { it.second }
      .forEach { (_, qualifiedName) ->
        val navKeyType = fqcnOrGuess(qualifiedName)
        builder.addStatement("builder.subclass(%T::class, %T.serializer())", navKeyType, navKeyType)
      }

    return builder.build()
  }

  private fun buildStringSetProperty(name: String, values: List<String>): PropertySpec {
    val setOfString = ClassName("kotlin.collections", "Set").parameterizedBy(STRING)
    val initializer =
      if (values.isEmpty()) {
        CodeBlock.of("emptySet()")
      } else {
        CodeBlock.builder()
          .add("setOf(\n")
          .apply {
            values.forEachIndexed { index, value ->
              add("  %S", value)
              if (index < values.lastIndex) add(",")
              add("\n")
            }
          }
          .add(")")
          .build()
      }

    return PropertySpec.builder(name, setOfString, KModifier.PRIVATE)
      .initializer(initializer)
      .build()
  }
}
