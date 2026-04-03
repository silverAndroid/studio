package dev.rururu.cops.feature.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Apple
import io.github.jan.supabase.auth.providers.Google
import katana.Inject
import katana.KatanaViewModel
import kotlinx.coroutines.launch

@KatanaViewModel
class AuthViewModel @Inject constructor(private val supabaseClient: SupabaseClient) : ViewModel() {
  fun onGoogleSignInClick() {
    viewModelScope.launch { supabaseClient.auth.signInWith(Google) }
  }

  fun onAppleSignInClick() {
    viewModelScope.launch { supabaseClient.auth.signInWith(Apple) }
  }
}
