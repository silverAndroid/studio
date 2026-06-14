package dev.rururu.gemmai.shared.ai

import kotlinx.coroutines.flow.Flow

interface LlmService {
  fun generate(prompt: String): Flow<LlmResponseChunk>
}
