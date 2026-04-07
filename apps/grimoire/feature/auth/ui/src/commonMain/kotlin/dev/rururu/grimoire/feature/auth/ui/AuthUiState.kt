package dev.rururu.grimoire.feature.auth.ui

import androidx.compose.foundation.text.input.TextFieldState
import dev.rururu.forms.FormError
import dev.rururu.forms.StringFormFieldState
import dev.rururu.forms.stringFormFieldState

data class AuthUiState(
  val serverEndpoint: StringFormFieldState<TextFieldState> = stringFormFieldState(TextFieldState()),
  val email: StringFormFieldState<TextFieldState> = stringFormFieldState(TextFieldState()),
  val password: StringFormFieldState<TextFieldState> = stringFormFieldState(TextFieldState()),
  val globalError: FormError? = null,
  val hasAttemptedSubmit: Boolean = false,
  val isSubmitting: Boolean = false,
)
