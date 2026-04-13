package dev.rururu.cops.ui

import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import kotlin.math.max

/**
 * Border definition can be extended to provide border style or [androidx.compose.ui.graphics.Brush]
 * One more way is make it sealed class and provide different implementations: SolidBorder,
 * DashedBorder etc
 */
data class Border(val strokeWidth: Dp, val color: Color)

@Stable
fun Modifier.border(
  start: Border? = null,
  top: Border? = null,
  end: Border? = null,
  bottom: Border? = null,
  shape: Shape = RectangleShape,
) = drawWithCache {
  val outline = shape.createOutline(size, layoutDirection, this)

  onDrawWithContent {
    drawContent()

    when (outline) {
      is Outline.Rectangle -> drawBorders(start, top, end, bottom)
      is Outline.Rounded -> drawRoundedOutlineBorders(outline, start, top, end, bottom)
      is Outline.Generic -> drawOutlineBorders(outline, start, top, end, bottom)
    }
  }
}

private fun DrawScope.drawBorders(start: Border?, top: Border?, end: Border?, bottom: Border?) {
  start?.let { drawStartBorder(it, shareTop = top != null, shareBottom = bottom != null) }
  top?.let { drawTopBorder(it, shareStart = start != null, shareEnd = end != null) }
  end?.let { drawEndBorder(it, shareTop = top != null, shareBottom = bottom != null) }
  bottom?.let { drawBottomBorder(border = it, shareStart = start != null, shareEnd = end != null) }
}

private fun DrawScope.drawOutlineBorders(
  outline: Outline,
  start: Border?,
  top: Border?,
  end: Border?,
  bottom: Border?,
) {
  top?.let { border ->
    val width = border.strokeWidth.toPx()
    if (width > 0f) {
      clipRect(left = 0f, top = 0f, right = size.width, bottom = width) {
        drawOutline(outline = outline, color = border.color, style = Stroke(width = width * 2f))
      }
    }
  }

  start?.let { border ->
    val width = border.strokeWidth.toPx()
    if (width > 0f) {
      val bottomCut = bottom?.strokeWidth?.toPx() ?: 0f
      clipRect(left = 0f, top = 0f, right = width, bottom = size.height - bottomCut) {
        drawOutline(outline = outline, color = border.color, style = Stroke(width = width * 2f))
      }
    }
  }

  end?.let { border ->
    val width = border.strokeWidth.toPx()
    if (width > 0f) {
      val bottomCut = bottom?.strokeWidth?.toPx() ?: 0f
      clipRect(
        left = size.width - width,
        top = 0f,
        right = size.width,
        bottom = size.height - bottomCut,
      ) {
        drawOutline(outline = outline, color = border.color, style = Stroke(width = width * 2f))
      }
    }
  }

  bottom?.let { border ->
    val width = border.strokeWidth.toPx()
    if (width > 0f) {
      clipRect(left = 0f, top = size.height - width, right = size.width, bottom = size.height) {
        drawOutline(outline = outline, color = border.color, style = Stroke(width = width * 2f))
      }
    }
  }
}

private fun DrawScope.drawRoundedOutlineBorders(
  outline: Outline.Rounded,
  start: Border?,
  top: Border?,
  end: Border?,
  bottom: Border?,
) {
  top?.let { border ->
    val width = border.strokeWidth.toPx()
    if (width > 0f) {
      val topCornerDepth =
        max(outline.roundRect.topLeftCornerRadius.y, outline.roundRect.topRightCornerRadius.y)
      clipRect(left = 0f, top = 0f, right = size.width, bottom = max(width, topCornerDepth)) {
        drawOutline(outline = outline, color = border.color, style = Stroke(width = width * 2f))
      }
    }
  }

  start?.let { border ->
    val width = border.strokeWidth.toPx()
    if (width > 0f) {
      val bottomCut = bottom?.strokeWidth?.toPx() ?: 0f
      clipRect(left = 0f, top = 0f, right = width, bottom = size.height - bottomCut) {
        drawOutline(outline = outline, color = border.color, style = Stroke(width = width * 2f))
      }
    }
  }

  end?.let { border ->
    val width = border.strokeWidth.toPx()
    if (width > 0f) {
      val bottomCut = bottom?.strokeWidth?.toPx() ?: 0f
      clipRect(
        left = size.width - width,
        top = 0f,
        right = size.width,
        bottom = size.height - bottomCut,
      ) {
        drawOutline(outline = outline, color = border.color, style = Stroke(width = width * 2f))
      }
    }
  }

  bottom?.let { border ->
    val width = border.strokeWidth.toPx()
    if (width > 0f) {
      clipRect(left = 0f, top = size.height - width, right = size.width, bottom = size.height) {
        drawOutline(outline = outline, color = border.color, style = Stroke(width = width * 2f))
      }
    }
  }
}

private fun DrawScope.drawTopBorder(
  border: Border,
  shareStart: Boolean = true,
  shareEnd: Boolean = true,
) {
  val strokeWidthPx = border.strokeWidth.toPx()
  if (strokeWidthPx == 0f) {
    return
  }

  drawPath(
    Path().apply {
      moveTo(0f, 0f)
      lineTo(if (shareStart) strokeWidthPx else 0f, strokeWidthPx)
      val width = size.width
      lineTo(if (shareEnd) width - strokeWidthPx else width, strokeWidthPx)
      lineTo(width, 0f)
      close()
    },
    color = border.color,
  )
}

private fun DrawScope.drawBottomBorder(border: Border, shareStart: Boolean, shareEnd: Boolean) {
  val strokeWidthPx = border.strokeWidth.toPx()
  if (strokeWidthPx == 0f) return
  drawPath(
    Path().apply {
      val width = size.width
      val height = size.height
      moveTo(0f, height)
      lineTo(if (shareStart) strokeWidthPx else 0f, height - strokeWidthPx)
      lineTo(if (shareEnd) width - strokeWidthPx else width, height - strokeWidthPx)
      lineTo(width, height)
      close()
    },
    color = border.color,
  )
}

private fun DrawScope.drawStartBorder(
  border: Border,
  shareTop: Boolean = true,
  shareBottom: Boolean = true,
) {
  val strokeWidthPx = border.strokeWidth.toPx()
  if (strokeWidthPx == 0f) return
  drawPath(
    Path().apply {
      moveTo(0f, 0f)
      lineTo(strokeWidthPx, if (shareTop) strokeWidthPx else 0f)
      val height = size.height
      lineTo(strokeWidthPx, if (shareBottom) height - strokeWidthPx else height)
      lineTo(0f, height)
      close()
    },
    color = border.color,
  )
}

private fun DrawScope.drawEndBorder(
  border: Border,
  shareTop: Boolean = true,
  shareBottom: Boolean = true,
) {
  val strokeWidthPx = border.strokeWidth.toPx()
  if (strokeWidthPx == 0f) return
  drawPath(
    Path().apply {
      val width = size.width
      val height = size.height
      moveTo(width, 0f)
      lineTo(width - strokeWidthPx, if (shareTop) strokeWidthPx else 0f)
      lineTo(width - strokeWidthPx, if (shareBottom) height - strokeWidthPx else height)
      lineTo(width, height)
      close()
    },
    color = border.color,
  )
}
