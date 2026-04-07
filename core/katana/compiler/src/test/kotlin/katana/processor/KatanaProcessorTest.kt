package katana.processor

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import com.tschuchort.compiletesting.kspProcessorOptions
import com.tschuchort.compiletesting.kspSourcesDir
import com.tschuchort.compiletesting.useKsp2
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
class KatanaProcessorTest {

  @Test
  fun `test simple component generation`() {
    val moduleSource =
      SourceFile.kotlin(
        "SampleModule.kt",
        """
        package katana.sample
        import katana.*

        @Module
        class SampleModule {
            @Provides
            fun provideString(): String = "Hello"
        }

        @KatanaViewModel
        class SampleViewModel @Inject constructor(val greeting: String) : androidx.lifecycle.ViewModel()

        @Inject
        class SampleService @Inject constructor(val greeting: String)

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun TestApp() {}
        """
          .trimIndent(),
      )

    val hiltFakes =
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

    val composeFakes =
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

    val nav3RuntimeFakes =
      SourceFile.kotlin(
        "Nav3RuntimeFakes.kt",
        """
        package androidx.navigation3.runtime
        interface NavKey
        class SavedStateConfiguration
        class NavBackStack<T>(private val delegate: MutableList<T> = mutableListOf()) {
            val size: Int get() = delegate.size
            fun removeLast() { if (delegate.isNotEmpty()) delegate.removeAt(delegate.lastIndex) }
        }
        interface EntryProviderScope<T : NavKey> { fun <K : T> entry(content: (K) -> Unit) }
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
        fun entryProvider(block: EntryProviderScope<NavKey>.() -> Unit): (NavKey) -> Any = { Any() }
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources = listOf(moduleSource, hiltFakes, composeFakes, nav3RuntimeFakes, nav3UiFakes)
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

    val generatedFile =
      compilation.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }

    assertTrue(generatedFile != null, "KatanaComponent.kt was not generated")
    val content = generatedFile.readText()
    println("Generated KatanaComponent:\n$content")
    assertTrue(content.contains("class KatanaComponent"), "Generated class name mismatch")
    assertTrue(
      content.contains("internal val subcomponents: List<KatanaSubcomponent> = listOf("),
      "Root component should aggregate generated subcomponents",
    )

    // Verify inject implementation delegates through subcomponents with component-aware extras
    assertTrue(
      content.contains("override fun <T : Any> inject(clazz: KClass<T>): T"),
      "inject method missing",
    )
    assertTrue(
      content.contains("owner.provide(key, componentExtras(CreationExtras.Empty)) as T"),
      "inject should delegate through component-aware extras",
    )

    // Verify KatanaApp wrapper
    assertTrue(
      content.contains(
        "fun rememberKatanaComponent(): KatanaComponent = remember { KatanaComponent() }"
      ),
      "rememberKatanaComponent helper missing",
    )
    assertTrue(
      content.contains(
        "fun Katana_TestApp(component: KatanaComponent = rememberKatanaComponent(), vararg initialBackStack: NavKey)"
      ),
      "KatanaApp wrapper signature missing",
    )
    assertTrue(
      content.contains("val config = remember { getKatanaSavedStateConfiguration(component) }"),
      "KatanaApp wrapper missing saved state configuration",
    )
    assertTrue(
      content.contains("val backStack = rememberNavBackStack(config, *initialBackStack)"),
      "KatanaApp wrapper missing nav back stack setup",
    )
    assertTrue(content.contains("NavDisplay("), "KatanaApp wrapper missing NavDisplay")
    assertTrue(
      content.contains("entryProvider = entryProvider { getKatanaEntryProvider(component) }"),
      "KatanaApp wrapper missing entryProvider wiring",
    )
  }

  @Test
  fun `test katana app content lambda signature generation`() {
    val moduleSource =
      SourceFile.kotlin(
        "AppWithContent.kt",
        """
        package katana.sample
        import katana.*

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun TestApp(content: @androidx.compose.runtime.Composable () -> Unit) {
            content()
        }
        """
          .trimIndent(),
      )

    val hiltFakes =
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

    val composeFakes =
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

    val nav3RuntimeFakes =
      SourceFile.kotlin(
        "Nav3RuntimeFakes.kt",
        """
        package androidx.navigation3.runtime
        interface NavKey
        class SavedStateConfiguration
        class NavBackStack<T>(private val delegate: MutableList<T> = mutableListOf()) {
            val size: Int get() = delegate.size
            fun removeLast() { if (delegate.isNotEmpty()) delegate.removeAt(delegate.lastIndex) }
        }
        interface EntryProviderScope<T : NavKey> { fun <K : T> entry(content: (K) -> Unit) }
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
        fun entryProvider(block: EntryProviderScope<NavKey>.() -> Unit): (NavKey) -> Any = { Any() }
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources = listOf(moduleSource, hiltFakes, composeFakes, nav3RuntimeFakes, nav3UiFakes)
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

    val generatedFile =
      compilation.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }

    assertTrue(generatedFile != null, "KatanaComponent.kt was not generated")
    val content = generatedFile.readText()
    assertTrue(
      content.contains("katana.sample.TestApp {"),
      "KatanaApp content-lambda wrapper call missing",
    )
    assertTrue(
      content.contains("NavDisplay("),
      "KatanaApp content-lambda wrapper missing NavDisplay",
    )
  }

