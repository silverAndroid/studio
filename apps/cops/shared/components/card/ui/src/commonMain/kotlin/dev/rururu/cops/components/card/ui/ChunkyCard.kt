package dev.rururu.cops.components.card.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.cops.ui.ChunkySurface

@Composable
fun ChunkyCard(
  modifier: Modifier = Modifier,
  backgroundColor: Color = COpsTheme.colors.surface,
  // Cards generally sit higher than buttons, so they default to 8.dp here!
  elevation: Dp = 8.dp,
  shape: Shape = RoundedCornerShape(16.dp),
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  ChunkySurface(
    modifier = modifier,
    containerColor = backgroundColor,
    elevation = elevation,
    shape = shape,
    onClick = onClick,
  ) {
    Column(content = content)
  }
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
