package dev.rururu.grimoire.shared.jellyfin.impl.store

import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaItem
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinMediaQuery
import org.mobilenativefoundation.store.store5.Store

class JellyfinSessionStore5(val store: Store<Unit, JellyfinSessionState>)

class JellyfinUserStore5(val store: Store<String, JellyfinUserState>)

class JellyfinMediaStore5(val store: Store<JellyfinMediaQuery, List<JellyfinMediaItem>>)
