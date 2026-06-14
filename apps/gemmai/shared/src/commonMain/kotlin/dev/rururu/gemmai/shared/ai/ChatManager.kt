package dev.rururu.gemmai.shared.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class ChatManager(
  private val classifierService: ClassifierService,
  private val onDeviceLlmService: LlmService?,
  private val desktopLlmService: LlmService,
  private val geminiLlmService: LlmService,
) {

  fun generate(prompt: String): Flow<LlmResponseChunk> = flow {
    val skipOnDevice = classifierService.shouldSkipOnDevice(prompt)

    val sequence =
      if (skipOnDevice || onDeviceLlmService == null) {
        listOf("Desktop" to desktopLlmService, "Gemini" to geminiLlmService)
      } else {
        listOf(
          "On-Device" to onDeviceLlmService,
          "Desktop" to desktopLlmService,
          "Gemini" to geminiLlmService,
        )
      }

    var success = false
    var lastError: String? = null

    for ((tierName, service) in sequence) {
      try {
        var tierFailed = false
        service.generate(prompt).collect { chunk ->
          if (chunk.error != null) {
            tierFailed = true
            lastError = chunk.error
          } else if (!chunk.isDone) {
            emit(chunk.copy(routingTier = tierName))
          }
        }
        if (!tierFailed) {
          emit(LlmResponseChunk(text = "", isDone = true, routingTier = tierName))
          success = true
          break
        }
      } catch (e: Exception) {
        lastError = e.message ?: "Unknown error"
      }
    }

    if (!success) {
      emit(LlmResponseChunk(text = "", error = lastError ?: "All LLM tiers failed", isDone = true))
    }
  }
}
