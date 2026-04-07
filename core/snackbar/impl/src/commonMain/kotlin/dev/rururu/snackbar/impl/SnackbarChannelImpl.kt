package dev.rururu.snackbar.impl

import dev.rururu.snackbar.api.SnackbarChannel
import katana.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

@Inject
class SnackbarChannelImpl @Inject constructor() : SnackbarChannel {
  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)

  override val events: Flow<String> = _events.asSharedFlow()

  override suspend fun send(message: String) {
    _events.emit(message)
  }
}
