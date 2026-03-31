package dev.rururu.cops

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.rururu.cops.shared.navigation.api.AuthRoute
import katana.generated.Katana_App

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    setContent { Katana_App(AuthRoute) }
  }
}
