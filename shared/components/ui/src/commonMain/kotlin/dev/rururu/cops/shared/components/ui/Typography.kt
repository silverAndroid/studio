package dev.rururu.cops.shared.components.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cops.shared.components.ui.generated.resources.Nunito_Variable
import cops.shared.components.ui.generated.resources.Res
import cops.shared.components.ui.generated.resources.Rubik_Variable
import org.jetbrains.compose.resources.Font

val Rubik: FontFamily
  @Composable
  get() =
      FontFamily(
          Font(Res.font.Rubik_Variable, FontWeight.Normal),
          Font(Res.font.Rubik_Variable, FontWeight.Medium),
          Font(Res.font.Rubik_Variable, FontWeight.Bold),
          Font(Res.font.Rubik_Variable, FontWeight.ExtraBold),
          Font(Res.font.Rubik_Variable, FontWeight.Black),
      )

val Nunito: FontFamily
  @Composable
  get() =
      FontFamily(
          Font(Res.font.Nunito_Variable, FontWeight.Normal),
          Font(Res.font.Nunito_Variable, FontWeight.Medium),
          Font(Res.font.Nunito_Variable, FontWeight.SemiBold),
          Font(Res.font.Nunito_Variable, FontWeight.Bold),
          Font(Res.font.Nunito_Variable, FontWeight.ExtraBold),
      )

@Composable
fun COpsTypography(): COpsTypography {
    val rubik = Rubik
    val nunito = Nunito

    return remember(rubik, nunito) {
        COpsTypography(
            h1 = TextStyle(
                fontFamily = rubik,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                letterSpacing = (-0.5).sp
            ),
            h2 = TextStyle(
                fontFamily = rubik,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                lineHeight = 32.sp,
                letterSpacing = (-0.5).sp
            ),
            buttonChunky = TextStyle(
                fontFamily = rubik,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                letterSpacing = 1.sp
            ),
            bodyLarge = TextStyle(
                fontFamily = nunito,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                lineHeight = 28.sp
            ),
            bodySmall = TextStyle(
                fontFamily = nunito,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        )
    }
}

data class COpsTypography(
    val h1: TextStyle,
    val h2: TextStyle,
    val buttonChunky: TextStyle,
    val bodyLarge: TextStyle,
    val bodySmall: TextStyle
)

// Provide a dummy/empty fallback for the CompositionLocal
val LocalCOpsTypography = staticCompositionLocalOf<COpsTypography> {
    error("No Typography provided")
}
