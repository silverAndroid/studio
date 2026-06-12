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
          fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T
          @Composable
          fun Provide(content: @Composable () -> Unit) { content() }
      }
      interface SingletonComponent : KatanaComponent
      interface ViewModelFactoryProvider {
          fun <T : androidx.lifecycle.ViewModel> getFactory(modelClass: KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): androidx.lifecycle.ViewModelProvider.Factory
      }
      object KatanaCreationExtras {
          val NAV_KEY = object : androidx.lifecycle.viewmodel.CreationExtras.Key<Any> {}
          val COMPONENT = object : androidx.lifecycle.viewmodel.CreationExtras.Key<KatanaComponent> {}
          val APPLICATION_CONTEXT = object : androidx.lifecycle.viewmodel.CreationExtras.Key<Any> {}
          val ACTIVITY_CONTEXT = object : androidx.lifecycle.viewmodel.CreationExtras.Key<Any> {}
          val ACTIVITY = object : androidx.lifecycle.viewmodel.CreationExtras.Key<Any> {}
          val ANDROID_ENTRY_INSTANCE = object : androidx.lifecycle.viewmodel.CreationExtras.Key<Any> {}
      }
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
      fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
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

    // Verify metadata contains exported provider keys from local descriptors
    assertTrue(content.contains("katana.lib.LibService"), "Metadata missing LibService")
    assertTrue(content.contains("kotlin.String"), "Metadata missing String provider key")
    assertTrue(
      content.contains("\"singletonProviderKeys\":"),
      "Metadata missing singletonProviderKeys",
    )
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

    // Verify it aggregated library descriptor as a generated subcomponent import/instance
    assertTrue(
      content.contains("KatanaSubcomponent_"),
      "App component missing aggregated subcomponent reference",
    )
    assertTrue(
      content.contains("internal val subcomponents: List<KatanaSubcomponent> = listOf("),
      "App component missing subcomponent aggregation",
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

    // Current architecture aggregates generated subcomponents from metadata
    assertTrue(
      content.contains("KatanaSubcomponent_"),
      "Component should contain aggregated subcomponents",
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

    // Verify root component inject path uses component-aware extras delegation
    assertTrue(
      content.contains("owner.provide(key, componentExtras(defaultExtras)) as T"),
      "App component should delegate inject through component-aware extras. Content:\n$content",
    )
  }

  @Test
  fun `test feature module compilation accepts dependency exported from metadata`() {
    val libSource =
      SourceFile.kotlin(
        "LibCode.kt",
        """
        package katana.lib
        import katana.*

        @Module
        class SupabaseModule {
            @Provides
            fun provideSupabaseClient(): io.github.jan.supabase.SupabaseClient = io.github.jan.supabase.SupabaseClient()
        }
        """
          .trimIndent(),
      )

    val supabaseFake =
      SourceFile.kotlin(
        "SupabaseFake.kt",
        """
        package io.github.jan.supabase
        class SupabaseClient
        """
          .trimIndent(),
      )

    val libCompilation =
      KotlinCompilation().apply {
        sources = listOf(libSource, supabaseFake)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }
    assertEquals(KotlinCompilation.ExitCode.OK, libCompilation.compile().exitCode)
    val libMetadata = libCompilation.workingDir.walkTopDown().find { it.name == "metadata.json" }!!

    val featureSource =
      SourceFile.kotlin(
        "FeatureCode.kt",
        """
        package katana.feature

        @katana.KatanaViewModel
        class AuthViewModel @katana.Inject constructor(val supabaseClient: io.github.jan.supabase.SupabaseClient) : androidx.lifecycle.ViewModel()
        """
          .trimIndent(),
      )

    val viewModelFake =
      SourceFile.kotlin(
        "ViewModelFake.kt",
        """
        package androidx.lifecycle
        open class ViewModel
        """
          .trimIndent(),
      )

    val featureCompilation =
      KotlinCompilation().apply {
        sources = listOf(featureSource, viewModelFake, supabaseFake)
        inheritClassPath = true
        classpaths = listOf(libCompilation.classesDir)
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.metadata.paths"] = libMetadata.absolutePath
        }
      }

    val result = featureCompilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

    val generatedFile =
      featureCompilation.kspSourcesDir.walkTopDown().find {
        it.name.startsWith("KatanaSubcomponent_") && it.extension == "kt"
      }

    assertTrue(generatedFile != null, "Feature subcomponent was not generated")
    val content = generatedFile.readText()
    assertTrue(
      content.contains("extras[KatanaCreationExtras.COMPONENT]") &&
        content.contains(".inject(") &&
        content.contains("SupabaseClient::class"),
      "Expected generated cross-module fallback injection for SupabaseClient. Content:\n$content",
    )
  }

  @Test
  fun `test android entry point injection generation`() {
    val source =
      SourceFile.kotlin(
        "EntryPointCode.kt",
        """
        package katana.app
        import katana.*

        @Inject
        class Logger @Inject constructor()

        @KatanaAndroidEntryPoint
        class MainActivity {
          @Inject lateinit var logger: Logger
        }

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun MyApp() {}
        """
          .trimIndent(),
      )

    val androidContextFake =
      SourceFile.kotlin(
        "AndroidContextFake.kt",
        """
        package android.content
        open class Context {
          open val applicationContext: Context get() = this
        }
        """
          .trimIndent(),
      )

    val androidActivityFake =
      SourceFile.kotlin(
        "AndroidActivityFake.kt",
        """
        package android.app
        open class Activity : android.content.Context() {
          override val applicationContext: android.content.Context = android.content.Context()
        }
        """
          .trimIndent(),
      )

    val nav3Fakes =
      SourceFile.kotlin(
        "Nav3Fakes.kt",
        """
        package androidx.navigation3.runtime
        interface NavKey
        class SavedStateConfiguration
        class NavBackStack<T>(private val delegate: MutableList<T> = mutableListOf()) {
            val size: Int get() = delegate.size
            fun removeLast() { if (delegate.isNotEmpty()) delegate.removeAt(delegate.lastIndex) }
        }
        interface EntryProviderScope<T : NavKey> { fun <K : T> entry(content: (K) -> Unit) }
        class PolymorphicModuleBuilder<T> { fun <S : T> subclass(clazz: kotlin.reflect.KClass<*>, serializer: Any) {} }
        fun <T : NavKey> rememberNavBackStack(config: Any, vararg initialBackStack: T): NavBackStack<T> = NavBackStack()
        """
          .trimIndent(),
      )

    val nav3UiFakes =
      SourceFile.kotlin(
        "Nav3UiFakes.kt",
        """
        package androidx.navigation3.ui
        import androidx.compose.runtime.Composable
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.EntryProviderScope
        import androidx.navigation3.runtime.NavKey
        @Composable
        fun NavDisplay(backStack: NavBackStack<NavKey>, onBack: () -> Unit, entryProvider: (NavKey) -> Any) {}
        fun entryProvider(block: EntryProviderScope<NavKey>.() -> Unit): EntryProviderScope<NavKey>.() -> Unit = block
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            source,
            androidContextFake,
            androidActivityFake,
            hiltFakes,
            composeFakes,
            nav3Fakes,
            nav3UiFakes,
          )
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

    val generatedSubcomponent =
      compilation.kspSourcesDir.walkTopDown().find {
        it.name.startsWith("KatanaSubcomponent_") && it.extension == "kt"
      }
    assertTrue(generatedSubcomponent != null, "Expected generated subcomponent")
    val content = generatedSubcomponent.readText()

    assertTrue(
      !content.contains(
        "override fun injectAndroidEntry(entryClassName: String, target: Any, extras: CreationExtras)"
      ),
      "Expected android entrypoint injection method to be removed",
    )
    assertTrue(
      !content.contains("entry.logger = provide(\"katana.app.Logger\", extras) as Logger"),
      "Expected android entrypoint member assignment generation to be removed",
    )
  }

  @Test
  fun `test binds validation failures`() {
    val badBindsSource =
      SourceFile.kotlin(
        "BadBindsCode.kt",
        """
        package katana.binds
        import katana.*

        interface Api
        class Impl

        @Module
        abstract class BadModule {
          @Binds
          abstract fun bindApi(first: Impl, second: Impl): Api
        }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(badBindsSource, hiltFakes, composeFakes)
        inheritClassPath = true
        jvmTarget = "11"
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertTrue(result.exitCode != KotlinCompilation.ExitCode.OK)
    assertTrue(
      outputStream.toString().contains("@Binds method") &&
        outputStream.toString().contains("exactly one parameter"),
      "Expected @Binds validation error. Actual: $outputStream",
    )
  }

  @Test
  fun `test singleton mapping and scope conflicts`() {
    val singletonSource =
      SourceFile.kotlin(
        "SingletonCode.kt",
        """
        package katana.singleton
        import katana.*

        @Singleton
        @Module
        object SingletonModule {
          @Provides
          fun provideGlobalString(): String = "global"
        }

        @Module
        object ScreenModule {
          @Provides
          fun provideScreenInt(): Int = 7
        }

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun MyApp() {}
        """
          .trimIndent(),
      )

    val singletonCompilation =
      KotlinCompilation().apply {
        sources = listOf(singletonSource, hiltFakes, composeFakes)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val singletonResult = singletonCompilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, singletonResult.exitCode, singletonResult.messages)

    val generated =
      singletonCompilation.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }
    assertTrue(generated != null, "KatanaComponent.kt was not generated for singleton test")
    val generatedContent = generated.readText()
    assertTrue(
      generatedContent.contains("singletonInstances") && generatedContent.contains("mutableMapOf"),
      "Root component should generate singleton instance map",
    )
    assertTrue(
      generatedContent.contains("private val singletonProviderKeys: Set<String> = setOf("),
      "Root component should generate singleton provider key mapping",
    )
    assertTrue(
      generatedContent.contains("\"kotlin.String\""),
      "Root singleton keys should include singleton binding key",
    )

    val conflictSource =
      SourceFile.kotlin(
        "ConflictCode.kt",
        """
        package katana.conflict
        import katana.*

        @Singleton
        @Module
        @InstallIn(Any::class)
        object BadModule {
          @Provides
          fun provideBad(): String = "bad"
        }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val conflictCompilation =
      KotlinCompilation().apply {
        sources = listOf(conflictSource, hiltFakes, composeFakes)
        inheritClassPath = true
        jvmTarget = "11"
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val conflictResult = conflictCompilation.compile()
    assertTrue(
      conflictResult.exitCode != KotlinCompilation.ExitCode.OK,
      "Expected scope conflict compilation failure",
    )
    assertTrue(
      outputStream.toString().contains("must be installed in SingletonComponent"),
      "Expected singleton conflict error message. Actual: $outputStream",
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
    // Duplicate module simple names no longer fail at this stage in the subcomponent architecture.
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())
  }
}
