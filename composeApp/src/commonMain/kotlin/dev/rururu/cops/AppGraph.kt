package dev.rururu.cops

import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryProvider
import dev.rururu.cops.shared.navigation.api.NavHostConfigProvider
import dev.rururu.cops.shared.navigation.api.NavigatorFactory
import dev.rururu.cops.shared.navigation.api.StartRouteProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.DependencyGraph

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
