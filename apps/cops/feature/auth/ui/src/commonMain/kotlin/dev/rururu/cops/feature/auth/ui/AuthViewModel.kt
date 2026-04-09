package dev.rururu.cops.feature.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.rururu.cops.feature.home.api.HomeRoute
import dev.rururu.navigation.api.Navigator
import dev.rururu.snackbar.api.SnackbarChannel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.compose.auth.composable.NativeSignInResult
import katana.Inject
import katana.KatanaViewModel
import kotlinx.coroutines.launch

@KatanaViewModel
class AuthViewModel
@Inject
constructor(
  val supabaseClient: SupabaseClient,
  private val navigator: Navigator,
  private val snackbarChannel: SnackbarChannel,
) : ViewModel() {
  fun onSignInResult(result: NativeSignInResult) {
    println("onSignInResult: $result")
    when (result) {
      is NativeSignInResult.Success -> navigator.replace(HomeRoute)
      is NativeSignInResult.ClosedByUser -> println("Sign-in canceled")
      else -> viewModelScope.launch { snackbarChannel.send("Sign-in failed. Please try again.") }
    }
  }
}
