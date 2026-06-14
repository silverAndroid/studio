package dev.rururu.gemmai.shared.ai

interface ClassifierService {
  fun shouldSkipOnDevice(prompt: String): Boolean
}
