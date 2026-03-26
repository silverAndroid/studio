package dev.rururu.cops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import dev.rururu.cops.shared.components.ui.COpsTheme
import dev.rururu.cops.shared.navigation.api.Navigator
import dev.zacsweers.metro.createGraph

@Composable
fun App(modifier: Modifier = Modifier) {
  val graph = remember { createGraph<AppGraph>() }
  val hostConfigProvider = remember { graph.hostConfigProvider }
  val destinationEntryProvider = remember { graph.destinationEntryProvider }
  val navigatorFactory = remember { graph.navigatorFactory }

  val savedStateConfiguration =
    remember(hostConfigProvider) { hostConfigProvider.createSavedStateConfiguration() }
  val backStack = rememberNavBackStack(savedStateConfiguration, hostConfigProvider.startRoute)
  val navigator: Navigator =
    remember(backStack, navigatorFactory) { navigatorFactory.create(backStack) }

  COpsTheme {
    NavDisplay(
      backStack = backStack,
      modifier = modifier,
      onBack = { navigator.pop() },
      entryProvider = { key -> destinationEntryProvider.entryFor(key) },
    )
  }
}

@Preview
@Composable
private fun AppPreview() {
  App()
}
