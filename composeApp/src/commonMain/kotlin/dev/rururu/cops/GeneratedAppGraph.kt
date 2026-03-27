package dev.rururu.cops

import dev.rururu.cops.feature.auth.ui.AuthDestinationEntryContributor
import dev.rururu.cops.feature.auth.ui.AuthRouteSerializerContributor
import dev.rururu.cops.shared.navigation.impl.DefaultDestinationEntryProvider
import dev.rururu.cops.shared.navigation.impl.DefaultNavHostConfigProvider
import dev.rururu.cops.shared.navigation.impl.DefaultNavigatorFactory

internal object GeneratedAppGraph {
  fun create(): AppGraph =
    AppGraphImpl(
      hostConfigProvider =
        DefaultNavHostConfigProvider(
          startRouteProvider = DefaultStartRouteProvider,
          routeSerializerContributors = setOf(AuthRouteSerializerContributor),
        ),
      destinationEntryProvider =
        DefaultDestinationEntryProvider(contributors = setOf(AuthDestinationEntryContributor)),
      navigatorFactory = DefaultNavigatorFactory(),
    )
}
