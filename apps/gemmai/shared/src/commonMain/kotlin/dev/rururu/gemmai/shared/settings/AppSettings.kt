package dev.rururu.gemmai.shared.settings

import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
  val desktopLlmUrl: String = "http://10.0.2.2:11434/v1/chat/completions",
  val desktopModelName: String = "gemma4-12b",
  val geminiApiKey: String = "",
  val geminiModelName: String = "gemini-3.5-flash-preview",
  val onDeviceModelPath: String =
    "hf://NobodyWho/Google_Gemma4-E2B-GGUF/Google_Gemma4-E2B-Q4_K_M.gguf",
)
