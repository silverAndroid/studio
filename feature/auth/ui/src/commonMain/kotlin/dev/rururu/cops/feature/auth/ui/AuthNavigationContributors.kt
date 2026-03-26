package dev.rururu.cops.feature.auth.ui

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import dev.rururu.cops.shared.navigation.api.AuthRoute
import dev.rururu.cops.shared.navigation.api.DestinationEntryContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerContributor
import dev.rururu.cops.shared.navigation.api.NavKeySerializerRegistry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet

@ContributesIntoSet(AppScope::class)
internal object AuthDestinationEntryContributor : DestinationEntryContributor {
  override fun supports(key: NavKey): Boolean = key == AuthRoute

  override fun entryFor(key: NavKey): NavEntry<NavKey> =
    NavEntry(key) { AuthScreen(onGoogleSignInClick = {}, onAppleSignInClick = {}) }
}

@ContributesIntoSet(AppScope::class)
internal object AuthRouteSerializerContributor : NavKeySerializerContributor {
  override fun register(registry: NavKeySerializerRegistry) {
    registry.register(AuthRoute::class, AuthRoute.serializer())
  }
}
