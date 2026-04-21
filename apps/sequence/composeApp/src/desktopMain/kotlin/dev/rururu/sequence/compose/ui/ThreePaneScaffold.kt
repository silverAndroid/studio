package dev.rururu.sequence.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import java.awt.Cursor

@Composable
fun ThreePaneScaffold(
  sidebar: @Composable () -> Unit,
  mainView: @Composable () -> Unit,
  sidekick: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  var sidebarWidth by remember { mutableStateOf(250.dp) }
  var sidekickWidth by remember { mutableStateOf(300.dp) }

  Row(modifier = modifier.fillMaxSize()) {
    // Sidebar
    Box(modifier = Modifier.width(sidebarWidth).fillMaxHeight()) { sidebar() }

    // Left Divider
    Divider(
      onDrag = { delta ->
        val newWidth = sidebarWidth + delta.dp
        if (newWidth in 150.dp..400.dp) {
          sidebarWidth = newWidth
        }
      }
    )

    // Main View
    Box(modifier = Modifier.weight(1f).fillMaxHeight()) { mainView() }

    // Right Divider
    Divider(
      onDrag = { delta ->
        val newWidth = sidekickWidth - delta.dp
        if (newWidth in 200.dp..500.dp) {
          sidekickWidth = newWidth
        }
      }
    )

    // Sidekick
    Box(modifier = Modifier.width(sidekickWidth).fillMaxHeight()) { sidekick() }
  }
}

@Composable
private fun Divider(onDrag: (Float) -> Unit) {
  Box(
    modifier =
      Modifier.fillMaxHeight()
        .width(4.dp)
        .background(Color.Gray.copy(alpha = 0.2f))
        .pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR)))
        .pointerInput(Unit) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            onDrag(dragAmount.x)
          }
        }
  )
}
