package dev.rururu.grimoire.feature.auth.ui

import androidx.compose.foundation.text.input.TextFieldState
import dev.rururu.forms.AsyncValidationGate
import dev.rururu.forms.BuiltInValidators
import dev.rururu.forms.FieldParser
import dev.rururu.forms.FormError
import dev.rururu.forms.Validator
import dev.rururu.forms.clearValidation
import dev.rururu.forms.defaultStringParser
import dev.rururu.forms.markChanged
import dev.rururu.forms.parse
import dev.rururu.forms.validateFirstError
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DEBOUNCE_DURATION = 300.milliseconds

class AuthFormDelegate(
  private val scope: CoroutineScope,
  private val reduce: (AuthUiState.() -> AuthUiState) -> Unit,
  private val currentState: () -> AuthUiState,
) {
  private val endpointValidationGate = AsyncValidationGate()
  private var endpointDebounceJob: Job? = null

  private val endpointSyncValidators: List<Validator<String>> =
    listOf(
      BuiltInValidators.required("Server endpoint is required"),
      BuiltInValidators.pattern(
        regex = Regex("^https?://.+"),
        message = "Must start with http:// or https://",
      ),
    )

  private val emailSyncValidators: List<Validator<String>> =
    listOf(
      BuiltInValidators.required("Email is required"),
      BuiltInValidators.email("Please enter a valid email"),
    )

  private val passwordSyncValidators: List<Validator<String>> =
    listOf(
      BuiltInValidators.required("Password is required"),
      BuiltInValidators.minLength(8, "Password must be at least 8 characters"),
    )

  private val trimmedStringParser: FieldParser<TextFieldState, String> = { textState ->
    parse(textState.text.toString(), defaultStringParser(trim = true))
  }
  private val rawStringParser: FieldParser<TextFieldState, String> = { textState ->
    parse(textState.text.toString(), defaultStringParser(trim = false))
  }

  fun onServerEndpointChanged() {
    reduce {
      copy(
        serverEndpoint = serverEndpoint.markChanged().clearValidation().parse(trimmedStringParser),
        globalError = null,
      )
    }

    debounceEndpointValidation()
  }

  fun onEmailChanged(value: String) {
    reduce {
      copy(
        email =
          email
            .copy(input = TextFieldState(value))
            .markChanged()
            .clearValidation()
            .parse(trimmedStringParser),
        globalError = null,
      )
    }

    if (currentState().hasAttemptedSubmit) {
      validateEmail()
    }
  }

  fun onPasswordChanged(value: String) {
    reduce {
      copy(
        password =
          password
            .copy(input = TextFieldState(value))
            .markChanged()
            .clearValidation()
            .parse(rawStringParser),
        globalError = null,
      )
    }

    if (currentState().hasAttemptedSubmit) {
      validatePassword()
    }
  }

  fun parseAll() {
    reduce {
      copy(
        serverEndpoint = serverEndpoint.parse(trimmedStringParser),
        email = email.parse(trimmedStringParser),
        password = password.parse(rawStringParser),
      )
    }
  }

  fun validateSyncAll(): Boolean {
    val current = currentState()

    val endpointError =
      current.serverEndpoint.parseError
        ?: validateFirstError(current.serverEndpoint.value.orEmpty(), endpointSyncValidators)
    val emailError =
      current.email.parseError
        ?: validateFirstError(current.email.value.orEmpty(), emailSyncValidators)
    val passwordError =
      current.password.parseError
        ?: validateFirstError(current.password.value.orEmpty(), passwordSyncValidators)

    reduce {
      copy(
        serverEndpoint = serverEndpoint.copy(error = endpointError),
        email = email.copy(error = emailError),
        password = password.copy(error = passwordError),
      )
    }

    return endpointError != null || emailError != null || passwordError != null
  }

  suspend fun validateEndpointAsync(): FormError? {
    val current = currentState()

    val syncError =
      current.serverEndpoint.parseError
        ?: validateFirstError(current.serverEndpoint.value.orEmpty(), endpointSyncValidators)

    if (syncError != null) {
      reduce { copy(serverEndpoint = serverEndpoint.copy(error = syncError, isValidating = false)) }
      return syncError
    }

    val token = endpointValidationGate.nextToken()
    reduce { copy(serverEndpoint = serverEndpoint.copy(isValidating = true)) }

    val asyncError = endpointReachabilityError(current.serverEndpoint.value.orEmpty())
    if (!endpointValidationGate.isLatest(token)) {
      return null
    }

    reduce { copy(serverEndpoint = serverEndpoint.copy(isValidating = false, error = asyncError)) }
    return asyncError
  }

  private fun validateEmail() {
    val current = currentState()
    val error =
      current.email.parseError
        ?: validateFirstError(current.email.value.orEmpty(), emailSyncValidators)
    reduce { copy(email = email.copy(error = error)) }
  }

  private fun validatePassword() {
    val current = currentState()
    val error =
      current.password.parseError
        ?: validateFirstError(current.password.value.orEmpty(), passwordSyncValidators)
    reduce { copy(password = password.copy(error = error)) }
  }

  private fun debounceEndpointValidation() {
    endpointDebounceJob?.cancel()
    endpointDebounceJob =
      scope.launch {
        delay(DEBOUNCE_DURATION)
        validateEndpointAsync()
      }
  }

  private suspend fun endpointReachabilityError(endpoint: String): FormError? {
    delay(250)
    val lowered = endpoint.lowercase()
    val likelyReachable =
      (endpoint.startsWith("http://") || endpoint.startsWith("https://")) &&
        !lowered.contains("invalid") &&
        !lowered.contains("offline")

    return if (likelyReachable) {
      null
    } else {
      FormError(code = "endpoint_unreachable", message = "Server endpoint is unreachable")
    }
  }
}
