package dev.rururu.gemmai.shared.settings

import kotlinx.serialization.json.Json
import okio.BufferedSink
import okio.BufferedSource

object AppSettingsSerializer : OkioSerializer<AppSettings> {
  override val defaultValue: AppSettings = AppSettings()

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
  }

  override suspend fun readFrom(source: BufferedSource): AppSettings {
    val content = source.readUtf8()
    return if (content.isBlank()) {
      defaultValue
    } else {
      try {
        json.decodeFromString(AppSettings.serializer(), content)
      } catch (e: Exception) {
        defaultValue
      }
    }
  }

  override suspend fun writeTo(t: AppSettings, sink: BufferedSink) {
    sink.writeUtf8(json.encodeToString(AppSettings.serializer(), t))
  }
}
