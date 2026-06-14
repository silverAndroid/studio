package dev.rururu.core.uiModel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface UiModel<UiState, UiCommand, UiEffect> {
  val scope: CoroutineScope
  val uiState: StateFlow<UiState>
  val uiEffects: Flow<UiEffect>

  fun sendCommand(command: UiCommand)
}
