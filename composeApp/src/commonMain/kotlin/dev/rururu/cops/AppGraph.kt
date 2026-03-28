package dev.rururu.cops

import dev.rururu.cops.shared.di.annotations.Component
import dev.rururu.cops.shared.di.annotations.ContributesBinding
import dev.rururu.cops.shared.di.annotations.GraphRoot
import dev.rururu.cops.shared.di.runtime.AppRootScope
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryProvider
import dev.rururu.cops.shared.navigation.api.NavHostConfigProvider
import dev.rururu.cops.shared.navigation.api.NavigatorFactory
import dev.rururu.cops.shared.navigation.api.StartRouteProvider

@GraphRoot
@Component(AppRootScope::class)
internal interface AppGraph {
  val hostConfigProvider: NavHostConfigProvider
  val destinationEntryProvider: DestinationEntryProvider
  val navigatorFactory: NavigatorFactory
}

internal data class AppGraphImpl(
  override val hostConfigProvider: NavHostConfigProvider,
  override val destinationEntryProvider: DestinationEntryProvider,
  override val navigatorFactory: NavigatorFactory,
) : AppGraph

@ContributesBinding(AppRootScope::class)
internal object DefaultStartRouteProvider : StartRouteProvider {
  override val startRoute = AuthRoute
}
