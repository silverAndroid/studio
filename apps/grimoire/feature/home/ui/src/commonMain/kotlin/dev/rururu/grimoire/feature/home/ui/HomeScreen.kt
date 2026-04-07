package dev.rururu.grimoire.feature.home.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.rururu.grimoire.feature.home.api.HomeRoute
import katana.Screen

@Screen(HomeRoute::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel, modifier: Modifier = Modifier) {
  HomeScreenContent(modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreenContent(modifier: Modifier = Modifier) {
  Scaffold(topBar = { TopAppBar(title = { Text("Home") }) }) {}
}
