package katana

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import kotlin.reflect.KClass

/** Interface for the generated DI component. */
interface KatanaComponent {
  /** Injects/retrieves a dependency of type [T]. */
  fun <T : Any> inject(clazz: KClass<T>): T

  /** Injects/retrieves a qualified dependency of type [T]. */
  fun <T : Any> injectQualified(clazz: KClass<T>, qualifier: String?): T = inject(clazz)

  /** Provides this component to the Compose tree via [LocalKatanaComponent]. */
  @Composable
  fun Provide(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalKatanaComponent provides this) { content() }
  }
}

/** Standard Katana component for singleton-scoped dependencies. */
interface SingletonComponent : KatanaComponent

/** CompositionLocal to provide the [KatanaComponent] to the Compose tree. */
val LocalKatanaComponent =
  compositionLocalOf<KatanaComponent> {
    error("No KatanaComponent provided. Did you forget to wrap your app in KatanaApp { ... }?")
  }

/**
 * Retrieves a dependency of type [T] from the [KatanaComponent] provided by [LocalKatanaComponent].
 */
@Composable
inline fun <reified T : Any> katanaInject(): T {
  val component = LocalKatanaComponent.current
  return remember(component) { component.inject(T::class) }
}
