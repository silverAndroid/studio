package dev.rururu.grimoire.shared.jellyfin.impl.store

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinUser
import dev.rururu.grimoire.shared.jellyfin.`impl`.store.db.JellyfinStoreDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class JellyfinUserSqlStore(private val database: JellyfinStoreDatabase) {
  fun stream(userId: String): Flow<JellyfinUser?> =
    database.jellyfinStoreDatabaseQueries
      .selectUser(userId)
      .asFlow()
      .mapToOneOrNull(Dispatchers.Default)
      .map { row ->
        row?.let {
          JellyfinUser(id = it.user_id, username = it.username, displayName = it.display_name)
        }
      }

  fun read(userId: String): JellyfinUser? {
    val row = database.jellyfinStoreDatabaseQueries.selectUser(userId).executeAsOneOrNull()
    return row?.let {
      JellyfinUser(id = it.user_id, username = it.username, displayName = it.display_name)
    }
  }

  fun write(user: JellyfinUser) {
    database.jellyfinStoreDatabaseQueries.upsertUser(
      user_id = user.id,
      username = user.username,
      display_name = user.displayName,
    )
  }

  fun clear(userId: String) {
    database.jellyfinStoreDatabaseQueries.clearUser(userId)
  }

  fun clearAll() {
    database.jellyfinStoreDatabaseQueries.clearAllUsers()
  }
}
