package dev.rururu.cops.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.rururu.cops.components.button.ui.ChunkyButton
import dev.rururu.cops.components.ui.COpsTheme
import dev.rururu.cops.components.ui.chunkyStyle
import dev.rururu.cops.feature.auth.api.AuthRoute
import dev.rururu.cops.icons.AppleIcon
import dev.rururu.cops.icons.GoogleIcon
import dev.rururu.cops.icons.ImportContactsIcon
import io.github.jan.supabase.compose.auth.composable.GoogleDialogType
import io.github.jan.supabase.compose.auth.composable.rememberSignInWithApple
import io.github.jan.supabase.compose.auth.composable.rememberSignInWithGoogle
import io.github.jan.supabase.compose.auth.composeAuth
import katana.Screen
import katana.katanaViewModel

@Composable
@Screen(navKey = AuthRoute::class)
fun AuthScreen(modifier: Modifier = Modifier, viewModel: AuthViewModel = katanaViewModel()) {
  val appleSignInState =
    viewModel.supabaseClient.composeAuth.rememberSignInWithApple(
      onResult = viewModel::onSignInResult
    )
  val googleSignInState =
    viewModel.supabaseClient.composeAuth.rememberSignInWithGoogle(
      onResult = viewModel::onSignInResult,
      type = GoogleDialogType.BOTTOM_SHEET,
    )

  AuthScreenContent(
    modifier = modifier.safeContentPadding(),
    onGoogleSignInClick = { googleSignInState.startFlow() },
    onAppleSignInClick = { appleSignInState.startFlow() },
  )
}

@Composable
fun AuthScreenContent(
  modifier: Modifier = Modifier,
  onGoogleSignInClick: () -> Unit = {},
  onAppleSignInClick: () -> Unit = {},
) {
  Column(
    modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Box(
        Modifier.chunkyStyle(shadowOffset = 8.dp)
          .background(COpsTheme.colors.primary)
          .padding(32.dp)
          .align(Alignment.CenterHorizontally)
      ) {
        Icon(
          ImportContactsIcon,
          contentDescription = null,
          tint = COpsTheme.colors.onPrimary,
          modifier = Modifier.size(64.dp),
        )
      }
      Spacer(Modifier.height(32.dp))

      Text(
        "SWIPE & COOK",
        style = COpsTheme.typography.h1.copy(fontWeight = FontWeight.Black),
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        "Delicious meals, just a swipe away!",
        style = COpsTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal),
      )
    }

    Column {
      ChunkyButton(
        onClick = onGoogleSignInClick,
        Modifier.fillMaxWidth(),
        containerColor = COpsTheme.colors.background,
        contentColor = COpsTheme.colors.text,
      ) { style, color ->
        Row {
          Icon(GoogleIcon, contentDescription = null, tint = color)
          Spacer(Modifier.width(16.dp))
          Text("Sign in with Google", style = style, color = color)
        }
      }
      Spacer(Modifier.height(8.dp))
      ChunkyButton(
        onClick = onAppleSignInClick,
        Modifier.fillMaxWidth(),
        containerColor = COpsTheme.colors.text,
        contentColor = COpsTheme.colors.surface,
      ) { style, color ->
        Row {
          Icon(AppleIcon, contentDescription = null, tint = color)
          Spacer(Modifier.width(16.dp))
          Text("Sign in with Apple", style = style, color = color)
        }
      }
    }
  }
}

@Preview
@Composable
private fun AuthScreenPreview() {
  COpsTheme { Surface(color = COpsTheme.colors.surface) { AuthScreenContent() } }
}
