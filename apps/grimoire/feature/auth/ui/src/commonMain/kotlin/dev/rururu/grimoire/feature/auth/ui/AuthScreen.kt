package dev.rururu.grimoire.feature.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.rururu.forms.displayError
import dev.rururu.grimoire.feature.auth.api.AuthRoute
import katana.Screen

@Composable
@Screen(AuthRoute::class)
fun AuthScreen(viewModel: AuthViewModel, modifier: Modifier = Modifier) {
  val state by viewModel.state.collectAsState()

  AuthScreenContent(
    state = state,
    onEmailChange = viewModel::onEmailChanged,
    onPasswordChange = viewModel::onPasswordChanged,
    onSubmit = viewModel::onSubmit,
    modifier = modifier,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AuthScreenContent(
  state: AuthUiState,
  onEmailChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onSubmit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(modifier = modifier, topBar = { TopAppBar(title = { Text("Login") }) }) {
    Card(Modifier.padding(it).fillMaxWidth().widthIn(max = 640.dp)) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(8.dp)) {
        OutlinedTextField(
          state.serverEndpoint.input,
          modifier = Modifier.fillMaxWidth(),
          label = { Text("Server URL") },
          isError = state.serverEndpoint.displayError != null,
          supportingText = {
            val error = state.serverEndpoint.displayError
            when {
              state.serverEndpoint.isValidating -> Text("Checking endpoint...")
              error != null -> Text(error.message)
            }
          },
        )

        OutlinedTextField(
          value = state.email.input.text.toString(),
          onValueChange = onEmailChange,
          modifier = Modifier.fillMaxWidth(),
          label = { Text("Email") },
          isError = state.email.displayError != null,
          supportingText = { state.email.displayError?.let { Text(it.message) } },
        )

        OutlinedTextField(
          value = state.password.input.text.toString(),
          onValueChange = onPasswordChange,
          modifier = Modifier.fillMaxWidth(),
          label = { Text("Password") },
          isError = state.password.displayError != null,
          supportingText = { state.password.displayError?.let { Text(it.message) } },
        )

        state.globalError?.let { Text(it.message) }

        Button(
          onClick = onSubmit,
          enabled = !state.isSubmitting && !state.serverEndpoint.isValidating,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (state.isSubmitting) {
            CircularProgressIndicator()
          } else {
            Text("Login")
          }
        }
      }
    }
  }
}
