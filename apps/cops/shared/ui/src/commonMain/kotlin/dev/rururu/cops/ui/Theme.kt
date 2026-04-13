package dev.rururu.cops.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember

@Composable
fun COpsTheme(isDarkMode: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  val typography = COpsTypography()
  val colors =
    remember(isDarkMode) {
      if (isDarkMode) {
        darkColors()
      } else {
        lightColors()
      }
    }

  CompositionLocalProvider(
    LocalCOpsColors provides colors,
    LocalCOpsTypography provides typography,
    LocalContentColor provides colors.text,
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
