package katana.processor.codegen

import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import java.io.OutputStream
import katana.processor.KatanaProcessorException
import katana.processor.model.BindingKey
import katana.processor.model.ScreenInfo
import katana.processor.util.findQualifier
import katana.processor.util.getAnnotationsByType
import kotlin.math.absoluteValue

class FeatureSubcomponentGenerator(
  private val codeGenerator: CodeGenerator,
  private val logger: KSPLogger,
) {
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
      generatedImports.forEach { fqcn -> writer.write("import $fqcn\n") }
      writer.write("\n")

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
}
