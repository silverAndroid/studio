package katana.processor.codegen

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import java.io.OutputStream
import katana.processor.model.SubcomponentDescriptor

class RootComponentGenerator(private val codeGenerator: CodeGenerator) {
  enum class KatanaAppSignature {
    NO_ARGS,
    CONTENT_LAMBDA,
    INVALID,
  }

  fun generate(
    descriptors: List<SubcomponentDescriptor>,
    katanaApps: List<KSAnnotated>,
    sourceFiles: List<KSFile>,
    supportsNavigatorProvision: Boolean,
    resolveKatanaAppSignature: (KSFunctionDeclaration) -> KatanaAppSignature,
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

          KatanaAppSignature.INVALID -> Unit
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
}
