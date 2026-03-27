package dev.rururu.cops.shared.navigation.impl

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.rururu.cops.shared.di.annotations.ContributesBinding
import dev.rururu.cops.shared.di.annotations.Inject
import dev.rururu.cops.shared.di.runtime.AppRootScope
import dev.rururu.cops.shared.navigation.api.AppRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryContributor
import dev.rururu.cops.shared.navigation.api.DestinationEntryProvider
import dev.rururu.cops.shared.navigation.api.NavHostConfigProvider
import dev.rururu.cops.shared.navigation.api.NavKeySerializerContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerRegistry
import dev.rururu.cops.shared.navigation.api.Navigator
import dev.rururu.cops.shared.navigation.api.NavigatorFactory
import dev.rururu.cops.shared.navigation.api.StartRouteProvider
import kotlin.reflect.KClass
import kotlinx.serialization.KSerializer
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@ContributesBinding(AppRootScope::class)
@Inject
class DefaultNavHostConfigProvider(
  startRouteProvider: StartRouteProvider,
  private val routeSerializerContributors: Set<NavKeySerializerContributor>,
) : NavHostConfigProvider {
  override val startRoute: AppRoute = startRouteProvider.startRoute

  override fun createSavedStateConfiguration() = SavedStateConfiguration {
    serializersModule = createSerializersModule(routeSerializerContributors)
  }
}

@ContributesBinding(AppRootScope::class)
@Inject
class DefaultDestinationEntryProvider(private val contributors: Set<DestinationEntryContributor>) :
  DestinationEntryProvider {
  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    requireNotNull(contributors.firstOrNull { it.supports(key) }?.entryFor(key)) {
      "Unknown route: $key"
    }
}

@ContributesBinding(AppRootScope::class)
@Inject
class DefaultNavigatorFactory : NavigatorFactory {
  override fun create(backStack: NavBackStack<NavKey>): Navigator = BackStackNavigator(backStack)
}

private fun createSerializersModule(
  contributors: Set<NavKeySerializerContributor>
): SerializersModule {
  val serializers = mutableMapOf<KClass<out NavKey>, KSerializer<out NavKey>>()
  val registry =
    object : NavKeySerializerRegistry {
      override fun <T : NavKey> register(keyClass: KClass<T>, serializer: KSerializer<T>) {
        serializers[keyClass] = serializer
      }
    }
  contributors.forEach { it.register(registry) }

  return SerializersModule {
    polymorphic(NavKey::class) {
      serializers.forEach { (keyClass, serializer) ->
        @Suppress("UNCHECKED_CAST")
        subclass(keyClass as KClass<NavKey>, serializer as KSerializer<NavKey>)
      }
    }
  }
}
