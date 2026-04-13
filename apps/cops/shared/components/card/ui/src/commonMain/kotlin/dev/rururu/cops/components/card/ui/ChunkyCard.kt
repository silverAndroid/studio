package dev.rururu.cops.components.card.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.cops.ui.chunkyStyle

@Composable
fun ChunkyCard(
  modifier: Modifier = Modifier,
  backgroundColor: Color = COpsTheme.colors.surface,
  shadowOffset: Dp = 8.dp, // Cards generally use a heavier 8px drop shadow
  shape: Shape = RoundedCornerShape(16.dp),
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by
    if (onClick != null) {
      interactionSource.collectIsPressedAsState()
    } else {
      remember { mutableStateOf(false) }
    }

  Column(
    modifier =
      modifier.chunkyStyle(isPressed, shape, backgroundColor, shadowOffset = shadowOffset).let {
        baseModifier ->
        onClick?.let {
          baseModifier.clickable(
            interactionSource,
            indication = null, // Disables Material ripple for a solid tactile snap
            onClick = onClick,
          )
        } ?: baseModifier
      },
    content = content,
  )
}

@PreviewLightDark
@Composable
private fun ChunkyCardPreview() {
  COpsTheme {
    ChunkyCard(Modifier.padding(16.dp)) {
      Text("Hello World", Modifier.padding(16.dp), style = COpsTheme.typography.bodyLarge)
    }
  }
}
