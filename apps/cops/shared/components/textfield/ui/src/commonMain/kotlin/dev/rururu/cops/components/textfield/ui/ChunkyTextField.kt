package dev.rururu.cops.components.textfield.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.rururu.cops.ui.COpsTheme
import dev.rururu.cops.ui.ChunkySurface

@Composable
fun ChunkyTextField(
  state: TextFieldState,
  modifier: Modifier = Modifier,
  label: String? = null,
  placeholder: String? = null,
  leadingIcon: @Composable (() -> Unit)? = null,
  trailingIcon: @Composable (() -> Unit)? = null,
  isError: Boolean = false,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  singleLine: Boolean = true,
) {
  // Track focus state to give tactile visual feedback when the user taps in
  var isFocused by remember { mutableStateOf(false) }

  // Dynamic coloring based on the neo-brutalist logic
  val backgroundColor =
    when {
      isError || isFocused -> COpsTheme.colors.surface
      else -> COpsTheme.colors.surface.copy(alpha = 0.9f) // Slightly dimmed when idle
    }

  val borderColor =
    if (isError) {
      COpsTheme.colors.error
    } else {
      COpsTheme.colors.border
    }

  Column(modifier = modifier) {
    // Optional floating label above the field
    if (label != null) {
      Text(
        text = label,
        style = COpsTheme.typography.bodyLarge,
        color = COpsTheme.colors.text,
        modifier = Modifier.padding(bottom = 8.dp, start = 4.dp),
      )
    }

    ChunkySurface(
      modifier =
        Modifier.fillMaxWidth().onFocusChanged { isFocused = it.isFocused }, // Update focus state
      elevation = 4.dp, // Standard elevation for inputs
      shape = RoundedCornerShape(16.dp),
      containerColor = backgroundColor,
      borderColor = borderColor,
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Leading Icon Slot
        if (leadingIcon != null) {
          Box(modifier = Modifier.padding(end = 12.dp)) { leadingIcon() }
        }

        // The actual input field
        Box(modifier = Modifier.weight(1f)) {
          BasicTextField(
            state = state,
            textStyle = COpsTheme.typography.bodyLarge.copy(color = COpsTheme.colors.text),
            lineLimits =
              if (singleLine) {
                TextFieldLineLimits.SingleLine
              } else {
                TextFieldLineLimits.Default
              },
            keyboardOptions = keyboardOptions,
            cursorBrush = SolidColor(COpsTheme.colors.primary),
            modifier = Modifier.fillMaxWidth(),
            decorator = { innerTextField ->
              if (state.text.isEmpty() && placeholder != null) {
                Text(
                  text = placeholder,
                  style = COpsTheme.typography.bodyLarge,
                  color = COpsTheme.colors.text.copy(alpha = 0.4f),
                )
              }
              innerTextField()
            },
          )
        }

        // Trailing Icon Slot (e.g., for password visibility toggles or clear buttons)
        if (trailingIcon != null) {
          Box(modifier = Modifier.padding(start = 12.dp)) { trailingIcon() }
        }
      }
    }
  }
}

@PreviewLightDark
@Composable
private fun ChunkyTextFieldPreview() {
  COpsTheme {
    ChunkyTextField(
      state = TextFieldState(""),
      modifier = Modifier.padding(8.dp),
      label = "Email",
      placeholder = "Enter your email",
      isError = false,
      keyboardOptions = KeyboardOptions.Default,
      singleLine = true,
    )
  }
}

@PreviewLightDark
@Composable
private fun ChunkyTextFieldHasTextPreview() {
  COpsTheme {
    ChunkyTextField(
      state = TextFieldState("example@email.com"),
      modifier = Modifier.padding(8.dp),
      label = "Email",
      placeholder = "Enter your email",
      isError = false,
      keyboardOptions = KeyboardOptions.Default,
      singleLine = true,
    )
  }
}

@PreviewLightDark
@Composable
private fun ChunkyTextFieldHasInvalidTextPreview() {
  COpsTheme {
    ChunkyTextField(
      state = TextFieldState("example@email.c"),
      modifier = Modifier.padding(8.dp),
      label = "Email",
      placeholder = "Enter your email",
      isError = true,
      keyboardOptions = KeyboardOptions.Default,
      singleLine = true,
    )
  }
}
