package dev.rururu.cops.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

class COpsColors(
  primary: Color,
  onPrimary: Color,
  background: Color,
  surface: Color,
  text: Color,
  border: Color,
  muted: Color,
  accent: Color,
  error: Color,
) {
  var primary by mutableStateOf(primary)
    private set

  var onPrimary by mutableStateOf(onPrimary)
    private set

  var background by mutableStateOf(background)
    private set

  var surface by mutableStateOf(surface)
    private set

  var text by mutableStateOf(text)
    private set

  var border by mutableStateOf(border)
    private set

  var muted by mutableStateOf(muted)
    private set

  var accent by mutableStateOf(accent)
    private set

  var error by mutableStateOf(error)
    private set
}

// Instantiate your specific hex codes
fun lightColors() =
  COpsColors(
    primary = Color(0xFFFFB5157),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFFFF8F0),
    surface = Color(0xFFFFFFFF),
    text = Color(0xFF2B2D42),
    border = Color(0xFF2B2D42),
    muted = Color(0xFF8D99AE),
    accent = Color(0xFFFFB703),
    error = Color(0xFFFF5A5F),
  )

fun darkColors() =
  COpsColors(
    primary = Color(0xFFFF5A5F),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFF1A1C2C),
    surface = Color(0xFF2B2D42),
    text = Color(0xFFF1F1F1),
    border = Color(0xFF000000),
    muted = Color(0xFF8D99AE),
    accent = Color(0xFFFFC300),
    error = Color(0xFFFFB5157),
  )

val LocalCOpsColors = staticCompositionLocalOf<COpsColors> { error("No COpsColors provided") }
