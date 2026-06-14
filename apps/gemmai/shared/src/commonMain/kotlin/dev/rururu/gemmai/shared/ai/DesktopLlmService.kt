package dev.rururu.gemmai.shared.ai

import androidx.datastore.core.DataStore
import dev.rururu.gemmai.shared.settings.AppSettings
import io.ktor.client.HttpClient
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable data class OpenAiMessage(val role: String, val content: String)

@Serializable
data class OpenAiChatRequest(
  val model: String,
  val messages: List<OpenAiMessage>,
  val stream: Boolean,
)

@Serializable data class OpenAiDelta(val content: String? = null)

@Serializable data class OpenAiChoice(val delta: OpenAiDelta)

@Serializable data class OpenAiChatResponseChunk(val choices: List<OpenAiChoice>)

class DesktopLlmService(
  private val client: HttpClient,
  private val dataStore: DataStore<AppSettings>,
) : LlmService {
  private val json = Json { ignoreUnknownKeys = true }

  override fun generate(prompt: String): Flow<LlmResponseChunk> = flow {
    val settings = dataStore.data.first()
    val request =
      OpenAiChatRequest(
        model = settings.desktopModelName,
        messages = listOf(OpenAiMessage(role = "user", content = prompt)),
        stream = true,
      )
    val requestBody = json.encodeToString(OpenAiChatRequest.serializer(), request)

    try {
      client
        .preparePost(settings.desktopLlmUrl) {
          contentType(ContentType.Application.Json)
          setBody(requestBody)
        }
        .execute { response ->
          val channel = response.bodyAsChannel()
          while (!channel.isClosedForRead) {
            val line = channel.readUTF8Line()
            if (line != null && line.isNotBlank()) {
              val trimmed = line.trim()
              if (trimmed.startsWith("data: ")) {
                val dataContent = trimmed.substring(6).trim()
                if (dataContent == "[DONE]") {
                  emit(LlmResponseChunk(text = "", isDone = true))
                  break
                }
                try {
                  val chunk =
                    json.decodeFromString(OpenAiChatResponseChunk.serializer(), dataContent)
                  val deltaContent = chunk.choices.firstOrNull()?.delta?.content
                  if (deltaContent != null) {
                    emit(LlmResponseChunk(text = deltaContent))
                  }
                } catch (e: Exception) {
                  // Ignore parsing errors for non-matching lines
                }
              }
            }
          }
        }
    } catch (e: Exception) {
      emit(LlmResponseChunk(text = "", error = "Desktop LLM Error: ${e.message}"))
    }
  }
}
