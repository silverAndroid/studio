package dev.rururu.forms

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FormFieldStateTest {
  @Test
  fun default_parser_returns_raw_string() {
    val parsed = parse("  hello  ", defaultStringParser(trim = false))

    assertEquals("  hello  ", parsed.value)
    assertNull(parsed.error)
  }

  @Test
  fun parser_can_trim_string() {
    val parsed = parse("  hello  ", defaultStringParser(trim = true))

    assertEquals("hello", parsed.value)
    assertNull(parsed.error)
  }

  @Test
  fun custom_parser_supports_non_string_values() {
    val parser: FieldParser<String, Int> = {
      it.toIntOrNull()?.let(ParseResult.Companion::success)
        ?: ParseResult.failure("parse_int", "Invalid number")
    }

    val parsed = parse("42", parser)

    assertEquals(42, parsed.value)
    assertNull(parsed.error)
  }

  @Test
  fun mark_changed_sets_dirty_and_touched() {
    val updated = stringFormFieldState("raw").markChanged()

    assertTrue(updated.isDirty)
    assertTrue(updated.isTouched)
  }

  @Test
  fun display_error_prefers_parse_error() {
    val parseError = FormError(code = "parse", message = "parse")
    val validationError = FormError(code = "validation", message = "validation")

    val state = stringFormFieldState("raw").copy(parseError = parseError, error = validationError)

    assertEquals(parseError, state.displayError)
  }

  @Test
  fun built_in_and_custom_validators_work() {
    val required = BuiltInValidators.required()
    val custom =
      Validator<String> { value -> if (value == "ok") null else FormError("custom", "Not ok") }

    val requiredError = validateFirstError("", listOf(required, custom))
    val customError = validateFirstError("bad", listOf(required, custom))
    val success = validateFirstError("ok", listOf(required, custom))

    assertNotNull(requiredError)
    assertEquals("required", requiredError.code)
    assertNotNull(customError)
    assertEquals("custom", customError.code)
    assertNull(success)
  }

  @Test
  fun async_validation_gate_accepts_only_latest_token() {
    val gate = AsyncValidationGate()
    val first = gate.nextToken()
    val second = gate.nextToken()

    assertFalse(gate.isLatest(first))
    assertTrue(gate.isLatest(second))
  }
}
