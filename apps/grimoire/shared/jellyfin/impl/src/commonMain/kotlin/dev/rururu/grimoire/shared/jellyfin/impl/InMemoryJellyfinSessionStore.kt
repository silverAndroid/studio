package dev.rururu.grimoire.shared.jellyfin.impl

import dev.rururu.grimoire.shared.jellyfin.api.JellyfinSession
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinSessionStore

class InMemoryJellyfinSessionStore : JellyfinSessionStore {
  private var session: JellyfinSession? = null

  override suspend fun read(): JellyfinSession? = session

  override suspend fun write(session: JellyfinSession) {
    this.session = session
  }

  override suspend fun clear() {
    session = null
  }
}
