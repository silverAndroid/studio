package dev.rururu.cops.feature.home.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.rururu.cops.feature.home.api.HomeRoute
import katana.Screen
import katana.katanaViewModel

@Composable
@Screen(navKey = HomeRoute::class)
fun HomeScreen(modifier: Modifier = Modifier, viewModel: HomeViewModel = katanaViewModel()) {
  HomeScreenContent(modifier)
}

@Suppress("ktlint:compose:modifier-not-used-at-root")
@Composable
fun HomeScreenContent(modifier: Modifier = Modifier) {
  Scaffold { insets -> Column(modifier.padding(insets)) { Text("My Ingredients", COpsTheme) } }
}
