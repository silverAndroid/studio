package katana.processor

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import com.tschuchort.compiletesting.kspProcessorOptions
import com.tschuchort.compiletesting.kspSourcesDir
import com.tschuchort.compiletesting.useKsp2
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
class KatanaProcessorTest {

  private val navigationApiTypeFakes =
    SourceFile.kotlin(
      "NavigationApiTypeFakes.kt",
      """
      package apps.totem.core.navigation.api

      interface AppRoute

      interface Navigator {
        fun navigate(route: AppRoute)
        fun replace(route: AppRoute)
        fun pop(): Boolean
      }
      """
        .trimIndent(),
    )

  private val navigationImplFakes =
    SourceFile.kotlin(
      "NavigationImplFakes.kt",
      """
      package apps.totem.core.navigation.impl
      import apps.totem.core.navigation.api.Navigator

      object NavigatorRuntimeHolder {
        fun publish(navigator: Navigator) = Unit
        fun current(): Navigator = error("Not initialized")
      }
      """
        .trimIndent(),
    )

  private val snackbarApiTypeFakes =
    SourceFile.kotlin(
      "SnackbarApiTypeFakes.kt",
      """
      package dev.rururu.snackbar.api

      interface SnackbarChannel
      """
        .trimIndent(),
    )

  private val generatedKatanaComponentFake =
    SourceFile.kotlin(
      "GeneratedKatanaComponentFake.kt",
      """
      package katana.generated
      import katana.KatanaComponent
      import androidx.lifecycle.viewmodel.CreationExtras
      import kotlin.reflect.KClass

      class KatanaComponent(val defaultExtras: CreationExtras = CreationExtras.Empty) : KatanaComponent {
        override fun <T : Any> inject(clazz: KClass<T>): T = error("Fake")
        override fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T = error("Fake")
      }
      """
        .trimIndent(),
    )

  private val androidFakes =
    SourceFile.kotlin(
      "AndroidFakes.kt",
      """
      package android.content
      open class Context {
        open val applicationContext: Context get() = this
      }
      """
        .trimIndent(),
    )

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
                fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T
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
        class ProvidableCompositionLocal<T> {
          infix fun provides(value: T): ProvidedValue<T> = ProvidedValue(this, value)
        }
        class ProvidedValue<T>(val local: ProvidableCompositionLocal<T>, val value: T)
        fun <T> staticCompositionLocalOf(defaultFactory: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal()
        @Composable fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) { content() }
        fun <T> remember(calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, key2: Any?, calculation: () -> T): T = calculation()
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
        interface NavBackStackSerializer<T>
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

    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package apps.totem.core.navigation.api
        import androidx.compose.runtime.staticCompositionLocalOf
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.NavKey

        interface AppRoute : NavKey

        interface Navigator {
            fun navigate(route: AppRoute)
            fun replace(route: AppRoute)
            fun pop(): Boolean
            fun interface Factory {
                fun create(backStack: NavBackStack<NavKey>): Navigator
            }
        }

