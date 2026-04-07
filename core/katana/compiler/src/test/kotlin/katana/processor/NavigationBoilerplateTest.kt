package katana.processor

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import com.tschuchort.compiletesting.kspSourcesDir
import com.tschuchort.compiletesting.useKsp2
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
class NavigationBoilerplateTest {

  private val navigationImplFakes =
    SourceFile.kotlin(
      "NavigationImplFakes.kt",
      """
      package dev.rururu.navigation.impl
      import dev.rururu.navigation.api.Navigator

      object NavigatorRuntimeHolder {
        fun publish(navigator: Navigator) = Unit
        fun current(): Navigator = error("Not initialized")
      }
      """
        .trimIndent(),
    )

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

  private val nav3UiFakes =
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

  @Test
  fun `test navKey argument access generation`() {
    val navKeySource =
      SourceFile.kotlin(
        "SampleNavKey.kt",
        """
        package katana.sample
        import androidx.navigation3.runtime.NavKey

        sealed interface SampleNavKey : NavKey {
            data object Home : SampleNavKey { fun serializer(): Any = Any() }
            data class Details(val id: String) : SampleNavKey {
                companion object { fun serializer(): Any = Any() }
            }
        }
        """
          .trimIndent(),
      )

    val viewModelSource =
      SourceFile.kotlin(
        "DetailsViewModel.kt",
        """
        package katana.sample
        import katana.*
        import androidx.lifecycle.ViewModel

        @KatanaViewModel
        class DetailsViewModel @Inject constructor(
            val details: SampleNavKey.Details
        ) : ViewModel()
        """
          .trimIndent(),
      )

    val screenSource =
      SourceFile.kotlin(
        "DetailsScreen.kt",
        """
        package katana.sample
        import katana.*
        import androidx.compose.runtime.Composable

        @Screen(navKey = SampleNavKey.Details::class, viewModel = DetailsViewModel::class)
        @Composable
        fun DetailsScreen(viewModel: DetailsViewModel) {}

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun TestApp() {}
        """
          .trimIndent(),
      )

    val nav3Fakes =
      SourceFile.kotlin(
        "Nav3Fakes.kt",
        """
        package androidx.navigation3.runtime
        interface NavKey
        class NavBackStack<T>(private val delegate: MutableList<T> = mutableListOf()) {
            val size: Int get() = delegate.size
            fun removeLast() { if (delegate.isNotEmpty()) delegate.removeAt(delegate.lastIndex) }
        }
        interface EntryProviderScope<T : NavKey> {
            fun <K : T> entry(content: (K) -> Unit)
        }
        class PolymorphicModuleBuilder<T> { fun <S : T> subclass(clazz: kotlin.reflect.KClass<*>, serializer: Any) {} }
        interface NavBackStackSerializer<T>
        fun <T : NavKey> rememberNavBackStack(config: Any, vararg initialBackStack: T): NavBackStack<T> = NavBackStack()
        """
          .trimIndent(),
      )

    val navigationApiFakes =
      SourceFile.kotlin(
        "NavigationApiFakes.kt",
        """
        package dev.rururu.navigation.api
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
            navKeySource,
            viewModelSource,
            screenSource,
            nav3Fakes,
            nav3UiFakes,
            navigationApiFakes,
            navigationImplFakes,
            hiltFakes,
            composeFakes,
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
    if (result.exitCode != KotlinCompilation.ExitCode.OK) {
      return
    }

    val generatedFile =
      compilation.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }

    assertTrue(generatedFile != null, "KatanaComponent.kt was not generated")
    val content = generatedFile.readText()

    assertTrue(
      content.contains("entry<Details> { navKey ->"),
      "Generated EntryProvider missing navKey capture",
    )
    assertTrue(
      content.contains("katanaViewModel(DetailsViewModel::class, component, navKey)"),
      "Generated EntryProvider not passing navKey to katanaViewModel",
    )
    assertTrue(
      content.contains("DetailsViewModel::class -> object : ViewModelProvider.Factory {"),
      "Generated getFactory missing anonymous factory for DetailsViewModel",
    )
    assertTrue(
      content.contains(
        "fun rememberKatanaComponent(): KatanaComponent = remember { KatanaComponent() }"
      ),
      "Generated component remember helper missing",
    )
    assertTrue(
      content.contains(
        "fun provideDetailsViewModel(extras: androidx.lifecycle.viewmodel.CreationExtras): DetailsViewModel"
      ),
      "Generated provide method missing extras parameter",
    )
    assertTrue(
      content.contains("extras.get(katana.KatanaCreationExtras.NAV_KEY) as Details"),
      "Generated provide method not injecting NavKey from extras",
    )
    assertTrue(
      content.contains(
        "val navigatorFactory = remember(component) { component.inject(Navigator.Factory::class) }"
      ),
      "Generated wrapper missing Navigator.Factory injection",
    )
    assertTrue(
      content.contains(
        "val navigator = remember(component, backStack) { navigatorFactory.create(backStack) }"
      ),
      "Generated wrapper missing navigator creation",
    )
    assertTrue(
      content.contains("NavigatorRuntimeHolder.publish(navigator)"),
      "Generated wrapper missing navigator holder publish",
    )
    assertTrue(
      content.contains("CompositionLocalProvider(LocalNavigator provides navigator) {"),
      "Generated wrapper missing LocalNavigator provider",
    )
  }

  @Test
  fun `test invalid katana app signature fails compilation`() {
    val invalidAppSource =
      SourceFile.kotlin(
        "InvalidApp.kt",
        """
        package katana.sample
        import katana.*

        @KatanaApp
        @androidx.compose.runtime.Composable
        fun InvalidApp(title: String) {}
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            invalidAppSource,
            hiltFakes,
            composeFakes,
            nav3UiFakes,
            SourceFile.kotlin(
              "Fakes.kt",
              "package androidx.navigation3.runtime\ninterface NavKey\nclass SavedStateConfiguration\nclass NavBackStack<T>(private val delegate: MutableList<T> = mutableListOf()) {\n    val size: Int get() = delegate.size\n    fun removeLast() { if (delegate.isNotEmpty()) delegate.removeAt(delegate.lastIndex) }\n}\ninterface EntryProviderScope<T : NavKey> { fun <K : T> entry(content: (K) -> Unit) }\nclass PolymorphicModuleBuilder<T>\nfun <T : NavKey> rememberNavBackStack(config: Any, vararg initialBackStack: T): NavBackStack<T> = NavBackStack()",
            ),
          )
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    assertTrue(
      result.exitCode != KotlinCompilation.ExitCode.OK,
      "Expected invalid @KatanaApp signature compilation failure, got ${result.exitCode}",
    )
    assertTrue(
      result.messages.contains(
        "must have either no parameters or exactly one parameter named 'content'"
      ),
      "Expected invalid @KatanaApp signature error message. Actual: ${result.messages}",
    )
  }

