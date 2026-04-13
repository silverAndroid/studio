package dev.rururu.cops.components.button.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.cops.ui.chunkyStyle
import dev.rururu.icons.AddIcon

@Composable
fun ChunkyIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = COpsTheme.colors.primary,
  contentColor: Color = COpsTheme.colors.onPrimary,
  content: @Composable () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  Box(
    modifier =
      modifier
        .chunkyStyle(isPressed, shape = CircleShape, backgroundColor = containerColor)
        .clickable(
          interactionSource = interactionSource,
          indication = null, // Disables the Material ripple for a solid tactile feel
          onClick = onClick,
        )
        .padding(8.dp),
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
private fun ChunkyIconButtonPreview() {
  COpsTheme {
    ChunkyIconButton(onClick = {}, Modifier.padding(8.dp)) {
      Icon(AddIcon, contentDescription = null)
    }
  }
}
