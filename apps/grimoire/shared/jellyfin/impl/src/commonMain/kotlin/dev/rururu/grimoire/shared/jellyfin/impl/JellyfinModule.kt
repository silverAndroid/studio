package dev.rururu.grimoire.shared.jellyfin.impl

import dev.rururu.grimoire.shared.jellyfin.api.JellyfinApiClient
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinAuthApi
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinServerConfig
import dev.rururu.grimoire.shared.jellyfin.api.JellyfinSessionStore
import dev.rururu.grimoire.shared.jellyfin.impl.store.JellyfinMediaStore5
import dev.rururu.grimoire.shared.jellyfin.impl.store.JellyfinSessionStore5
import dev.rururu.grimoire.shared.jellyfin.impl.store.JellyfinStoreFactory
import dev.rururu.grimoire.shared.jellyfin.impl.store.JellyfinUserStore5
import dev.rururu.grimoire.shared.jellyfin.`impl`.store.db.JellyfinStoreDatabase
import katana.Module
import katana.Provides

@Module
object JellyfinModule {
  @Provides
  fun provideJellyfinServerConfig(): JellyfinServerConfig =
    JellyfinServerConfig(
      serverUrl = "https://demo.jellyfin.org",
      clientName = "Grimoire",
      clientVersion = "0.1.0",
      deviceName = "KMP Shared",
    )

  @Provides fun provideJellyfinSessionStore(): JellyfinSessionStore = InMemoryJellyfinSessionStore()

  @Provides
  fun provideJellyfinPlatformClient(config: JellyfinServerConfig): JellyfinPlatformClient =
    JellyfinPlatformClient(config)

  @Provides
  fun provideJellyfinAuthApi(
    platformClient: JellyfinPlatformClient,
    sessionStore: JellyfinSessionStore,
  ): JellyfinAuthApi = DefaultJellyfinAuthApi(platformClient, sessionStore)

  @Provides
  fun provideJellyfinApiClient(
    platformClient: JellyfinPlatformClient,
    sessionStore: JellyfinSessionStore,
  ): JellyfinApiClient = DefaultJellyfinAuthApi(platformClient, sessionStore)

  @Provides
  fun provideJellyfinStoreFactory(
    authApi: JellyfinAuthApi,
    apiClient: JellyfinApiClient,
    database: JellyfinStoreDatabase,
  ): JellyfinStoreFactory = JellyfinStoreFactory(authApi, apiClient, database)

  @Provides
  fun provideJellyfinSessionStore5(storeFactory: JellyfinStoreFactory): JellyfinSessionStore5 =
    JellyfinSessionStore5(storeFactory.sessionStore())

  @Provides
  fun provideJellyfinUserStore5(storeFactory: JellyfinStoreFactory): JellyfinUserStore5 =
    JellyfinUserStore5(storeFactory.userStore())

  @Provides
  fun provideJellyfinMediaStore5(storeFactory: JellyfinStoreFactory): JellyfinMediaStore5 =
    JellyfinMediaStore5(storeFactory.mediaStore())
}
