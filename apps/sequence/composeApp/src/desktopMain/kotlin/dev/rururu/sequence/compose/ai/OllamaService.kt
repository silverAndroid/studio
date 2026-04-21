package dev.rururu.sequence.compose.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.utils.io.readUTF8Line
import katana.Inject
import katana.InstallIn
import katana.Module
import katana.Provides
import katana.Singleton
import katana.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class OllamaRequest(val model: String, val prompt: String, val stream: Boolean = true)

@Serializable
data class OllamaResponse(
  val model: String? = null,
  val created_at: String? = null,
  val response: String? = null,
  val done: Boolean? = null,
)

interface OllamaService {
  fun generate(prompt: String): Flow<String>
}

class KtorOllamaService @Inject constructor() : OllamaService {
  private val ollamaUrl = "http://localhost:11434/api/generate"
  private val modelName = "gemma:2b"

  private val client =
    HttpClient(CIO) {
      install(HttpTimeout) {
        requestTimeoutMillis = 60_000
        connectTimeoutMillis = 60_000
        socketTimeoutMillis = 60_000
      }
    }

  private val json = Json { ignoreUnknownKeys = true }

  override fun generate(prompt: String): Flow<String> = flow {
    val requestBody = OllamaRequest(model = modelName, prompt = prompt, stream = true)
    val requestBodyString = json.encodeToString(OllamaRequest.serializer(), requestBody)

    try {
      client
        .preparePost(ollamaUrl) {
          contentType(ContentType.Application.Json)
          setBody(requestBodyString)
        }
        .execute { response ->
          val channel = response.bodyAsChannel()
          while (!channel.isClosedForRead) {
            val line = channel.readUTF8Line()
            if (line != null && line.isNotBlank()) {
              try {
                val ollamaResponse = json.decodeFromString(OllamaResponse.serializer(), line)
                ollamaResponse.response?.let { emit(it) }
              } catch (e: Exception) {
                e.printStackTrace()
              }
            }
          }
        }
    } catch (e: Exception) {
      emit("\n[Error: ${e.message}]")
    }
  }
}

@Module
@InstallIn(SingletonComponent::class)
class AiModule {
  @Provides @Singleton fun provideOllamaService(service: KtorOllamaService): OllamaService = service
}