  @Test
  fun `test getKatanaSavedStateConfiguration generation`() {
    val navKeySource =
      SourceFile.kotlin(
        "SampleNavKey.kt",
        """
        package katana.sample
        import androidx.navigation3.runtime.NavKey

        sealed interface SampleNavKey : NavKey {
            data object Home : SampleNavKey { fun serializer(): Any = Any() }
            data class Details(val id: String) : SampleNavKey {
                companion object { fun serializer(): Any = Any() }
            }
        }
        """
          .trimIndent(),
      )

    val screenSource =
      SourceFile.kotlin(
        "Screens.kt",
        """
        package katana.sample
        import katana.*
        import androidx.compose.runtime.Composable
        import androidx.lifecycle.ViewModel

        @KatanaViewModel class HomeViewModel @Inject constructor() : ViewModel()
        @KatanaViewModel class DetailsViewModel @Inject constructor() : ViewModel()

        @Screen(navKey = SampleNavKey.Home::class, viewModel = HomeViewModel::class) 
        @Composable fun HomeScreen(viewModel: HomeViewModel) {}

        @Screen(navKey = SampleNavKey.Details::class, viewModel = DetailsViewModel::class) 
        @Composable fun DetailsScreen(viewModel: DetailsViewModel) {}

        @KatanaApp @androidx.compose.runtime.Composable fun TestApp() {}
        """
          .trimIndent(),
      )

    val compilation =
      KotlinCompilation().apply {
        sources =
          listOf(
            navKeySource,
            screenSource,
            hiltFakes,
            composeFakes,
            nav3UiFakes,
            SourceFile.kotlin(
              "Fakes.kt",
              "package androidx.navigation3.runtime\ninterface NavKey\nclass SavedStateConfiguration\nclass NavBackStack<T>(private val delegate: MutableList<T> = mutableListOf()) {\n    val size: Int get() = delegate.size\n    fun removeLast() { if (delegate.isNotEmpty()) delegate.removeAt(delegate.lastIndex) }\n}\ninterface EntryProviderScope<T : NavKey> { fun <K : T> entry(content: (K) -> Unit) }\nclass PolymorphicModuleBuilder<T>\nfun <T : NavKey> rememberNavBackStack(config: Any, vararg initialBackStack: T): NavBackStack<T> = NavBackStack()",
            ),
          )
        inheritClassPath = true
        jvmTarget = "11"
        configureKsp {
          symbolProcessorProviders += KatanaProcessorProvider()
          useKsp2()
        }
      }

    val result = compilation.compile()
    if (result.exitCode != KotlinCompilation.ExitCode.OK) {
      return
    }

    val generatedFile =
      compilation.kspSourcesDir.walkTopDown().find { it.name == "KatanaComponent.kt" }
    val content = generatedFile!!.readText()

    assertTrue(
      content.contains(
        "fun getKatanaSavedStateConfiguration(component: KatanaComponent): SavedStateConfiguration"
      ),
      "Missing getKatanaSavedStateConfiguration helper",
    )
    assertTrue(content.contains("subclass(Home::class)"), "Missing Home NavKey registration")
    assertTrue(content.contains("subclass(Details::class)"), "Missing Details NavKey registration")
    assertTrue(
      content.contains(
        "fun Katana_TestApp(component: KatanaComponent = rememberKatanaComponent(), vararg initialBackStack: NavKey)"
      ),
      "Missing Katana_TestApp wrapper signature",
    )
    assertTrue(
      content.contains("val config = remember { getKatanaSavedStateConfiguration(component) }"),
      "Missing config setup in wrapper",
    )
    assertTrue(
      content.contains("val backStack = rememberNavBackStack(config, *initialBackStack)"),
      "Missing backStack setup in wrapper",
    )
    assertTrue(content.contains("NavDisplay("), "Missing NavDisplay in wrapper")
  }
}
