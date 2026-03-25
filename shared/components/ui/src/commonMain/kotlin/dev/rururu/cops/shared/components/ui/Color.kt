package dev.rururu.cops.shared.components.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.staticCompositionLocalOf

class COpsColors(
    primary: Color,
    onPrimary: Color,
    background: Color,
    surface: Color,
    text: Color,
    muted: Color,
    accent: Color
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
    var muted by mutableStateOf(muted)
        private set
    var accent by mutableStateOf(accent)
        private set
}

// Instantiate your specific hex codes
fun lightColors() = COpsColors(
    primary = Color(0xFFFF5A5F),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFFFF8F0),
    surface = Color(0xFFFFFFFF),
    text = Color(0xFF2B2D42),
    muted = Color(0xFF8D99AE),
    accent = Color(0xFFFFB703)
)


val LocalCOpsColors = staticCompositionLocalOf<COpsColors> {
    error("No COpsColors provided")
}