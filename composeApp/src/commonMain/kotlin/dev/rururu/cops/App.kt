package dev.rururu.cops

import androidx.compose.runtime.Composable
import dev.rururu.cops.shared.components.ui.COpsTheme
import katana.KatanaApp

@KatanaApp
@Composable
fun App(content: @Composable () -> Unit) {
  COpsTheme { content() }
}