  @Test
  fun `test qualifier-aware provider key generation`() {
    val source =
      SourceFile.kotlin(
        "QualifierAware.kt",
        """
        package katana.sample
        import katana.*

        @Module
        object ContextModule {
          @Provides
          @ApplicationContext
          fun appCtx(activity: android.app.Activity): android.content.Context = activity.applicationContext

          @Provides
          @ActivityContext
          fun activityCtx(activity: android.app.Activity): android.content.Context = activity
        }

        @Inject
        class UsesAppContext @Inject constructor(@ApplicationContext val context: android.content.Context)

        @KatanaAndroidEntryPoint
        class FakeActivity {
          @Inject @ApplicationContext lateinit var appContext: android.content.Context
        }

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun TestApp() {}
        """
          .trimIndent(),
      )

    val androidContextFake =
      SourceFile.kotlin(
        "AndroidContextFake.kt",
        """
        package android.content
        open class Context
        """
          .trimIndent(),
      )

    val androidActivityFake =
      SourceFile.kotlin(
        "AndroidActivityFake.kt",
        """
        package android.app
        open class Activity : android.content.Context() {
          val applicationContext: android.content.Context = android.content.Context()
        }
        """
          .trimIndent(),
      )

    val hiltFakes =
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

    val composeFakes =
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

    val nav3RuntimeFakes =
      SourceFile.kotlin(
        "Nav3RuntimeFakes.kt",
        """
        package androidx.navigation3.runtime
        interface NavKey
        class SavedStateConfiguration
        class NavBackStack<T>(private val delegate: MutableList<T> = mutableListOf()) {
            val size: Int get() = delegate.size
            fun removeLast() { if (delegate.isNotEmpty()) delegate.removeAt(delegate.lastIndex) }
        }
        interface EntryProviderScope<T : NavKey> { fun <K : T> entry(content: (K) -> Unit) }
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
        fun entryProvider(block: EntryProviderScope<NavKey>.() -> Unit): (NavKey) -> Any = { Any() }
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
            nav3RuntimeFakes,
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
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode)

    val generatedSubcomponent =
      compilation.kspSourcesDir.walkTopDown().find {
        it.name.startsWith("KatanaSubcomponent_") && it.extension == "kt"
      }
    assertTrue(generatedSubcomponent != null, "Katana subcomponent was not generated")
    val content = generatedSubcomponent.readText()

    assertTrue(
      content.contains("\"android.content.Context|katana.ApplicationContext\""),
      "Expected qualifier-aware application context key in provider map",
    )
    assertTrue(
      content.contains("\"android.content.Context|katana.ActivityContext\""),
      "Expected qualifier-aware activity context key in provider map",
    )
  }

  @Test
  fun `test subcomponent hash includes feature package`() {
    val firstFeatureSource =
      SourceFile.kotlin(
        "FirstFeature.kt",
        """
        package katana.alpha
        import katana.*

        @Inject
        class AlphaService @Inject constructor()
        """
          .trimIndent(),
      )

    val secondFeatureSource =
      SourceFile.kotlin(
        "SecondFeature.kt",
        """
        package katana.beta
        import katana.*

        @Inject
        class BetaService @Inject constructor()
        """
          .trimIndent(),
      )

    val firstCompilation =
      KotlinCompilation().apply {
        sources = listOf(firstFeatureSource)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.module.id"] = "shared-module-id"
        }
      }

    val secondCompilation =
      KotlinCompilation().apply {
        sources = listOf(secondFeatureSource)
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.module.id"] = "shared-module-id"
        }
      }

    val firstResult = firstCompilation.compile()
    val secondResult = secondCompilation.compile()

    assertEquals(KotlinCompilation.ExitCode.OK, firstResult.exitCode, firstResult.messages)
    assertEquals(KotlinCompilation.ExitCode.OK, secondResult.exitCode, secondResult.messages)

    val firstSubcomponent =
      firstCompilation.kspSourcesDir.walkTopDown().find {
        it.name.startsWith("KatanaSubcomponent_") && it.extension == "kt"
      }
    val secondSubcomponent =
      secondCompilation.kspSourcesDir.walkTopDown().find {
        it.name.startsWith("KatanaSubcomponent_") && it.extension == "kt"
      }

    assertTrue(firstSubcomponent != null, "First feature subcomponent was not generated")
    assertTrue(secondSubcomponent != null, "Second feature subcomponent was not generated")
    assertNotEquals(
      firstSubcomponent.name,
      secondSubcomponent.name,
      "Expected different generated subcomponent names when feature package differs",
    )
  }

  @Test
  fun `test fail fast when feature package cannot be inferred`() {
    val rootPackageSource =
      SourceFile.kotlin(
        "RootPackageFeature.kt",
        """
        import katana.*

        @Inject
        class RootService @Inject constructor()
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(rootPackageSource)
        inheritClassPath = true
        jvmTarget = "11"
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.module.id"] = "root-feature-module"
        }
      }

