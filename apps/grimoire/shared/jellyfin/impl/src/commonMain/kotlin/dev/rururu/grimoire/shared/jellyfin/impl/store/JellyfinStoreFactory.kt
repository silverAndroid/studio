package dev.rururu.grimoire.shared.jellyfin.impl.store

import dev.rururu.grimoire.shared.jellyfin.api.JellyfinApiClient
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinAuthApi
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaItem
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaQuery
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaType
import dev.rururu.grimoire.shared.jellyfin.`impl`.store.db.JellyfinStoreDatabase
import kotlinx.coroutines.flow.map
import org.mobilenativefoundation.store.store5.Fetcher
import org.mobilenativefoundation.store.store5.SourceOfTruth
import org.mobilenativefoundation.store.store5.Store
import org.mobilenativefoundation.store.store5.StoreBuilder

class JellyfinStoreFactory(
  private val authApi: JellyfinAuthApi,
  private val apiClient: JellyfinApiClient,
  private val database: JellyfinStoreDatabase,
) {
  private val sessionSqlStore = JellyfinSessionSqlStore(database)
  private val userSqlStore = JellyfinUserSqlStore(database)
  private val mediaSqlStore = JellyfinMediaSqlStore(database)

  fun sessionStore(): Store<Unit, JellyfinSessionState> {
    val fetcher =
      Fetcher.of<Unit, JellyfinSessionState> {
        val session = authApi.restore() ?: authApi.currentSession()
        if (session == null) {
          JellyfinSessionState.Unauthenticated
        } else {
          JellyfinSessionState.Authenticated(session)
        }
      }
    val sourceOfTruth =
      SourceOfTruth.of<Unit, JellyfinSessionState, JellyfinSessionState>(
        reader = { _: Unit ->
          sessionSqlStore.stream().map { session ->
            if (session == null) {
              JellyfinSessionState.Unauthenticated
            } else {
              JellyfinSessionState.Authenticated(session)
            }
          }
        },
        writer = { _: Unit, state ->
          when (state) {
            is JellyfinSessionState.Authenticated -> sessionSqlStore.write(state.session)
            JellyfinSessionState.Unauthenticated -> sessionSqlStore.clear()
          }
        },
        delete = { _: Unit -> sessionSqlStore.clear() },
        deleteAll = { sessionSqlStore.clear() },
      )

    return StoreBuilder.from(fetcher = fetcher, sourceOfTruth = sourceOfTruth).build()
  }

  fun userStore(): Store<String, JellyfinUserState> {
    val fetcher =
      Fetcher.of<String, JellyfinUserState> { _: String ->
        apiClient.currentUser()?.let(JellyfinUserState::Available) ?: JellyfinUserState.Missing
      }
    val sourceOfTruth =
      SourceOfTruth.of<String, JellyfinUserState, JellyfinUserState>(
        reader = { userId: String ->
          userSqlStore.stream(userId).map { user ->
            user?.let(JellyfinUserState::Available) ?: JellyfinUserState.Missing
          }
        },
        writer = { _: String, state ->
          when (state) {
            is JellyfinUserState.Available -> userSqlStore.write(state.user)
            JellyfinUserState.Missing -> Unit
          }
        },
        delete = { userId: String -> userSqlStore.clear(userId) },
        deleteAll = { userSqlStore.clearAll() },
      )

    return StoreBuilder.from(fetcher = fetcher, sourceOfTruth = sourceOfTruth).build()
  }

  fun mediaStore(): Store<JellyfinMediaQuery, List<JellyfinMediaItem>> {
    val fetcher =
      Fetcher.of<JellyfinMediaQuery, List<JellyfinMediaItem>> { query ->
        // Hybrid scope: scaffolded media fetcher for now.
        val remote = apiClient.media(query)
        if (remote.isNotEmpty()) {
          remote
        } else {
          listOf(
            JellyfinMediaItem(
              id = "scaffold-${query.userId}",
              title = "Media store scaffold",
              type = JellyfinMediaType.Unknown,
            )
          )
        }
      }

    val sourceOfTruth =
      SourceOfTruth.of<JellyfinMediaQuery, List<JellyfinMediaItem>, List<JellyfinMediaItem>>(
        reader = { query: JellyfinMediaQuery -> mediaSqlStore.stream(query) },
        writer = { query: JellyfinMediaQuery, items -> mediaSqlStore.write(query, items) },
        delete = { _: JellyfinMediaQuery -> mediaSqlStore.clearAll() },
        deleteAll = { mediaSqlStore.clearAll() },
      )

    return StoreBuilder.from(fetcher = fetcher, sourceOfTruth = sourceOfTruth).build()
  }
}
