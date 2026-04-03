package dev.rururu.cops.shared.navigation.api

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

class NavKeySerializerContributorTest {
  @Test
  fun contributorRegistersAuthRouteSerializer() {
    val registered = mutableMapOf<KClass<out NavKey>, KSerializer<out NavKey>>()
    val registry =
      object : NavKeySerializerRegistry {
        override fun <T : NavKey> register(keyClass: KClass<T>, serializer: KSerializer<T>) {
          registered[keyClass] = serializer
        }
      }

    val contributor = NavKeySerializerContributor {
      it.register(AuthRoute::class, AuthRoute.serializer())
    }
    contributor.register(registry)

    assertTrue(registered.containsKey(AuthRoute::class))
    assertEquals(
      AuthRoute.serializer().descriptor.serialName,
      registered.getValue(AuthRoute::class).descriptor.serialName,
    )
  }

  @Test
  fun navigatorBackStackOperationsWork() {
    val backStack = mutableListOf<AppRoute>(AuthRoute)
    val navigator: Navigator = TestNavigator(backStack)

    navigator.navigate(TestRoute)
    assertEquals(2, backStack.size)
    assertEquals(TestRoute, backStack.last())

    navigator.replace(AuthRoute)
    assertEquals(AuthRoute, backStack.last())

    assertTrue(navigator.pop())
    assertFalse(navigator.pop())
  }

  @Test
  fun destinationProviderIsInvokedWithRoute() {
    var captured: NavKey? = null
    val provider = DestinationEntryProvider { key ->
      captured = key
      throw UnsupportedOperationException("Test stub")
    }

    runCatching { provider.entryFor(AuthRoute) }
    assertEquals(AuthRoute, captured)
  }

  @Test
  fun hostConfigProviderDefinesStartRouteAndConfig() {
    val provider =
      object : NavHostConfigProvider {
        override val startRoute: AppRoute = AuthRoute

        override fun createSavedStateConfiguration(): SavedStateConfiguration {
          val serializers = SerializersModule {
            polymorphic(NavKey::class) { subclass(AuthRoute::class, AuthRoute.serializer()) }
          }
          return SavedStateConfiguration { serializersModule = serializers }
        }
      }

    assertEquals(AuthRoute, provider.startRoute)
    assertTrue(
      provider.createSavedStateConfiguration().serializersModule !=
        SavedStateConfiguration.DEFAULT.serializersModule
    )
  }

  @Test
  fun navigatorFactoryCreatesUsableNavigator() {
    val factory = NavigatorFactory { backStack -> TestBackStackNavigator(backStack) }
    val navigator = factory.create(NavBackStack(AuthRoute))

    navigator.navigate(TestRoute)
    assertTrue(navigator.pop())
  }
}

private class TestNavigator(private val backStack: MutableList<AppRoute>) : Navigator {
  override fun navigate(route: AppRoute) {
    backStack += route
  }

  override fun replace(route: AppRoute) {
    if (backStack.isNotEmpty()) {
      backStack.removeAt(backStack.lastIndex)
    }
    backStack += route
  }

  override fun pop(): Boolean {
    if (backStack.size <= 1) return false
    backStack.removeAt(backStack.lastIndex)
    return true
  }
}

private class TestBackStackNavigator(private val backStack: NavBackStack<NavKey>) : Navigator {
  override fun navigate(route: AppRoute) {
    backStack.add(route)
  }

  override fun replace(route: AppRoute) {
    if (backStack.isNotEmpty()) {
      backStack.removeAt(backStack.lastIndex)
    }
    backStack.add(route)
  }

  override fun pop(): Boolean {
    if (backStack.size <= 1) return false
    backStack.removeAt(backStack.lastIndex)
    return true
  }
}

@Serializable @SerialName("test-route") private data object TestRoute : AppRoute
