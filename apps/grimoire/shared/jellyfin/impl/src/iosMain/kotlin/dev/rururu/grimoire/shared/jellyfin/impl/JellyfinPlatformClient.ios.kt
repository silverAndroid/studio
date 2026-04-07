package dev.rururu.grimoire.shared.jellyfin.impl

import dev.rururu.grimoire.shared.jellyfin.api.JellyfinCredentials
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinServerConfig
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinSession

actual class JellyfinPlatformClient actual constructor(private val config: JellyfinServerConfig) {
  private var currentSession: JellyfinSession? = null

  actual suspend fun authenticate(credentials: JellyfinCredentials): Result<JellyfinSession> =
    Result.failure(
      IllegalStateException(
        "Jellyfin iOS bridge is not connected yet. Implement this using jellyfin-sdk-swift in Swift and expose it to KMP."
      )
    )

  actual suspend fun restoreSession(session: JellyfinSession): Result<Unit> = runCatching {
    currentSession = session
  }

  actual suspend fun signOut(): Result<Unit> = runCatching { currentSession = null }

  actual suspend fun currentUserId(): String? = currentSession?.userId
}
