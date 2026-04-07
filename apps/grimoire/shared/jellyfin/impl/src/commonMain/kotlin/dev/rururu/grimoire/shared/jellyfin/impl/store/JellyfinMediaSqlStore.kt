package dev.rururu.grimoire.shared.jellyfin.impl.store

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaItem
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaQuery
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaType
import dev.rururu.grimoire.shared.jellyfin.`impl`.store.db.JellyfinStoreDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class JellyfinMediaSqlStore(private val database: JellyfinStoreDatabase) {
  fun stream(query: JellyfinMediaQuery): Flow<List<JellyfinMediaItem>> =
    database.jellyfinStoreDatabaseQueries
      .selectMediaByQuery(query.cacheKey())
      .asFlow()
      .mapToList(Dispatchers.Default)
      .map { rows ->
        rows.map {
          JellyfinMediaItem(
            id = it.media_id,
            title = it.title,
            type =
              runCatching { JellyfinMediaType.valueOf(it.type) }
                .getOrDefault(JellyfinMediaType.Unknown),
          )
        }
      }

  fun write(query: JellyfinMediaQuery, items: List<JellyfinMediaItem>) {
    val key = query.cacheKey()
    database.jellyfinStoreDatabaseQueries.replaceMediaByQueryDelete(key)
    items.forEach { item ->
      database.jellyfinStoreDatabaseQueries.insertMedia(
        query_key = key,
        media_id = item.id,
        title = item.title,
        type = item.type.name,
      )
    }
  }

  fun clearAll() {
    database.jellyfinStoreDatabaseQueries.clearAllMedia()
  }
}
