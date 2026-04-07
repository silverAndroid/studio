package dev.rururu.grimoire.shared.jellyfin.impl.store

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinSession
import dev.rururu.grimoire.shared.jellyfin.`impl`.store.db.JellyfinStoreDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class JellyfinSessionSqlStore(private val database: JellyfinStoreDatabase) {
  fun stream(): Flow<JellyfinSession?> =
    database.jellyfinStoreDatabaseQueries
      .selectSession(SESSION_CACHE_KEY)
      .asFlow()
      .mapToOneOrNull(Dispatchers.Default)
      .map { row ->
        row?.let {
          JellyfinSession(
            serverUrl = it.server_url,
            userId = it.user_id,
            accessToken = it.access_token,
            userName = it.user_name,
          )
        }
      }

  fun read(): JellyfinSession? {
    val row =
      database.jellyfinStoreDatabaseQueries.selectSession(SESSION_CACHE_KEY).executeAsOneOrNull()
    return row?.let {
      JellyfinSession(
        serverUrl = it.server_url,
        userId = it.user_id,
        accessToken = it.access_token,
        userName = it.user_name,
      )
    }
  }

  fun write(session: JellyfinSession) {
    database.jellyfinStoreDatabaseQueries.upsertSession(
      cache_key = SESSION_CACHE_KEY,
      server_url = session.serverUrl,
      user_id = session.userId,
      access_token = session.accessToken,
      user_name = session.userName,
    )
  }

  fun clear() {
    database.jellyfinStoreDatabaseQueries.clearSession(SESSION_CACHE_KEY)
  }
}
