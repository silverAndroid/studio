package dev.rururu.cops

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.rururu.cops.shared.navigation.api.AppRoute
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryProvider
import dev.rururu.cops.shared.navigation.api.NavHostConfigProvider
import dev.rururu.cops.shared.navigation.api.Navigator
import dev.rururu.cops.shared.navigation.api.NavigatorFactory
import dev.rururu.cops.shared.navigation.api.StartRouteProvider
import dev.rururu.cops.shared.navigation.impl.BackStackNavigator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Inject
import kotlin.reflect.KClass
import kotlinx.serialization.KSerializer
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@DependencyGraph(AppScope::class)
internal interface AppGraph {
  val hostConfigProvider: NavHostConfigProvider
  val destinationEntryProvider: DestinationEntryProvider
  val navigatorFactory: NavigatorFactory
}

@ContributesBinding(AppScope::class)
internal object DefaultStartRouteProvider : StartRouteProvider {
  override val startRoute = AuthRoute
}

@ContributesBinding(AppScope::class)
@Inject
internal class AppNavHostConfigProvider(startRouteProvider: StartRouteProvider) :
  NavHostConfigProvider {
  override val startRoute: AppRoute = startRouteProvider.startRoute

  override fun createSavedStateConfiguration() = SavedStateConfiguration {
    serializersModule = createSerializersModule()
  }
}

@ContributesBinding(AppScope::class)
@Inject
internal class AppDestinationEntryProvider : DestinationEntryProvider {
  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) {
      dev.rururu.cops.feature.auth.ui.AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {})
    }
}

@ContributesBinding(AppScope::class)
@Inject
internal class AppNavigatorFactory : NavigatorFactory {
  override fun create(backStack: NavBackStack<NavKey>): Navigator = BackStackNavigator(backStack)
}

private fun createSerializersModule(): SerializersModule = SerializersModule {
  polymorphic(NavKey::class) {
    @Suppress("UNCHECKED_CAST")
    subclass(AuthRoute::class as KClass<NavKey>, AuthRoute.serializer() as KSerializer<NavKey>)
  }
}
