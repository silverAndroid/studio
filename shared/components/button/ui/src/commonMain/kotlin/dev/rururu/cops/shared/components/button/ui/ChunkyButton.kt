package dev.rururu.cops.shared.components.button.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.rururu.cops.shared.components.ui.COpsTheme
import dev.rururu.cops.shared.components.ui.chunkyStyle

@Composable
fun ChunkyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = COpsTheme.colors.primary,
    contentColor: Color = COpsTheme.colors.onPrimary,
    content: @Composable (TextStyle, Color) -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  Box(
      modifier =
          modifier
              .chunkyStyle(
                  isPressed = isPressed,
                  shape = RoundedCornerShape(16.dp), // Buttons use 16px, cards use 24px
                  backgroundColor = containerColor,
              )
              .clickable(
                  interactionSource = interactionSource,
                  indication = null, // Disables the Material ripple for a solid tactile feel
                  onClick = onClick,
              )
              .padding(horizontal = 24.dp, vertical = 16.dp),
      contentAlignment = Alignment.Center,
  ) {
    content(COpsTheme.typography.buttonChunky, contentColor)
  }
}

@Preview
@Composable
fun ChunkyButtonPreview() {
  COpsTheme {
    ChunkyButton(onClick = {}) { style, color ->
      Text(text = "Sign in with Google", style = style, color = color)
    }
  }
}
