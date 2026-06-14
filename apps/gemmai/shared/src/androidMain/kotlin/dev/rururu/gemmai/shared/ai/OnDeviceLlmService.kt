package dev.rururu.gemmai.shared.ai

import ai.nobodywho.Chat
import androidx.datastore.core.DataStore
import dev.rururu.gemmai.shared.settings.AppSettings
import dev.rururu.gemmai.shared.util.SuspendLazy
import dev.rururu.gemmai.shared.util.suspendLazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class OnDeviceLlmService(private val dataStore: DataStore<AppSettings>) : LlmService {
  private var currentModelPath: String? = null

  private val chatInstance: SuspendLazy<Chat> = suspendLazy {
    val settings = dataStore.data.first()
    val modelPath = settings.onDeviceModelPath
    currentModelPath = modelPath
    Chat.fromPath(modelPath = modelPath)
  }

  private suspend fun getOrInitializeChat(): Chat {
    val settings = dataStore.data.first()
    val modelPath = settings.onDeviceModelPath

    if (currentModelPath != null && currentModelPath != modelPath) {
      chatInstance.reset()
    }
    return chatInstance.getValue()
  }

  override fun generate(prompt: String): Flow<LlmResponseChunk> =
    flow {
        try {
          val chat = getOrInitializeChat()
          val stream = chat.ask(prompt)
          for (token in stream) {
            emit(LlmResponseChunk(text = token))
          }
          emit(LlmResponseChunk(text = "", isDone = true))
        } catch (e: Exception) {
          emit(LlmResponseChunk(text = "", error = "On-Device LLM Error: ${e.message}"))
        }
      }
      .flowOn(Dispatchers.Default)
}
