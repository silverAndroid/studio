package dev.rururu.cops.shared.di.compiler.codegen

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import dev.rururu.cops.shared.di.compiler.model.BindingKind
import dev.rururu.cops.shared.di.compiler.model.BindingRef
import dev.rururu.cops.shared.di.compiler.model.ComponentRootRef
import dev.rururu.cops.shared.di.compiler.model.DependencyRef
import dev.rururu.cops.shared.di.compiler.model.GraphIr
import dev.rururu.cops.shared.di.compiler.model.KeyRef
import dev.rururu.cops.shared.di.compiler.model.RootRequestRef
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertTrue

class StaticGraphCodeGeneratorTest {
  @Test
  fun generatedProviders_useKotlinLazyWrapperWhenDependencyIsLazy() {
    val graph =
      GraphIr(
        bindings =
          listOf(
            BindingRef(
              key = KeyRef("foo.Bar"),
              implementationType = "foo.BarImpl",
              scope = "scope",
              kind = BindingKind.CONTRIBUTES_BINDING,
              dependencies = emptyList(),
              source = "foo.BarImpl",
            ),
            BindingRef(
              key = KeyRef("foo.Baz"),
              implementationType = "foo.BazImpl",
              scope = "scope",
              kind = BindingKind.CONTRIBUTES_BINDING,
              dependencies = listOf(DependencyRef(KeyRef("foo.Bar"), lazy = true)),
              source = "foo.BazImpl",
            ),
          ),
        setBindings = emptyList(),
        roots =
          listOf(
            ComponentRootRef(
              componentType = "foo.Graph",
              scope = "scope",
              requests = listOf(RootRequestRef("baz", KeyRef("foo.Baz"))),
            )
          ),
        isAggregatorModule = true,
      )

    val fake = FakeCodeGenerator()
    StaticGraphCodeGenerator(fake).generate(graph)

    val generated = fake.files.values.joinToString("\n")
    assertTrue(generated.contains("lazy { provide_foo_Bar() }"))
  }

  private class FakeCodeGenerator : CodeGenerator {
    val files = linkedMapOf<String, String>()

    override val generatedFile: Collection<File> = emptyList()

    override fun createNewFile(
      dependencies: Dependencies,
      packageName: String,
      fileName: String,
      extensionName: String,
    ): OutputStream {
      val baos = ByteArrayOutputStream()
      return object : OutputStream() {
        override fun write(b: Int) = baos.write(b)

        override fun close() {
          super.close()
          files["$packageName.$fileName"] = baos.toString(Charsets.UTF_8)
        }
      }
    }

    override fun createNewFileByPath(
      dependencies: Dependencies,
      path: String,
      extensionName: String,
    ): OutputStream = ByteArrayOutputStream()

    override fun associate(
      sources: List<KSFile>,
      packageName: String,
      fileName: String,
      extensionName: String,
    ) = Unit

    override fun associateByPath(sources: List<KSFile>, path: String, extensionName: String) = Unit

    override fun associateWithClasses(
      classes: List<KSClassDeclaration>,
      packageName: String,
      fileName: String,
      extensionName: String,
    ) = Unit
  }
}
