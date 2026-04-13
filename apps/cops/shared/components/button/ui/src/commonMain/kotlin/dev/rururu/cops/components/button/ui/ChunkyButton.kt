package dev.rururu.cops.components.button.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.cops.ui.chunkyStyle

@Composable
fun ChunkyButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = COpsTheme.colors.primary,
  contentColor: Color = COpsTheme.colors.onPrimary,
  shape: Shape = RoundedCornerShape(16.dp),
  content: @Composable () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  Box(
    modifier =
      modifier
        .chunkyStyle(isPressed, shape, backgroundColor = containerColor)
        .clickable(
          interactionSource = interactionSource,
          indication = null, // Disables the Material ripple for a solid tactile feel
          onClick = onClick,
        )
        .padding(horizontal = 24.dp, vertical = 16.dp),
    contentAlignment = Alignment.Center,
  ) {
    CompositionLocalProvider(
      LocalContentColor provides contentColor,
      LocalTextStyle provides COpsTheme.typography.buttonChunky,
    ) {
      content()
    }
  }
}

@PreviewLightDark
@Composable
private fun ChunkyButtonPreview() {
  COpsTheme {
    ChunkyButton(onClick = {}, Modifier.padding(8.dp)) { Text(text = "Sign in with Google") }
  }
}
