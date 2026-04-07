package dev.rururu.grimoire.shared.jellyfin.impl.store

import dev.rururu.grimoire.shared.jellyfin.api.JellyfinSession
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinUser

sealed interface JellyfinSessionState {
  data class Authenticated(val session: JellyfinSession) : JellyfinSessionState

  data object Unauthenticated : JellyfinSessionState
}

sealed interface JellyfinUserState {
  data class Available(val user: JellyfinUser) : JellyfinUserState

  data object Missing : JellyfinUserState
}