    val result = compilation.compile()
    assertTrue(
      result.exitCode != KotlinCompilation.ExitCode.OK,
      "Expected compilation failure when feature source package is missing",
    )

    val output = outputStream.toString()
    assertTrue(
      output.contains("Unable to infer feature source package"),
      "Expected missing feature package error. Actual output: $output",
    )
  }

  @Test
  fun `test missing dependency validation error`() {
    val brokenSource =
      SourceFile.kotlin(
        "BrokenViewModel.kt",
        """
        package katana.sample
        import katana.*

        @KatanaViewModel
        class BrokenViewModel @Inject constructor(val missing: MissingDependency) : androidx.lifecycle.ViewModel()

        class MissingDependency
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(brokenSource)
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertTrue(
      result.exitCode != KotlinCompilation.ExitCode.OK,
      "Expected missing dependency compilation failure, got ${result.exitCode}",
    )

    val output = outputStream.toString()
    assertTrue(
      output.contains("[Katana] Dependency injection error!"),
      "Error message missing custom Katana header. Actual output: $output",
    )
    assertTrue(
      output.contains("Type 'MissingDependency' is required") ||
        output.contains("Type 'katana.sample.MissingDependency' is required"),
      "Error message missing missing type information. Actual output: $output",
    )
  }
}
