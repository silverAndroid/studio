package dev.rururu.cops.shared.components.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun COpsTheme(
    colors: COpsColors = lightColors(), // You could add darkColors() here later
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalCOpsColors provides colors,
        content = content
    )
}

// Create a singleton object for easy access anywhere in your UI
object COpsTheme {
    val colors: COpsColors
        @Composable
        get() = LocalCOpsColors.current
}