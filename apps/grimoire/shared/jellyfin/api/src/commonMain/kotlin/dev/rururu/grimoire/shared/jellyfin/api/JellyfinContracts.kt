package dev.rururu.grimoire.shared.jellyfin.api

interface JellyfinSessionStore {
  suspend fun read(): JellyfinSession?

  suspend fun write(session: JellyfinSession)

  suspend fun clear()
}

interface JellyfinAuthApi {
  suspend fun signIn(credentials: JellyfinCredentials): Result<JellyfinSession>

  suspend fun restore(): JellyfinSession?

  suspend fun signOut()

  suspend fun currentSession(): JellyfinSession?
}

interface JellyfinApiClient {
  suspend fun currentUserId(): String?

  suspend fun currentUser(): JellyfinUser?

  suspend fun media(query: JellyfinMediaQuery): List<JellyfinMediaItem>
}
