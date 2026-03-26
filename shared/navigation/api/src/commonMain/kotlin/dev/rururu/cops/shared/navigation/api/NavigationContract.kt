package dev.rururu.cops.shared.navigation.api

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

interface AppRoute : NavKey

@Serializable @SerialName("auth") data object AuthRoute : AppRoute

interface Navigator {
  fun navigate(route: AppRoute)

  fun replace(route: AppRoute)

  fun pop(): Boolean
}

fun interface NavKeySerializerContributor {
  fun register(registry: NavKeySerializerRegistry)
}

interface NavKeySerializerRegistry {
  fun <T : NavKey> register(
    keyClass: kotlin.reflect.KClass<T>,
    serializer: kotlinx.serialization.KSerializer<T>,
  )
}

interface StartRouteProvider {
  val startRoute: AppRoute
}

interface NavHostConfigProvider {
  val startRoute: AppRoute

  fun createSavedStateConfiguration(): SavedStateConfiguration
}

fun interface DestinationEntryProvider {
  fun entryFor(key: NavKey): NavEntry<NavKey>
}

interface DestinationEntryContributor {
  fun supports(key: NavKey): Boolean

  fun entryFor(key: NavKey): NavEntry<NavKey>
}

fun interface NavigatorFactory {
  fun create(backStack: NavBackStack<NavKey>): Navigator
}
