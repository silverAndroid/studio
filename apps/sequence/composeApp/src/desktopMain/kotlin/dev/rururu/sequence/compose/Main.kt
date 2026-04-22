package dev.rururu.sequence.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.rururu.sequence.compose.ai.OllamaService
import dev.rururu.sequence.compose.git.GitService
import dev.rururu.sequence.compose.ui.ThreePaneScaffold
import katana.Inject
import katana.KatanaApp
import katana.KatanaViewModel
import katana.generated.KatanaComponent
import katana.generated.Katana_SequenceApp
import katana.katanaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@KatanaViewModel
class SequenceViewModel @Inject constructor(
    val gitService: GitService,
    val ollamaService: OllamaService
)

@KatanaApp
@Composable
fun SequenceApp() {
  val viewModel: SequenceViewModel = katanaViewModel()
  AppContent(viewModel)
}

@Composable
fun AppContent(
  viewModel: SequenceViewModel,
  modifier: Modifier = Modifier,
) {
  var changedFiles by remember { mutableStateOf<List<String>>(emptyList()) }
  var aiResponse by remember { mutableStateOf("") }
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    withContext(Dispatchers.IO) { changedFiles = viewModel.gitService.getChangedFiles() }
  }

  ThreePaneScaffold(
    modifier = modifier,
    sidebar = {
      Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
          "Changed Files",
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(bottom = 8.dp),
        )
        LazyColumn {
          items(changedFiles) { file -> Text(file, modifier = Modifier.padding(vertical = 4.dp)) }
        }
      }
    },
    mainView = {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Main View (Commit Graph)")
      }
    },
    sidekick = {
      Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
          "Sidekick (Ollama)",
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(bottom = 8.dp),
        )

        Button(
          onClick = {
            aiResponse = ""
            val prompt =
              """
                        Analyze the following changed files and suggest a commit message:
                        ${changedFiles.joinToString("\n")}

                        Rule 1: One logical change per commit
                        Rule 2: Never mix refactoring/formatting with features/fixes
                        Rule 3: Use Conventional Commits (type(scope): description emoji)
                    """
                .trimIndent()

            coroutineScope.launch {
              viewModel.ollamaService
                .generate(prompt)
                .catch { e -> aiResponse += "\nError: ${e.message}" }
                .collect { chunk -> aiResponse += chunk }
            }
          }
        ) {
          Text("Ask Expert Engineer")
        }

        LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
          item { Text(aiResponse) }
        }
      }
    },
  )
}

fun main() = application {
  val windowState = rememberWindowState(placement = WindowPlacement.Floating)

  val component = KatanaComponent()

  Window(onCloseRequest = ::exitApplication, title = "Sequence", state = windowState) {
    Katana_SequenceApp(component)
  }
}
