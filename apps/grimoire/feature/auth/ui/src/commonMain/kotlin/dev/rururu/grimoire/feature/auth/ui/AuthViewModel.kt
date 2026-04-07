package dev.rururu.grimoire.feature.auth.ui

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.rururu.forms.FormError
import katana.Inject
import katana.KatanaViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@KatanaViewModel
class AuthViewModel @Inject constructor() : ViewModel() {
  private val _state = MutableStateFlow(AuthUiState())
  val state = _state.asStateFlow()

  private val formDelegate =
    AuthFormDelegate(
      scope = viewModelScope,
      reduce = { reduce -> _state.update { it.reduce() } },
      currentState = { _state.value },
    )

  init {
    viewModelScope.launch {
      snapshotFlow { _state.value.serverEndpoint.input.text }.collect { onServerEndpointChanged() }
    }
  }

  fun onServerEndpointChanged() {
    formDelegate.onServerEndpointChanged()
  }

  fun onEmailChanged(value: String) {
    formDelegate.onEmailChanged(value)
  }

  fun onPasswordChanged(value: String) {
    formDelegate.onPasswordChanged(value)
  }

  fun onSubmit() {
    viewModelScope.launch {
      _state.update { it.copy(hasAttemptedSubmit = true, globalError = null) }

      formDelegate.parseAll()
      val hasSyncErrors = formDelegate.validateSyncAll()
      val endpointAsyncError = formDelegate.validateEndpointAsync()

      if (hasSyncErrors || endpointAsyncError != null) {
        return@launch
      }

      _state.update { it.copy(isSubmitting = true) }
      // Simulate login
      delay(150)

      _state.update {
        it.copy(
          isSubmitting = false,
          globalError = FormError(code = "invalid_login", message = "Invalid login"),
        )
      }
    }
  }
}
