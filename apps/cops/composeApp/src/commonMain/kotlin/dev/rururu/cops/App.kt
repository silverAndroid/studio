package dev.rururu.cops

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.rururu.cops.components.ui.COpsTheme
import dev.rururu.snackbar.api.SnackbarChannel
import katana.KatanaApp
import katana.katanaInject

@KatanaApp
@Composable
fun COpsApp(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  COpsTheme {
    val snackbarChannel = katanaInject<SnackbarChannel>()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarChannel, snackbarHostState) {
      snackbarChannel.events.collect { message -> snackbarHostState.showSnackbar(message) }
    }

    Scaffold(modifier = modifier, snackbarHost = { SnackbarHost(hostState = snackbarHostState) }) {
      _: PaddingValues ->
      content()
    }
  }
}
