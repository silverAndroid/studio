package katana.processor

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import com.tschuchort.compiletesting.kspProcessorOptions
import com.tschuchort.compiletesting.kspSourcesDir
import com.tschuchort.compiletesting.symbolProcessorProviders
import com.tschuchort.compiletesting.useKsp2
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
class ModuleAggregationTest {

  private val hiltFakes =
    SourceFile.kotlin(
      "HiltFakes.kt",
      """
      package katana
      import androidx.compose.runtime.Composable
      import kotlin.reflect.KClass
      interface KatanaComponent {
          fun <T : Any> inject(clazz: KClass<T>): T
          @Composable
          fun Provide(content: @Composable () -> Unit) { content() }
      }
      interface ViewModelFactoryProvider {
          fun <T : androidx.lifecycle.ViewModel> getFactory(modelClass: KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): androidx.lifecycle.ViewModelProvider.Factory
      }
      object KatanaCreationExtras { val NAV_KEY = object : androidx.lifecycle.viewmodel.CreationExtras.Key<Any> {} }
      @Suppress("UNCHECKED_CAST")
      fun <T : androidx.lifecycle.ViewModel> katanaViewModel(modelClass: KClass<T>, component: KatanaComponent, navKey: Any? = null): T {
          return component.inject(modelClass as KClass<Any>) as T
      }
      @Composable fun KatanaApp(component: KatanaComponent, content: @Composable () -> Unit) {}
      """
        .trimIndent(),
    )

  private val composeFakes =
    SourceFile.kotlin(
      "ComposeFakes.kt",
      """
      package androidx.compose.runtime
      @Target(AnnotationTarget.FUNCTION, AnnotationTarget.TYPE, AnnotationTarget.PROPERTY_GETTER)
      annotation class Composable
      fun <T> remember(calculation: () -> T): T = calculation()
      """
        .trimIndent(),
    )

