package dev.rururu.cops.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

public val AppleIcon: ImageVector by lazy {
  ImageVector.Builder(
      name = "apple",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 22.773f,
      viewportHeight = 22.773f,
    )
    .apply {
      path(fill = SolidColor(Color(0xFF000000))) {
        moveTo(15.769f, 0f)
        horizontalLineToRelative(0.162f)
        curveToRelative(0.13f, 1.606f, -0.483f, 2.806f, -1.228f, 3.675f)
        curveToRelative(-0.731f, 0.863f, -1.732f, 1.7f, -3.351f, 1.573f)
        curveToRelative(-0.108f, -1.583f, 0.506f, -2.694f, 1.25f, -3.561f)
        curveTo(13.292f, 0.879f, 14.557f, 0.16f, 15.769f, 0f)
        close()
        moveTo(20.67f, 16.716f)
        verticalLineToRelative(0.045f)
        curveToRelative(-0.455f, 1.378f, -1.104f, 2.559f, -1.896f, 3.655f)
        curveToRelative(-0.723f, 0.995f, -1.609f, 2.334f, -3.191f, 2.334f)
        curveToRelative(-1.367f, 0f, -2.275f, -0.879f, -3.676f, -0.903f)
        curveToRelative(-1.482f, -0.024f, -2.297f, 0.735f, -3.652f, 0.926f)
        horizontalLineToRelative(-0.462f)
        curveToRelative(-0.995f, -0.144f, -1.798f, -0.932f, -2.383f, -1.642f)
        curveToRelative(-1.725f, -2.098f, -3.058f, -4.808f, -3.306f, -8.276f)
        verticalLineToRelative(-1.019f)
        curveToRelative(0.105f, -2.482f, 1.311f, -4.5f, 2.914f, -5.478f)
        curveToRelative(0.846f, -0.52f, 2.009f, -0.963f, 3.304f, -0.765f)
        curveToRelative(0.555f, 0.086f, 1.122f, 0.276f, 1.619f, 0.464f)
        curveToRelative(0.471f, 0.181f, 1.06f, 0.502f, 1.618f, 0.485f)
        curveToRelative(0.378f, -0.011f, 0.754f, -0.208f, 1.135f, -0.347f)
        curveToRelative(1.116f, -0.403f, 2.21f, -0.865f, 3.652f, -0.648f)
        curveToRelative(1.733f, 0.262f, 2.963f, 1.032f, 3.723f, 2.22f)
        curveToRelative(-1.466f, 0.933f, -2.625f, 2.339f, -2.427f, 4.74f)
        curveToRelative(0.176f, 2.181f, 1.444f, 3.457f, 3.028f, 4.209f)
        close()
      }
    }
    .build()
}
