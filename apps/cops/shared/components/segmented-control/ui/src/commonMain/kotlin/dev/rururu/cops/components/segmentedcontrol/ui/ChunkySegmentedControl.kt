package dev.rururu.cops.components.segmentedcontrol.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.cops.ui.ChunkySurface
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

data class Option<T : Enum<T>>(val value: T, val label: String)

@Composable
fun <T : Enum<T>> ChunkySegmentedControl(
  options: ImmutableList<Option<T>>,
  onSelectOption: (T) -> Unit,
  modifier: Modifier = Modifier,
  selectedOption: T = options.first().value,
) {
  ChunkySurface(
    modifier =
      modifier.fillMaxWidth().height(56.dp), // A fixed height gives the slider a stable track
    shape = RoundedCornerShape(50),
    elevation = 4.dp,
    containerColor = COpsTheme.colors.surface,
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(6.dp) // The inner gap to protect the outer border
    ) {
      // Calculate how wide the pill should be and where it should move
      val selectedIndex =
        remember(selectedOption) { options.indexOfFirst { it.value == selectedOption } }
      val basePillWidth = maxWidth / options.size
      val targetOffset = basePillWidth * selectedIndex

      // The Physical Slide Animation
      val animatedOffset by
        animateDpAsState(
          targetValue = targetOffset,
          animationSpec =
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
          label = "PillSlide",
        )

      Box(
        modifier =
          Modifier.offset {
              IntOffset(x = animatedOffset.roundToPx(), y = 0)
            } // Moves the pill horizontally
            .width(basePillWidth)
            .fillMaxHeight()
            .background(COpsTheme.colors.primary, RoundedCornerShape(50))
      )

      // 4. LAYER 2: The Clickable Text Row (Drawn on top)
      Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        for (option in options) {
          val isSelected = option == selectedOption

          // Crossfade the text color as the pill slides underneath it
          val textColor by
            animateColorAsState(
              targetValue =
                if (isSelected) Color.White else COpsTheme.colors.text.copy(alpha = 0.7f),
              animationSpec = tween(150),
              label = "TextColor",
            )

          Box(
            modifier =
              Modifier.weight(1f) // Ensures text containers match the pill width perfectly
                .fillMaxHeight()
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { onSelectOption(option.value) },
                ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = option.label,
              style = COpsTheme.typography.bodyLarge,
              fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
              color = textColor,
            )
          }
        }
      }
    }
  }
}

@PreviewLightDark
@Composable
private fun ChunkySegmentedControlPreview() {
  COpsTheme {
    ChunkySegmentedControl(
      options =
        persistentListOf(
          Option(value = TestEnum.A, label = "A"),
          Option(value = TestEnum.B, label = "B"),
          Option(value = TestEnum.C, label = "C"),
        ),
      selectedOption = TestEnum.A,
      onSelectOption = {},
      modifier = Modifier.padding(8.dp),
    )
  }
}

enum class TestEnum {
  A,
  B,
  C,
}
