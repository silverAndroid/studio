package dev.rururu.cops.feature.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.rururu.cops.components.button.ui.ChunkyButton
import dev.rururu.cops.components.button.ui.ChunkyCard
import dev.rururu.cops.components.button.ui.ChunkyIconButton
import dev.rururu.cops.feature.home.api.HomeRoute
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.cops.ui.copy
import dev.rururu.cops.ui.plus
import dev.rururu.icons.AddIcon
import dev.rururu.icons.ArrowForwardIcon
import dev.rururu.icons.RemoveIcon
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
  Scaffold(
    containerColor = COpsTheme.colors.background,
    bottomBar = {
      Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(thickness = 2.dp, color = COpsTheme.colors.border)
        Spacer(Modifier.height(16.dp))
        ChunkyButton(
          onClick = {},
          Modifier.padding(WindowInsets.safeContent.asPaddingValues().copy(top = 0.dp)),
        ) {
          Row {
            Text("HUNGRY? START SWIPING")
            Spacer(Modifier.width(16.dp))
            Icon(ArrowForwardIcon, contentDescription = null)
          }
        }
      }
    },
  ) { insets ->
    Column(modifier.padding(insets + 16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
      Text("My Ingredients", style = COpsTheme.typography.h2)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        IngredientChip(onRemove = {}, ingredient = "Spinach")
        IngredientChip(onRemove = {}, ingredient = "White Rice")
        IngredientChip(onRemove = {}, ingredient = "Bok Choy")
        ChunkyIconButton(onClick = {}, Modifier.padding(0.dp).align(Alignment.CenterVertically)) {
          Icon(AddIcon, contentDescription = null)
        }
      }

      Text("How many are eating?", style = COpsTheme.typography.h2)
      ChunkyCard {
        var numPortions by remember { mutableIntStateOf(1) }

        Row(
          Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Portions", Modifier.weight(1f), style = COpsTheme.typography.bodySmall)
          Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ChunkyIconButton(
              onClick = {},
              containerColor = COpsTheme.colors.background,
              contentColor = COpsTheme.colors.text,
            ) {
              Icon(RemoveIcon, contentDescription = null)
            }
            Text(numPortions.toString(), style = COpsTheme.typography.bodyLarge)
            ChunkyIconButton(onClick = {}) { Icon(AddIcon, contentDescription = null) }
          }
        }
      }
    }
  }
}

@PreviewLightDark
@Composable
private fun HomeScreenContentPreview() {
  COpsTheme { HomeScreenContent() }
}