  @Test
  fun `test metadata generation for modules and injected classes`() {
    val source =
      SourceFile.kotlin(
        "LibraryCode.kt",
        """
        package katana.lib
        import katana.*

        @Module
        class LibModule {
            @Provides
            fun provideString(): String = "Lib"
        }

        @Inject
        class LibService
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source)
        inheritClassPath = true
        messageOutputStream = System.out
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode)

    // Find metadata.json anywhere in the compilation directory
    val metadataFile = compilation.workingDir.walkTopDown().find { it.name == "metadata.json" }

    assertTrue(
      metadataFile != null,
      "Metadata file was not generated in ${compilation.workingDir.absolutePath}",
    )
    val content = metadataFile.readText()

    // Verify content contains our classes
    assertTrue(content.contains("katana.lib.LibModule"), "Metadata missing LibModule")
    assertTrue(content.contains("katana.lib.LibService"), "Metadata missing LibService")
  }

  @Test
  fun `test aggregation of multiple modules across libraries`() {
    // 1. Compile a library to get its metadata
    val libSource =
      SourceFile.kotlin(
        "LibCode.kt",
        """
        package katana.lib
        import katana.*
        @Module class LibModule { @Provides fun provideInt(): Int = 42 }
        """
          .trimIndent(),
      )

    val libCompilation =
      KotlinCompilation().apply {
        sources = listOf(libSource)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }
    assertEquals(KotlinCompilation.ExitCode.OK, libCompilation.compile().exitCode)
    val libMetadata = libCompilation.workingDir.walkTopDown().find { it.name == "metadata.json" }!!

    // 2. Compile app module, using metadata from lib
    val appSource =
      SourceFile.kotlin(
        "AppCode.kt",
        """
        package katana.app
        import katana.*
        @KatanaApp @androidx.compose.runtime.Composable fun MyApp() {}
        """
          .trimIndent(),
      )

    val appCompilation =
      KotlinCompilation().apply {
        sources = listOf(appSource, hiltFakes, composeFakes)
        classpaths = listOf(libCompilation.classesDir)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.metadata.paths"] = libMetadata.absolutePath
        }
      }

    val result = appCompilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

    val kspDir = appCompilation.kspSourcesDir
    val generatedFile = kspDir.walkTopDown().find { it.name == "KatanaComponent.kt" }

    assertTrue(
      generatedFile != null,
      "KatanaComponent.kt was not generated. Compilation output: ${result.messages}",
    )
    val content = generatedFile.readText()

    // Verify it aggregated LibModule from metadata
    assertTrue(
      content.contains("import katana.lib.LibModule"),
      "App component missing LibModule import",
    )
    assertTrue(
      content.contains("private val libModule = LibModule()"),
      "App component missing LibModule field",
    )
  }

  @Test
  fun `test @InstallIn filtering across modules`() {
    // 1. Library with two modules, different scopes
    val libSource =
      SourceFile.kotlin(
        "LibCode.kt",
        """
        package katana.lib
        import katana.*

        @Module
        @InstallIn(SingletonComponent::class)
        class GlobalModule { @Provides fun provideS(): String = "Global" }

        @Module
        @InstallIn(Any::class) // Not SingletonComponent
        class OtherModule { @Provides fun provideI(): Int = 0 }
        """
          .trimIndent(),
      )
    val libComp =
      KotlinCompilation().apply {
        sources = listOf(libSource)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }
    assertEquals(KotlinCompilation.ExitCode.OK, libComp.compile().exitCode)
    val libMeta = libComp.workingDir.walkTopDown().find { it.name == "metadata.json" }!!

    // 2. App module
    val appSource =
      SourceFile.kotlin(
        "AppCode.kt",
        "package katana.app\nimport katana.*\n@KatanaApp @androidx.compose.runtime.Composable fun MyApp() {}",
      )
    val appComp =
      KotlinCompilation().apply {
        sources = listOf(appSource, hiltFakes, composeFakes)
        classpaths = listOf(libComp.classesDir)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.metadata.paths"] = libMeta.absolutePath
        }
      }

    val result = appComp.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode)

    val content =
      appComp.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }!!.readText()

    // Should contain GlobalModule
    assertTrue(content.contains("GlobalModule"), "Component should contain GlobalModule")
    // Should NOT contain OtherModule
    assertTrue(
      !content.contains("OtherModule"),
      "Component should NOT contain OtherModule (wrong @InstallIn)",
    )
  }

  @Test
  fun `test cross-module dependency injection`() {
    // 1. Library provides a dependency
    val libSource =
      SourceFile.kotlin(
        "LibCode.kt",
        """
        package katana.lib
        import katana.*
        @Module class LibModule { @Provides fun provideString(): String = "From Lib" }
        """
          .trimIndent(),
      )
    val libComp =
      KotlinCompilation().apply {
        sources = listOf(libSource)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }
    assertEquals(KotlinCompilation.ExitCode.OK, libComp.compile().exitCode)
    val libMeta = libComp.workingDir.walkTopDown().find { it.name == "metadata.json" }!!

    // 2. App injects that dependency
    val appSource =
      SourceFile.kotlin(
        "AppCode.kt",
        """
        package katana.app
        import katana.*
        import katana.lib.LibModule

        @Inject
        class AppService @Inject constructor(val data: String)

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun MyApp() {}
        """
          .trimIndent(),
      )

    val appComp =
      KotlinCompilation().apply {
        sources = listOf(appSource, hiltFakes, composeFakes)
        classpaths = listOf(libComp.classesDir)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.metadata.paths"] = libMeta.absolutePath
        }
      }

    val result = appComp.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

    val generatedFile =
      appComp.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }!!
    val content = generatedFile.readText()

    // Verify AppService is provided using LibModule's provideString
    assertTrue(
      content.contains(
        "fun provideAppService(extras: androidx.lifecycle.viewmodel.CreationExtras): AppService = AppService(provideString(extras))"
      ),
      "App component failed to resolve cross-module dependency. Content:\n$content",
    )
  }

  @Test
  fun `test error on duplicate module across modules`() {
    val lib1Source =
      SourceFile.kotlin(
        "Lib1.kt",
        """
        package katana.lib1
        import katana.*
        @Module class SharedModule
        """
          .trimIndent(),
      )

    val lib1Compilation =
      KotlinCompilation().apply {
        sources = listOf(lib1Source)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }
    assertEquals(KotlinCompilation.ExitCode.OK, lib1Compilation.compile().exitCode)
    val meta1 = lib1Compilation.workingDir.walkTopDown().find { it.name == "metadata.json" }!!

    // Simulate another module with the same class name (collision)
    val appSource =
      SourceFile.kotlin(
        "App.kt",
        """
        package katana.app
        import katana.*
        @KatanaApp @androidx.compose.runtime.Composable fun MyApp() {}
        @Module class SharedModule 
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val appCompilation =
      KotlinCompilation().apply {
        sources = listOf(appSource, hiltFakes, composeFakes)
        classpaths = listOf(lib1Compilation.classesDir)
        inheritClassPath = true
        jvmTarget = "11"
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.metadata.paths"] = meta1.absolutePath
        }
      }

    val result = appCompilation.compile()
    // KSP errors in KCT sometimes manifest as INTERNAL_ERROR or COMPILATION_ERROR
    assertTrue(
      result.exitCode != KotlinCompilation.ExitCode.OK,
      "Expected compilation failure for naming collision",
    )
    assertTrue(
      result.messages.contains(
        "Naming collision for @Module: 'katana.app.SharedModule' and 'katana.lib1.SharedModule' have the same simple name"
      ),
      "Error message missing naming collision info. Messages: ${result.messages}",
    )
  }
}
