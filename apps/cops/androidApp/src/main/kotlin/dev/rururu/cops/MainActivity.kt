package dev.rururu.cops

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.rururu.cops.feature.auth.api.AuthRoute
import dev.rururu.cops.feature.home.api.HomeRoute
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus
import katana.generated.KatanaComponent
import katana.generated.Katana_COpsApp

class MainActivity : ComponentActivity() {
  lateinit var supabaseClient: SupabaseClient

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    val component = KatanaComponent()
    component.injectAndroidEntry(
      this,
      component.createAndroidEntryExtras(
        applicationContext = applicationContext,
        activityContext = this,
        activity = this,
      ),
    )
    supabaseClient = component.inject(SupabaseClient::class)
    maybeHandleAuthDeeplink(intent)

    val sessionFlow = supabaseClient.auth.sessionStatus
    setContent {
      val authStatus by sessionFlow.collectAsState()

      if (authStatus == SessionStatus.Initializing) {
        CircularProgressIndicator()
      } else {
        Katana_COpsApp(
          component,
          if (authStatus is SessionStatus.Authenticated) {
            HomeRoute
          } else {
            AuthRoute
          },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    maybeHandleAuthDeeplink(intent)
  }

  private fun maybeHandleAuthDeeplink(intent: Intent?) {
    if (intent == null) {
      return
    }

    supabaseClient.handleDeeplinks(intent)
  }
}
