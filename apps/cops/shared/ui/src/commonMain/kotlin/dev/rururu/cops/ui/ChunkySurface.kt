package dev.rururu.cops.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ChunkySurface(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(24.dp),
  containerColor: Color = COpsTheme.colors.surface,
  borderColor: Color = COpsTheme.colors.border,
  borderWidth: Dp = 2.dp,
  elevation: Dp = 4.dp, // This is your Z-index drop shadow!
  onClick: (() -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  // 1. Only track interaction states if this surface is actually clickable
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by
    if (onClick != null) {
      interactionSource.collectIsPressedAsState()
    } else {
      remember { mutableStateOf(false) }
    }

  // 2. Build the final modifier
  val finalModifier =
    modifier
      // Apply our custom drawing logic (shadows, borders, background)
      .chunkyStyle(
        isPressed = isPressed,
        shape = shape,
        backgroundColor = containerColor,
        borderColor = borderColor,
        borderWidth = borderWidth,
        shadowOffset = elevation,
      )
      .then(
        if (onClick != null) {
          Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
          )
        } else {
          Modifier
        }
      )

  // 3. Render the container
  Box(modifier = finalModifier) { content() }
}
