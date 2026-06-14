package dev.rururu.gemmai.shared.ai

import kotlinx.serialization.Serializable

@Serializable
data class LlmResponseChunk(
  val text: String,
  val isDone: Boolean = false,
  val error: String? = null,
  val routingTier: String? = null,
)