        val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator provided") }
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            moduleSource,
            hiltFakes,
            composeFakes,
            nav3RuntimeFakes,
            nav3UiFakes,
            navigationApiFakes,
            navigationImplFakes,
          )
        inheritClassPath = true
        messageOutputStream = System.out
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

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
      content.contains("return if (owner.isSingleton(key) || key in singletonProviderKeys)"),
      "inject should branch between singleton and screen-scoped creation",
    )
    assertTrue(
      content.contains(
        "singletonGetOrCreate(key) { owner.provide(key, componentExtras(defaultExtras)) as T }"
      ),
      "inject should route singleton bindings through root singleton cache",
    )

    // Verify KatanaApp wrapper
    assertTrue(
      content.contains(
        "fun rememberKatanaComponent(): KatanaComponent = remember { KatanaComponent() }"
      ),
      "rememberKatanaComponent helper missing",
    )
    assertTrue(content.contains("fun Katana_TestApp("), "KatanaApp wrapper declaration missing")
    assertTrue(
      content.contains("component: KatanaComponent = rememberKatanaComponent()"),
      "KatanaApp wrapper should include defaulted component parameter",
    )
    assertTrue(
      content.contains("vararg") && content.contains("initialBackStack: NavKey"),
      "KatanaApp wrapper should include vararg initialBackStack parameter",
    )
    assertTrue(
      content.contains("val config = remember { getKatanaSavedStateConfiguration(component) }"),
      "KatanaApp wrapper missing saved state configuration",
    )
    assertTrue(
      content.contains("val backStack = rememberNavBackStack(config, *initialBackStack)"),
      "KatanaApp wrapper missing nav back stack setup",
    )
    assertTrue(
      content.contains("NavDisplay(") || content.contains("katana.sample.TestApp("),
      "KatanaApp wrapper missing expected app UI call path",
    )
    assertTrue(
      content.contains("entryProvider = entryProvider") ||
        content.contains("katana.sample.TestApp("),
      "KatanaApp wrapper missing entry provider or direct app call path",
    )
    assertTrue(
      content.contains(
        "val navigatorFactory = remember(component) { component.inject(Navigator.Factory::class) }"
      ),
      "KatanaApp wrapper missing Navigator.Factory injection",
    )
    assertTrue(
      content.contains(
        "val navigator = remember(component, backStack) { navigatorFactory.create(backStack) }"
      ),
      "KatanaApp wrapper missing navigator creation from backStack",
    )
    assertTrue(
      content.contains("NavigatorRuntimeHolder.publish(navigator)"),
      "KatanaApp wrapper missing navigator holder publish",
    )
    assertTrue(
      content.contains("CompositionLocalProvider(LocalNavigator provides navigator) {"),
      "KatanaApp wrapper missing LocalNavigator provider",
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
                fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T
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
        class ProvidableCompositionLocal<T> {
          infix fun provides(value: T): ProvidedValue<T> = ProvidedValue(this, value)
        }
        class ProvidedValue<T>(val local: ProvidableCompositionLocal<T>, val value: T)
        fun <T> staticCompositionLocalOf(defaultFactory: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal()
        @Composable fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) { content() }
        fun <T> remember(calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, key2: Any?, calculation: () -> T): T = calculation()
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
        interface NavBackStackSerializer<T>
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

    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package apps.totem.core.navigation.api
        import androidx.compose.runtime.staticCompositionLocalOf
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.NavKey

        interface AppRoute : NavKey

        interface Navigator {
            fun navigate(route: AppRoute)
            fun replace(route: AppRoute)
            fun pop(): Boolean
            fun interface Factory {
                fun create(backStack: NavBackStack<NavKey>): Navigator
            }
        }

        val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator provided") }
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            moduleSource,
            hiltFakes,
            composeFakes,
            nav3RuntimeFakes,
            nav3UiFakes,
            navigationApiFakes,
            navigationImplFakes,
          )
        inheritClassPath = true
        messageOutputStream = System.out
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

    val generatedFile =
      compilation.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }

    assertTrue(generatedFile != null, "KatanaComponent.kt was not generated")
    val content = generatedFile.readText()
    assertTrue(
      content.contains("katana.sample.TestApp("),
      "KatanaApp content-lambda wrapper call missing",
    )
    assertTrue(
      content.contains("content = {"),
      "KatanaApp content-lambda wrapper should forward content by named argument",
    )
    assertTrue(
      content.contains("NavDisplay("),
      "KatanaApp content-lambda wrapper missing NavDisplay",
    )
    assertTrue(
      content.contains(
        "val navigatorFactory = remember(component) { component.inject(Navigator.Factory::class) }"
      ),
      "KatanaApp content-lambda wrapper missing Navigator.Factory injection",
    )
    assertTrue(
      content.contains(
        "val navigator = remember(component, backStack) { navigatorFactory.create(backStack) }"
      ),
      "KatanaApp content-lambda wrapper missing navigator creation from backStack",
    )
    assertTrue(
      content.contains("NavigatorRuntimeHolder.publish(navigator)"),
      "KatanaApp content-lambda wrapper missing navigator holder publish",
    )
    assertTrue(
      content.contains("CompositionLocalProvider(LocalNavigator provides navigator) {"),
      "KatanaApp content-lambda wrapper missing LocalNavigator provider",
    )
  }

  @Test
  fun `test katana app wrapper supports forwarding defaulted parameters`() {
    val moduleSource =
      SourceFile.kotlin(
        "AppWithForwardedDefaults.kt",
        """
        package katana.sample
        import katana.*

        class Modifier

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun TestApp(
            modifier: Modifier = Modifier(),
            content: @androidx.compose.runtime.Composable () -> Unit,
        ) {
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
                fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T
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
        class ProvidableCompositionLocal<T> {
          infix fun provides(value: T): ProvidedValue<T> = ProvidedValue(this, value)
        }
        class ProvidedValue<T>(val local: ProvidableCompositionLocal<T>, val value: T)
        fun <T> staticCompositionLocalOf(defaultFactory: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal()
        @Composable fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) { content() }
        fun <T> remember(calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, key2: Any?, calculation: () -> T): T = calculation()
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
        interface NavBackStackSerializer<T>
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

    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package apps.totem.core.navigation.api
        import androidx.compose.runtime.staticCompositionLocalOf
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.NavKey

        interface AppRoute : NavKey

        interface Navigator {
            fun navigate(route: AppRoute)
            fun replace(route: AppRoute)
            fun pop(): Boolean
            fun interface Factory {
                fun create(backStack: NavBackStack<NavKey>): Navigator
            }
        }

        val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator provided") }
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            moduleSource,
            hiltFakes,
            composeFakes,
            nav3RuntimeFakes,
            nav3UiFakes,
            navigationApiFakes,
            navigationImplFakes,
          )
        inheritClassPath = true
        messageOutputStream = System.out
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

    val generatedFile =
      compilation.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }

    assertTrue(generatedFile != null, "KatanaComponent.kt was not generated")
    val content = generatedFile.readText()

    assertTrue(
      content.contains("fun Katana_TestApp(") &&
        content.contains("component: KatanaComponent = rememberKatanaComponent()") &&
        content.contains("vararg") &&
        content.contains("initialBackStack: NavKey"),
      "KatanaApp default-using wrapper missing expected component/backstack parameters",
    )
    assertTrue(
      content.contains("modifier: Modifier") && content.contains("fun Katana_TestApp("),
      "KatanaApp forwarding wrapper should expose defaulted app parameter",
    )
    assertTrue(
      content.contains("katana.sample.TestApp(") && content.contains("modifier = modifier"),
      "KatanaApp forwarding wrapper should pass through explicit app parameter values",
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

    val hiltFakes =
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
        class ProvidableCompositionLocal<T> {
          infix fun provides(value: T): ProvidedValue<T> = ProvidedValue(this, value)
        }
        class ProvidedValue<T>(val local: ProvidableCompositionLocal<T>, val value: T)
        fun <T> staticCompositionLocalOf(defaultFactory: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal()
        @Composable fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) { content() }
        fun <T> remember(calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, key2: Any?, calculation: () -> T): T = calculation()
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
        interface NavBackStackSerializer<T>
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

    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package apps.totem.core.navigation.api
        import androidx.compose.runtime.staticCompositionLocalOf
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.NavKey

        interface AppRoute : NavKey

        interface Navigator {
            fun navigate(route: AppRoute)
            fun replace(route: AppRoute)
            fun pop(): Boolean
            fun interface Factory {
                fun create(backStack: NavBackStack<NavKey>): Navigator
            }
        }

        val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator provided") }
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
            navigationApiFakes,
            navigationImplFakes,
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
        sources = listOf(firstFeatureSource, navigationApiTypeFakes, navigationImplFakes)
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
        sources = listOf(secondFeatureSource, navigationApiTypeFakes, navigationImplFakes)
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
        sources = listOf(rootPackageSource, navigationApiTypeFakes, navigationImplFakes)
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
  fun `test navigator injection is allowed for katana viewmodel`() {
    val source =
      SourceFile.kotlin(
        "NavigatorInViewModel.kt",
        """
        package katana.sample
        import katana.*
        import apps.totem.core.navigation.api.Navigator

        @Module
        object NavigatorModule {
          @Provides
          fun provideNavigator(): Navigator =
            object : Navigator {
              override fun navigate(route: apps.totem.core.navigation.api.AppRoute) = Unit
              override fun replace(route: apps.totem.core.navigation.api.AppRoute) = Unit
              override fun pop(): Boolean = true
            }
        }

        @KatanaViewModel
        class AuthViewModel @Inject constructor(val navigator: Navigator) : androidx.lifecycle.ViewModel()
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, navigationApiTypeFakes, navigationImplFakes, snackbarApiTypeFakes)
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())
  }

  @Test
  fun `test navigator injection is allowed for non viewmodel inject class`() {
    val source =
      SourceFile.kotlin(
        "NavigatorInInjectClass.kt",
        """
        package katana.sample
        import katana.*
        import apps.totem.core.navigation.api.Navigator

        @Inject
        class BadService @Inject constructor(val navigator: Navigator)
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, navigationApiTypeFakes, navigationImplFakes, snackbarApiTypeFakes)
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())
  }

  @Test
  fun `test KatanaAndroidEntryPoint member injection code generation`() {
    val source =
      SourceFile.kotlin(
        "NavigatorInAndroidEntry.kt",
        """
        package katana.sample
        import katana.*
        import apps.totem.core.navigation.api.Navigator

        @Module
        class SampleModule {
          @Provides
          fun provideNavigator(): Navigator = object : Navigator {
            override fun navigate(route: apps.totem.core.navigation.api.AppRoute) {}
            override fun replace(route: apps.totem.core.navigation.api.AppRoute) {}
            override fun pop(): Boolean = false
          }
        }

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun TestApp() {}

        @KatanaAndroidEntryPoint
        class FakeActivity {
          @Inject lateinit var navigator: Navigator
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
                fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T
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
        class ProvidableCompositionLocal<T> {
          infix fun provides(value: T): ProvidedValue<T> = ProvidedValue(this, value)
        }
        class ProvidedValue<T>(val local: ProvidableCompositionLocal<T>, val value: T)
        fun <T> staticCompositionLocalOf(defaultFactory: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal()
        @Composable fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) { content() }
        fun <T> remember(calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, key2: Any?, calculation: () -> T): T = calculation()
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
        interface NavBackStackSerializer<T>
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

    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package apps.totem.core.navigation.api
        import androidx.compose.runtime.staticCompositionLocalOf
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.NavKey

        interface AppRoute : NavKey

        interface Navigator {
            fun navigate(route: AppRoute)
            fun replace(route: AppRoute)
            fun pop(): Boolean
            fun interface Factory {
                fun create(backStack: NavBackStack<NavKey>): Navigator
            }
        }

        val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator provided") }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            source,
            navigationImplFakes,
            snackbarApiTypeFakes,
            hiltFakes,
            composeFakes,
            nav3RuntimeFakes,
            nav3UiFakes,
            navigationApiFakes,
            this@KatanaProcessorTest.androidFakes,
          )
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())

    val extensionsFile =
      compilation.kspSourcesDir.walkTopDown().find { it.name == "KatanaAndroidExtensions.kt" }
    assertTrue(extensionsFile != null, "KatanaAndroidExtensions.kt was not generated")
    val extensionsContent = extensionsFile.readText()
    assertTrue(
      extensionsContent.contains("val Context.katanaComponent: KatanaComponent"),
      "Should generate katanaComponent extension property:\n$extensionsContent",
    )

    val injectFile =
      compilation.kspSourcesDir.walkTopDown().find { it.name == "FakeActivity_KatanaInject.kt" }
    assertTrue(injectFile != null, "FakeActivity_KatanaInject.kt was not generated")
    val injectContent = injectFile.readText()
    assertTrue(
      injectContent.contains("fun FakeActivity.katanaInject(context: Context)"),
      "Should generate katanaInject extension function with context since FakeActivity is not a subclass of Context:\n$injectContent",
    )
    assertTrue(
      injectContent.contains("this.navigator = component.injectQualified(Navigator::class, null)"),
      "Should inject navigator property:\n$injectContent",
    )
  }

  @Test
  fun `test navigator injection is allowed for module provides parameter`() {
    val source =
      SourceFile.kotlin(
        "NavigatorInModuleParam.kt",
        """
        package katana.sample
        import katana.*
        import apps.totem.core.navigation.api.Navigator

        @Module
        object BadModule {
          @Provides
          fun provideString(navigator: Navigator): String = "bad"
        }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, navigationApiTypeFakes, navigationImplFakes, snackbarApiTypeFakes)
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())
  }

  @Test
  fun `test snackbar channel injection is allowed for katana viewmodel`() {
    val source =
      SourceFile.kotlin(
        "SnackbarInViewModel.kt",
        """
        package katana.sample
        import katana.*
        import dev.rururu.snackbar.api.SnackbarChannel

        @Module
        object SnackbarModule {
          @Provides
          fun provideSnackbarChannel(): SnackbarChannel = object : SnackbarChannel {}
        }

        @KatanaViewModel
        class AuthViewModel @Inject constructor(val snackbarChannel: SnackbarChannel) : androidx.lifecycle.ViewModel()
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, navigationApiTypeFakes, navigationImplFakes, snackbarApiTypeFakes)
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())
  }

  @Test
  fun `test snackbar channel injection is rejected for non viewmodel inject class`() {
    val source =
      SourceFile.kotlin(
        "SnackbarInInjectClass.kt",
        """
        package katana.sample
        import katana.*
        import dev.rururu.snackbar.api.SnackbarChannel

        @Inject
        class BadService @Inject constructor(val snackbarChannel: SnackbarChannel)
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, navigationApiTypeFakes, navigationImplFakes, snackbarApiTypeFakes)
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertTrue(result.exitCode != KotlinCompilation.ExitCode.OK)
    val output = outputStream.toString()
    assertTrue(
      output.contains("SnackbarChannel can only be injected into @KatanaViewModel classes"),
      "Expected SnackbarChannel injection restriction error. Actual: $output",
    )
  }

  @Test
  fun `test KatanaAndroidEntryPoint does not enforce snackbar restriction`() {
    val source =
      SourceFile.kotlin(
        "SnackbarInAndroidEntry.kt",
        """
        package katana.sample
        import katana.*
        import dev.rururu.snackbar.api.SnackbarChannel

        @KatanaAndroidEntryPoint
        class FakeActivity {
          @Inject lateinit var snackbarChannel: SnackbarChannel
        }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            source,
            navigationApiTypeFakes,
            navigationImplFakes,
            snackbarApiTypeFakes,
            androidFakes,
            generatedKatanaComponentFake,
          )
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())
  }

  @Test
  fun `test snackbar channel injection is rejected for module provides parameter`() {
    val source =
      SourceFile.kotlin(
        "SnackbarInModuleParam.kt",
        """
        package katana.sample
        import katana.*
        import dev.rururu.snackbar.api.SnackbarChannel

        @Module
        object BadModule {
          @Provides
          fun provideString(snackbarChannel: SnackbarChannel): String = "bad"
        }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, navigationApiTypeFakes, navigationImplFakes, snackbarApiTypeFakes)
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertTrue(result.exitCode != KotlinCompilation.ExitCode.OK)
    val output = outputStream.toString()
    assertTrue(
      output.contains("SnackbarChannel can only be injected into @KatanaViewModel classes"),
      "Expected SnackbarChannel injection restriction error. Actual: $output",
    )
  }

  @Test
  fun `test binds alias generation and injection`() {
    val source =
      SourceFile.kotlin(
        "BindsAlias.kt",
        """
        package katana.sample
        import katana.*

        interface Greeter

        @Inject
        class GreeterImpl @Inject constructor() : Greeter

        @Module
        abstract class GreeterModule {
          @Binds
          abstract fun bindGreeter(impl: GreeterImpl): Greeter
        }

        @Inject
        class Consumer @Inject constructor(val greeter: Greeter)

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
                fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T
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
        class ProvidableCompositionLocal<T> {
          infix fun provides(value: T): ProvidedValue<T> = ProvidedValue(this, value)
        }
        class ProvidedValue<T>(val local: ProvidableCompositionLocal<T>, val value: T)
        fun <T> staticCompositionLocalOf(defaultFactory: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal()
        @Composable fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) { content() }
        fun <T> remember(calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, key2: Any?, calculation: () -> T): T = calculation()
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
        interface NavBackStackSerializer<T>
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

    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package apps.totem.core.navigation.api
        import androidx.compose.runtime.staticCompositionLocalOf
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.NavKey

        interface AppRoute : NavKey

        interface Navigator {
            fun navigate(route: AppRoute)
            fun replace(route: AppRoute)
            fun pop(): Boolean
            fun interface Factory {
                fun create(backStack: NavBackStack<NavKey>): Navigator
            }
        }

        val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator provided") }
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            source,
            hiltFakes,
            composeFakes,
            nav3RuntimeFakes,
            nav3UiFakes,
            navigationApiFakes,
            navigationImplFakes,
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

    assertTrue(generatedSubcomponent != null, "Katana subcomponent was not generated")
    val content = generatedSubcomponent.readText()
    assertTrue(
      content.contains("\"katana.sample.Greeter\"") &&
        content.contains("provideGreeterImpl(extras)"),
      "Expected @Binds alias dispatch to resolve via implementation provider.",
    )
  }

  @Test
  fun `test value class provider can satisfy constructor injection`() {
    val source =
      SourceFile.kotlin(
        "ValueClassInjection.kt",
        """
        package katana.sample
        import katana.*

        @JvmInline
        value class BaseUrl(val url: String)

        @Module
        object NetworkModule {
          @Provides
          fun provideBaseUrl(): BaseUrl = BaseUrl("https://api.example.com")
        }

        @Inject
        class ApiClient @Inject constructor(val baseUrl: BaseUrl)
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, navigationApiTypeFakes, navigationImplFakes)
        inheritClassPath = true
        jvmTarget = "11"
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())

    val generatedSubcomponent =
      compilation.kspSourcesDir.walkTopDown().find {
        it.name.startsWith("KatanaSubcomponent_") && it.extension == "kt"
      }

    assertTrue(generatedSubcomponent != null, "Katana subcomponent was not generated")
    val content = generatedSubcomponent.readText()
    assertTrue(
      content.contains("\"katana.sample.BaseUrl\"") &&
        content.contains("ApiClient(provideBaseUrl(extras))"),
      "Expected value class provider key to satisfy ApiClient constructor injection.",
    )
  }

  @Test
  fun `test constructor-level @Inject class is resolvable`() {
    val source =
      SourceFile.kotlin(
        "ConstructorInjectOnly.kt",
        """
        package katana.sample
        import katana.*

        class ConstructorOnlyService @Inject constructor()

        @Inject
        class UsesConstructorOnly @Inject constructor(val service: ConstructorOnlyService)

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
                fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T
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
        class ProvidableCompositionLocal<T> {
          infix fun provides(value: T): ProvidedValue<T> = ProvidedValue(this, value)
        }
        class ProvidedValue<T>(val local: ProvidableCompositionLocal<T>, val value: T)
        fun <T> staticCompositionLocalOf(defaultFactory: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal()
        @Composable fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) { content() }
        fun <T> remember(calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, key2: Any?, calculation: () -> T): T = calculation()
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
        interface NavBackStackSerializer<T>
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

    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package apps.totem.core.navigation.api
        import androidx.compose.runtime.staticCompositionLocalOf
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.NavKey

        interface AppRoute : NavKey

        interface Navigator {
            fun navigate(route: AppRoute)
            fun replace(route: AppRoute)
            fun pop(): Boolean
            fun interface Factory {
                fun create(backStack: NavBackStack<NavKey>): Navigator
            }
        }

        val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator provided") }
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            source,
            hiltFakes,
            composeFakes,
            nav3RuntimeFakes,
            nav3UiFakes,
            navigationApiFakes,
            navigationImplFakes,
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

    assertTrue(generatedSubcomponent != null, "Katana subcomponent was not generated")
    val content = generatedSubcomponent.readText()
    assertTrue(
      content.contains("\"katana.sample.ConstructorOnlyService\""),
      "Expected constructor-level @Inject class to be exported as provider key.",
    )
  }

  @Test
  fun `test katana viewmodel allows class-level inject annotation`() {
    val source =
      SourceFile.kotlin(
        "ClassLevelInjectViewModel.kt",
        """
        package katana.sample
        import katana.*

        @Inject
        @KatanaViewModel
        class ClassInjectedViewModel constructor() : androidx.lifecycle.ViewModel()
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

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, viewModelFake, navigationApiTypeFakes, navigationImplFakes)
        inheritClassPath = true
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())
  }

  @Test
  fun `test required provider keys are serialized into metadata`() {
    val source =
      SourceFile.kotlin(
        "ExternalRequirement.kt",
        """
        package katana.sample
        import katana.*

        class ExternalClient
        class Repository(val client: ExternalClient)

        @Module
        object RepositoryModule {
          @Provides
          fun provideRepository(client: ExternalClient): Any = Repository(client)
        }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources = listOf(source, navigationApiTypeFakes, navigationImplFakes)
        inheritClassPath = true
        jvmTarget = "11"
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())

    val metadata =
      compilation.kspSourcesDir.parentFile.walkTopDown().find { it.name == "metadata.json" }
    assertTrue(metadata != null, "Katana metadata was not generated")
    val metadataContent = metadata.readText()
    assertTrue(
      metadataContent.contains("requiredProviderKeys") &&
        metadataContent.contains("katana.sample.ExternalClient"),
      "Expected external dependency requirement in metadata. Actual metadata: $metadataContent",
    )
  }

  @Test
  fun `test root graph fails when required provider subcomponent is skipped`() {
    val metadataDir = createTempDirectory(prefix = "katana-metadata").toFile()
    val metadataFile = File(metadataDir, "metadata.json")
    metadataFile.writeText(
      """
      {
        "schemaVersion": 3,
        "subcomponents": [
          {
            "sourceModuleId": "consumer",
            "sourceMetadata": "manual",
            "subcomponentQualifiedName": "katana.generated.ConsumerSubcomponent",
            "exportedProviderKeys": ["katana.sample.Repository"],
            "singletonProviderKeys": [],
            "exportedViewModelKeys": [],
            "screens": [],
            "requiredProviderKeys": ["katana.sample.ExternalClient"]
          },
          {
            "sourceModuleId": "provider",
            "sourceMetadata": "manual",
            "subcomponentQualifiedName": "katana.generated.ProviderSubcomponent",
            "exportedProviderKeys": ["katana.sample.ExternalClient"],
            "singletonProviderKeys": ["katana.sample.ExternalClient"],
            "exportedViewModelKeys": [],
            "screens": []
          }
        ]
      }
      """
        .trimIndent()
    )

    val appSource =
      SourceFile.kotlin(
        "RootApp.kt",
        """
        package katana.sample
        import katana.KatanaApp

        class Repository
        class ExternalClient
        class IncompleteNavigatorMarker

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun TestApp() {}
        """
          .trimIndent(),
      )
    val navigationApiWithoutLocal =
      SourceFile.kotlin(
        "NavigationApiWithoutLocal.kt",
        """
        package apps.totem.core.navigation.api
        interface AppRoute
        interface Navigator
        """
          .trimIndent(),
      )

    val consumerSubcomponent =
      SourceFile.kotlin(
        "ConsumerSubcomponent.kt",
        """
        package katana.generated
        import androidx.lifecycle.ViewModelProvider
        import androidx.lifecycle.viewmodel.CreationExtras
        import androidx.navigation3.runtime.EntryProviderScope
        import androidx.navigation3.runtime.NavKey
        import katana.KatanaComponent
        import katana.KatanaSubcomponent
        import kotlinx.serialization.modules.PolymorphicModuleBuilder

        class ConsumerSubcomponent : KatanaSubcomponent {
          override val sourceModuleId: String = "consumer"
          override fun canProvide(typeKey: String): Boolean = typeKey == "Repository"
          override fun isSingleton(typeKey: String): Boolean = false
          override fun provide(typeKey: String, extras: CreationExtras): Any = katana.sample.Repository()
          override fun canCreateViewModel(modelClassName: String): Boolean = false
          override fun getFactory(modelClassName: String, extras: CreationExtras): ViewModelProvider.Factory? = null
          override fun registerEntries(scope: EntryProviderScope<NavKey>, component: KatanaComponent) = Unit
          override fun registerNavKeySubclasses(builder: PolymorphicModuleBuilder<NavKey>) = Unit
        }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(appSource, consumerSubcomponent, navigationApiWithoutLocal, navigationImplFakes)
        inheritClassPath = true
        jvmTarget = "11"
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.metadata.paths"] = metadataFile.absolutePath
        }
      }

    val result = compilation.compile()
    assertTrue(
      result.exitCode != KotlinCompilation.ExitCode.OK,
      "Expected skipped provider subcomponent to fail compilation",
    )
    val output = outputStream.toString()
    assertTrue(
      output.contains("requires provider 'katana.sample.ExternalClient'") &&
        output.contains("ProviderSubcomponent") &&
        output.contains("not resolvable"),
      "Expected unresolved provider subcomponent diagnostic. Actual output: $output",
    )
  }

  @Test
  fun `test root graph succeeds when required provider subcomponent is resolvable`() {
    val metadataDir = createTempDirectory(prefix = "katana-metadata").toFile()
    val metadataFile = File(metadataDir, "metadata.json")
    metadataFile.writeText(
      """
      {
        "schemaVersion": 3,
        "subcomponents": [
          {
            "sourceModuleId": "consumer",
            "sourceMetadata": "manual",
            "subcomponentQualifiedName": "katana.generated.ConsumerSubcomponent",
            "exportedProviderKeys": ["katana.sample.Repository"],
            "singletonProviderKeys": [],
            "exportedViewModelKeys": [],
            "screens": [],
            "requiredProviderKeys": ["katana.sample.ExternalClient"]
          },
          {
            "sourceModuleId": "provider",
            "sourceMetadata": "manual",
            "subcomponentQualifiedName": "katana.generated.ProviderSubcomponent",
            "exportedProviderKeys": ["katana.sample.ExternalClient"],
            "singletonProviderKeys": ["katana.sample.ExternalClient"],
            "exportedViewModelKeys": [],
            "screens": []
          }
        ]
      }
      """
        .trimIndent()
    )

    val appSource =
      SourceFile.kotlin(
        "RootApp.kt",
        """
        package katana.sample
        import katana.KatanaApp

        class Repository
        class ExternalClient
        class IncompleteNavigatorMarker

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun TestApp() {}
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
        class ProvidableCompositionLocal<T> {
          infix fun provides(value: T): ProvidedValue<T> = ProvidedValue(this, value)
        }
        class ProvidedValue<T>(val local: ProvidableCompositionLocal<T>, val value: T)
        fun <T> staticCompositionLocalOf(defaultFactory: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal()
        @Composable fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) { content() }
        fun <T> remember(calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, calculation: () -> T): T = calculation()
        fun <T> remember(key1: Any?, key2: Any?, calculation: () -> T): T = calculation()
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
    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package apps.totem.core.navigation.api
        import androidx.compose.runtime.staticCompositionLocalOf
        import androidx.navigation3.runtime.NavBackStack
        import androidx.navigation3.runtime.NavKey

        interface AppRoute : NavKey

        interface Navigator {
          fun interface Factory {
            fun create(backStack: NavBackStack<NavKey>): Navigator
          }
        }

        val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator provided") }
        """
          .trimIndent(),
      )

    val subcomponents =
      SourceFile.kotlin(
        "ManualSubcomponents.kt",
        """
        package katana.generated
        import androidx.lifecycle.ViewModelProvider
        import androidx.lifecycle.viewmodel.CreationExtras
        import androidx.navigation3.runtime.EntryProviderScope
        import androidx.navigation3.runtime.NavKey
        import katana.KatanaComponent
        import katana.KatanaSubcomponent
        import kotlinx.serialization.modules.PolymorphicModuleBuilder

        class ConsumerSubcomponent : KatanaSubcomponent {
          override val sourceModuleId: String = "consumer"
          override fun canProvide(typeKey: String): Boolean = typeKey == "Repository"
          override fun isSingleton(typeKey: String): Boolean = false
          override fun provide(typeKey: String, extras: CreationExtras): Any = katana.sample.Repository()
          override fun canCreateViewModel(modelClassName: String): Boolean = false
          override fun getFactory(modelClassName: String, extras: CreationExtras): ViewModelProvider.Factory? = null
          override fun registerEntries(scope: EntryProviderScope<NavKey>, component: KatanaComponent) = Unit
          override fun registerNavKeySubclasses(builder: PolymorphicModuleBuilder<NavKey>) = Unit
        }

        class ProviderSubcomponent : KatanaSubcomponent {
          override val sourceModuleId: String = "provider"
          override fun canProvide(typeKey: String): Boolean = typeKey == "ExternalClient"
          override fun isSingleton(typeKey: String): Boolean = true
          override fun provide(typeKey: String, extras: CreationExtras): Any = katana.sample.ExternalClient()
          override fun canCreateViewModel(modelClassName: String): Boolean = false
          override fun getFactory(modelClassName: String, extras: CreationExtras): ViewModelProvider.Factory? = null
          override fun registerEntries(scope: EntryProviderScope<NavKey>, component: KatanaComponent) = Unit
          override fun registerNavKeySubclasses(builder: PolymorphicModuleBuilder<NavKey>) = Unit
        }
        """
          .trimIndent(),
      )

    val outputStream = ByteArrayOutputStream()
    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            appSource,
            subcomponents,
            composeFakes,
            nav3RuntimeFakes,
            nav3UiFakes,
            navigationApiFakes,
            navigationImplFakes,
          )
        inheritClassPath = true
        jvmTarget = "11"
        messageOutputStream = outputStream
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
          kspProcessorOptions["katana.metadata.paths"] = metadataFile.absolutePath
        }
      }

    val result = compilation.compile()
    assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, outputStream.toString())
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
        sources =
          listOf(brokenSource, navigationApiTypeFakes, navigationImplFakes, snackbarApiTypeFakes)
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
