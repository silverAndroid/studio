package dev.rururu.grimoire.shared.jellyfin.impl

import dev.rururu.grimoire.shared.jellyfin.api.JellyfinApiClient
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinAuthApi
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinCredentials
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaItem
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaQuery
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinServerConfig
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinSession
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinSessionStore
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinUser

expect class JellyfinPlatformClient(config: JellyfinServerConfig) {
  suspend fun authenticate(credentials: JellyfinCredentials): Result<JellyfinSession>

  suspend fun restoreSession(session: JellyfinSession): Result<Unit>

  suspend fun signOut(): Result<Unit>

  suspend fun currentUserId(): String?
}

class DefaultJellyfinAuthApi(
  private val platformClient: JellyfinPlatformClient,
  private val sessionStore: JellyfinSessionStore,
) : JellyfinAuthApi, JellyfinApiClient {
  override suspend fun signIn(credentials: JellyfinCredentials): Result<JellyfinSession> {
    val result = platformClient.authenticate(credentials)
    result.onSuccess { sessionStore.write(it) }
    return result
  }

  override suspend fun restore(): JellyfinSession? {
    val stored = sessionStore.read() ?: return null
    return platformClient
      .restoreSession(stored)
      .fold(
        onSuccess = { stored },
        onFailure = {
          sessionStore.clear()
          null
        },
      )
  }

  override suspend fun signOut() {
    platformClient.signOut()
    sessionStore.clear()
  }

  override suspend fun currentSession(): JellyfinSession? = sessionStore.read()

  override suspend fun currentUserId(): String? = platformClient.currentUserId()

  override suspend fun currentUser(): JellyfinUser? {
    val session = sessionStore.read() ?: return null
    return JellyfinUser(
      id = session.userId,
      username = session.userName ?: session.userId,
      displayName = session.userName,
    )
  }

  override suspend fun media(query: JellyfinMediaQuery): List<JellyfinMediaItem> = emptyList()
}
