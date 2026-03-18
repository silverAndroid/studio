package dev.rururu.cops.shared.components.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.chunkyStyle(
    isPressed: Boolean = false,
    shape: Shape = RoundedCornerShape(24.dp),
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    borderWidth: Dp = 2.dp,
    shadowOffset: Dp = 4.dp
): Modifier = composed {
    val backgroundColor = backgroundColor ?: COpsTheme.colors.surface
    val borderColor = borderColor ?: COpsTheme.colors.text

    this
        // Physically push the element down and right when pressed
        .offset(
            x = if (isPressed) shadowOffset else 0.dp,
            y = if (isPressed) shadowOffset else 0.dp
        )
        .drawBehind {
            // Draw the solid drop shadow
            // When pressed, the shadow offset becomes 0 relative to the shifted element,
            // keeping the shadow visually stationary on the screen.
            val currentShadowOffsetPx = if (isPressed) 0f else shadowOffset.toPx()

            translate(left = currentShadowOffsetPx, top = currentShadowOffsetPx) {
                drawOutline(
                    outline = shape.createOutline(size, layoutDirection, this),
                    color = borderColor
                )
            }
        }
        .border(width = borderWidth, color = borderColor, shape = shape)
        .clip(shape)
        .background(backgroundColor)
}