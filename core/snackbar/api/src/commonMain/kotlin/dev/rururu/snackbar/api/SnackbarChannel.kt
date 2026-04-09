package dev.rururu.snackbar.api

import katana.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
interface SnackbarChannel {
  val events: Flow<String>

  suspend fun send(message: String)
}
