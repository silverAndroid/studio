package dev.rururu.snackbar.api

import kotlinx.coroutines.flow.Flow

interface SnackbarChannel {
  val events: Flow<String>

  suspend fun send(message: String)
}
