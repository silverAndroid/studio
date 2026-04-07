package dev.rururu.grimoire.shared.jellyfin.api

data class JellyfinServerConfig(
  val serverUrl: String,
  val clientName: String,
  val clientVersion: String,
  val deviceName: String? = null,
)

data class JellyfinCredentials(val username: String, val password: String)

data class JellyfinSession(
  val serverUrl: String,
  val userId: String,
  val accessToken: String,
  val userName: String? = null,
)

data class JellyfinUser(val id: String, val username: String, val displayName: String? = null)

data class JellyfinMediaItem(val id: String, val title: String, val type: JellyfinMediaType)

enum class JellyfinMediaType {
  Movie,
  Series,
  Episode,
  Music,
  Unknown,
}

data class JellyfinMediaQuery(val userId: String, val parentId: String? = null, val limit: Int = 20)

sealed interface JellyfinAuthError {
  data class InvalidCredentials(val message: String = "Invalid credentials") : JellyfinAuthError

  data class Network(val message: String) : JellyfinAuthError

  data class Unavailable(val message: String) : JellyfinAuthError

  data class Unknown(val message: String) : JellyfinAuthError
}
