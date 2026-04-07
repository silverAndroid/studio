package dev.rururu.forms

data class FormFieldState<TRaw, TInput>(
  val input: TRaw,
  val value: TInput? = null,
  val parseError: FormError? = null,
  val error: FormError? = null,
  val isValidating: Boolean = false,
  val isDirty: Boolean = false,
  val isTouched: Boolean = false,
  val validationToken: Long = 0,
)

typealias StringFormFieldState<TRaw> = FormFieldState<TRaw, String>

val <TRaw, TInput> FormFieldState<TRaw, TInput>.displayError: FormError?
  get() = parseError ?: error

data class ParseResult<T>(val value: T? = null, val error: FormError? = null) {
  val isSuccess: Boolean
    get() = error == null

  companion object {
    fun <T> success(value: T): ParseResult<T> = ParseResult(value = value)

    fun <T> failure(code: String, message: String): ParseResult<T> =
      ParseResult(error = FormError(code, message))
  }
}

typealias FieldParser<TRaw, TInput> = (TRaw) -> ParseResult<TInput>

fun defaultStringParser(trim: Boolean = false): FieldParser<String, String> = { raw ->
  ParseResult.success(if (trim) raw.trim() else raw)
}

fun <TRaw, TInput> parse(raw: TRaw, parser: FieldParser<TRaw, TInput>): ParseResult<TInput> =
  parser(raw)

fun <TRaw, TInput> FormFieldState<TRaw, TInput>.parse(
  parser: FieldParser<TRaw, TInput>
): FormFieldState<TRaw, TInput> {
  val parsed = parser(input)
  return copy(
    value = parsed.value,
    parseError = parsed.error,
    error = if (parsed.error != null) null else error,
  )
}

fun <TRaw, TInput> FormFieldState<TRaw, TInput>.markChanged(): FormFieldState<TRaw, TInput> =
  copy(isDirty = true, isTouched = true)

fun <TRaw, TInput> FormFieldState<TRaw, TInput>.clearValidation(): FormFieldState<TRaw, TInput> =
  copy(error = null, parseError = null, isValidating = false)

fun <TRaw, TInput> FormFieldState<TRaw, TInput>.nextValidationToken():
  FormFieldState<TRaw, TInput> = copy(validationToken = validationToken + 1)

fun <TRaw> stringFormFieldState(input: TRaw): StringFormFieldState<TRaw> =
  FormFieldState(input = input)
