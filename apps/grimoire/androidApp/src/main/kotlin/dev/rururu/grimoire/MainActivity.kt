package dev.rururu.grimoire

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.rururu.grimoire.feature.auth.api.AuthRoute
import katana.generated.Katana_GrimoireApp

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent { Katana_GrimoireApp(initialBackStack = arrayOf(AuthRoute)) }
  }
}
