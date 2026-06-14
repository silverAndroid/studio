package dev.rururu.gemmai.shared.di

import androidx.datastore.core.DataStore
import dev.rururu.gemmai.shared.ai.DesktopLlm
import dev.rururu.gemmai.shared.ai.DesktopLlmService
import dev.rururu.gemmai.shared.ai.GeminiLlm
import dev.rururu.gemmai.shared.ai.GeminiLlmService
import dev.rururu.gemmai.shared.ai.LlmService
import dev.rururu.gemmai.shared.settings.AppSettings
import io.ktor.client.HttpClient
import katana.InstallIn
import katana.Module
import katana.Provides
import katana.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object GemmaiModule {

  @Provides fun provideHttpClient(): HttpClient = HttpClient()

  @Provides
  @DesktopLlm
  fun provideDesktopLlm(client: HttpClient, dataStore: DataStore<AppSettings>): LlmService =
    DesktopLlmService(client, dataStore)

  @Provides
  @GeminiLlm
  fun provideGeminiLlm(client: HttpClient, dataStore: DataStore<AppSettings>): LlmService =
    GeminiLlmService(client, dataStore)
}
