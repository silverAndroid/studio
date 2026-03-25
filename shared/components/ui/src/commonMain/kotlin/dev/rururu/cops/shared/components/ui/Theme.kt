package dev.rururu.cops.shared.components.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun COpsTheme(
    colors: COpsColors = lightColors(), // You could add darkColors() here later
    content: @Composable () -> Unit,
) {
  val typography = COpsTypography()

  CompositionLocalProvider(
      LocalCOpsColors provides colors,
      LocalCOpsTypography provides typography,
      content = content,
  )
}

// Create a singleton object for easy access anywhere in your UI
object COpsTheme {
  val colors: COpsColors
    @Composable get() = LocalCOpsColors.current

  val typography: COpsTypography
    @Composable get() = LocalCOpsTypography.current
}
