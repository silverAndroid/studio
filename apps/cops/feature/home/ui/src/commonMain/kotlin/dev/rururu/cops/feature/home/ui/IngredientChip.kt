package dev.rururu.cops.feature.home.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.rururu.cops.components.button.ui.ChunkyButton
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.icons.CloseIcon

@Composable
fun IngredientChip(onRemove: () -> Unit, ingredient: String, modifier: Modifier = Modifier) {
  ChunkyButton(
    onClick = onRemove,
    modifier,
    containerColor = COpsTheme.colors.surface,
    contentColor = COpsTheme.colors.text,
    shape = CircleShape,
  ) {
    Row {
      Text(ingredient)
      Spacer(Modifier.width(16.dp))
      Icon(CloseIcon, contentDescription = null)
    }
  }
}

@PreviewLightDark
@Composable
private fun IngredientChipPreview() {
  COpsTheme { IngredientChip(onRemove = {}, ingredient = "Spinach", Modifier.padding(8.dp)) }
}
