package dev.rururu.cops.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

public val GoogleIcon: ImageVector by lazy {
  ImageVector.Builder(
      name = "google",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 512f,
      viewportHeight = 512f,
    )
    .apply {
      path(fill = SolidColor(Color(0xFFFBBB00))) {
        moveTo(113.47f, 309.41f)
        lineTo(95.65f, 375.94f)
        lineToRelative(-65.14f, 1.38f)
        curveTo(11.04f, 341.21f, 0f, 299.9f, 0f, 256f)
        curveToRelative(0f, -42.45f, 10.32f, -82.48f, 28.62f, -117.73f)
        horizontalLineToRelative(0.01f)
        lineTo(86.63f, 148.9f)
        lineToRelative(25.4f, 57.64f)
        curveToRelative(-5.32f, 15.5f, -8.22f, 32.14f, -8.22f, 49.46f)
        curveToRelative(0f, 18.79f, 3.41f, 36.8f, 9.65f, 53.41f)
        close()
      }
      path(fill = SolidColor(Color(0xFF518EF8))) {
        moveTo(507.53f, 208.18f)
        curveTo(510.47f, 223.66f, 512f, 239.65f, 512f, 256f)
        curveToRelative(0f, 18.33f, -1.93f, 36.21f, -5.6f, 53.45f)
        curveToRelative(-12.46f, 58.68f, -45.03f, 109.93f, -90.13f, 146.19f)
        lineToRelative(-0.01f, -0.01f)
        lineToRelative(-73.04f, -3.73f)
        lineToRelative(-10.34f, -64.54f)
        curveToRelative(29.93f, -17.55f, 53.32f, -45.03f, 65.65f, -77.91f)
        horizontalLineTo(261.64f)
        verticalLineTo(208.18f)
        horizontalLineToRelative(245.9f)
        close()
      }
      path(fill = SolidColor(Color(0xFF28B446))) {
        moveTo(416.25f, 455.62f)
        lineToRelative(0.01f, 0.01f)
        curveTo(372.4f, 490.9f, 316.67f, 512f, 256f, 512f)
        curveToRelative(-97.49f, 0f, -182.25f, -54.49f, -225.49f, -134.68f)
        lineToRelative(82.96f, -67.91f)
        curveToRelative(21.62f, 57.7f, 77.28f, 98.77f, 142.53f, 98.77f)
        curveToRelative(28.05f, 0f, 54.32f, -7.58f, 76.87f, -20.82f)
        lineToRelative(83.38f, 68.26f)
        close()
      }
      path(fill = SolidColor(Color(0xFFF14336))) {
        moveTo(419.4f, 58.94f)
        lineToRelative(-82.93f, 67.9f)
        curveTo(313.14f, 112.25f, 285.55f, 103.82f, 256f, 103.82f)
        curveToRelative(-66.73f, 0f, -123.43f, 42.96f, -143.96f, 102.72f)
        lineToRelative(-83.4f, -68.28f)
        horizontalLineToRelative(-0.01f)
        curveTo(71.23f, 56.12f, 157.06f, 0f, 256f, 0f)
        curveToRelative(62.12f, 0f, 119.07f, 22.13f, 163.4f, 58.94f)
        close()
      }
    }
    .build()
}
