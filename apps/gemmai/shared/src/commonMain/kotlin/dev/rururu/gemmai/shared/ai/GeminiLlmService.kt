package dev.rururu.gemmai.shared.ai

import androidx.datastore.core.DataStore
import dev.rururu.gemmai.shared.settings.AppSettings
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable data class GeminiPart(val text: String)

@Serializable data class GeminiContent(val parts: List<GeminiPart>)

@Serializable data class GeminiCandidate(val content: GeminiContent)

@Serializable data class GeminiResponseChunk(val candidates: List<GeminiCandidate>)

@Serializable data class GeminiTextPart(val text: String)

@Serializable data class GeminiContentInput(val parts: List<GeminiTextPart>)

@Serializable data class GeminiRequestContent(val contents: List<GeminiContentInput>)

@Serializable data class GeminiModel(val name: String, val displayName: String? = null)

@Serializable data class GeminiModelListResponse(val models: List<GeminiModel>)

class GeminiLlmService(
  private val client: HttpClient,
  private val dataStore: DataStore<AppSettings>,
) : LlmService {
  private val json = Json { ignoreUnknownKeys = true }

  suspend fun fetchModels(): List<GeminiModel> {
    val settings = dataStore.data.first()
    if (settings.geminiApiKey.isBlank()) return emptyList()
    val url = "https://generativelanguage.googleapis.com/v1beta/models?key=${settings.geminiApiKey}"
    return try {
      val response = client.post(url) { contentType(ContentType.Application.Json) }
      val body = response.bodyAsText()
      json.decodeFromString(GeminiModelListResponse.serializer(), body).models
    } catch (e: Exception) {
      emptyList()
    }
  }

  override fun generate(prompt: String): Flow<LlmResponseChunk> = flow {
    val settings = dataStore.data.first()
    if (settings.geminiApiKey.isBlank()) {
      emit(LlmResponseChunk(text = "", error = "Gemini API Key is missing!"))
      return@flow
    }

    val model = settings.geminiModelName
    val url =
      "https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?key=${settings.geminiApiKey}"

    val request =
      GeminiRequestContent(
        contents = listOf(GeminiContentInput(parts = listOf(GeminiTextPart(text = prompt))))
      )
    val requestBody = json.encodeToString(GeminiRequestContent.serializer(), request)

    try {
      client
        .preparePost(url) {
          contentType(ContentType.Application.Json)
          setBody(requestBody)
        }
        .execute { response ->
          val channel = response.bodyAsChannel()
          while (!channel.isClosedForRead) {
            val line = channel.readUTF8Line()
            if (line != null && line.isNotBlank()) {
              var trimmed = line.trim()
              if (trimmed.startsWith(",")) {
                trimmed = trimmed.substring(1).trim()
              }
              if (trimmed.startsWith("[")) {
                trimmed = trimmed.substring(1).trim()
              }
              if (trimmed.endsWith("]")) {
                trimmed = trimmed.substring(0, trimmed.length - 1).trim()
              }
              if (trimmed.isBlank()) continue

              try {
                val chunk = json.decodeFromString(GeminiResponseChunk.serializer(), trimmed)
                val text = chunk.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text
                if (text != null) {
                  emit(LlmResponseChunk(text = text))
                }
              } catch (e: Exception) {
                // Ignore malformed json delimiters
              }
            }
          }
          emit(LlmResponseChunk(text = "", isDone = true))
        }
    } catch (e: Exception) {
      emit(LlmResponseChunk(text = "", error = "Gemini API Error: ${e.message}"))
    }
  }
}
