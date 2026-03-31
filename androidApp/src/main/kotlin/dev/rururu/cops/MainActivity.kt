package dev.rururu.cops

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.rururu.cops.shared.navigation.api.AuthRoute
import io.github.jan.supabase.SupabaseClient
import katana.generated.Katana_App

class MainActivity : ComponentActivity() {
  internal lateinit var supabaseClient: SupabaseClient

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    //    handleAuthDeeplink(intent)

    setContent { Katana_App(AuthRoute) }
  }

  //  override fun onNewIntent(intent: Intent) {
  //    super.onNewIntent(intent)
  //    setIntent(intent)
  //    handleAuthDeeplink(intent)
  //  }
  //
  //  private fun handleAuthDeeplink(intent: Intent?) {
  //    if (intent == null) {
  //      return
  //    }
  //
  //    supabaseClient.handleDeeplinks(intent)
  //  }
}
