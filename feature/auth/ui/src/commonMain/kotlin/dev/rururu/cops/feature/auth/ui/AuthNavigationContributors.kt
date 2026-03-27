package dev.rururu.cops.feature.auth.ui

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import dev.rururu.cops.shared.di.annotations.ContributesIntoSet
import dev.rururu.cops.shared.di.runtime.AppRootScope
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerRegistry

@ContributesIntoSet(AppRootScope::class)
object AuthDestinationEntryContributor : DestinationEntryContributor {
  override fun supports(key: NavKey): Boolean = key == AuthRoute

  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
}

@ContributesIntoSet(AppRootScope::class)
object AuthRouteSerializerContributor : NavKeySerializerContributor {
  override fun register(registry: NavKeySerializerRegistry) {
    registry.register(AuthRoute::class, AuthRoute.serializer())
  }
}
