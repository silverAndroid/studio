package dev.rururu.cops.components.bottomsheet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.rururu.cops.ui.Border
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.cops.ui.border

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChunkyBottomSheet(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  borderColor: Color = COpsTheme.colors.border,
  borderWidth: Dp = 2.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

  ModalBottomSheet(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    sheetState = sheetState,
    containerColor = Color.Transparent,
    shape = sheetShape,
    tonalElevation = 0.dp, // Removes standard Material shadows
    scrimColor = COpsTheme.colors.background.copy(alpha = 0.4f),
    dragHandle = null,
  ) {
    val border = Border(strokeWidth = borderWidth, color = borderColor)
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .border(start = border, end = border, top = border, shape = sheetShape)
          .background(color = COpsTheme.colors.background, shape = sheetShape)
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Spacer(
          modifier =
            Modifier.padding(top = 12.dp)
              .width(36.dp)
              .height(4.dp)
              .background(COpsTheme.colors.muted.copy(alpha = 0.5f), RoundedCornerShape(50))
        )
        Spacer(modifier = Modifier.height(12.dp))
      }

      Column(Modifier.padding(16.dp)) { content() }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@PreviewLightDark
@Composable
private fun ChunkyBottomSheetPreview() {
  COpsTheme { ChunkyBottomSheet(onDismissRequest = {}) { Text("Hello World") } }
}
