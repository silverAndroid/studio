package dev.rururu.grimoire.shared.jellyfin.impl.store

import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaQuery

internal const val SESSION_CACHE_KEY: String = "SESSION"

internal fun JellyfinMediaQuery.cacheKey(): String = buildString {
  append(userId)
  append("|")
  append(parentId ?: "root")
  append("|")
  append(limit)
}
