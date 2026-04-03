package dev.rururu.cops

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.rururu.cops.shared.navigation.api.AuthRoute
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.handleDeeplinks
import katana.generated.KatanaComponent
import katana.generated.Katana_App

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

    setContent { Katana_App(component = component, AuthRoute) }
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
