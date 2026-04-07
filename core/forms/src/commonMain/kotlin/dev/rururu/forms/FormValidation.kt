package dev.rururu.forms

fun interface Validator<T> {
  fun validate(value: T): FormError?
}

fun interface AsyncValidator<T> {
  suspend fun validate(value: T): FormError?
}

fun interface FormValidator<TForm> {
  fun validate(form: TForm): FormError?
}

fun <T> validateFirstError(value: T, validators: Iterable<Validator<T>>): FormError? {
  for (validator in validators) {
    val error = validator.validate(value)
    if (error != null) return error
  }
  return null
}

suspend fun <T> validateFirstErrorAsync(
  value: T,
  validators: Iterable<AsyncValidator<T>>,
): FormError? {
  for (validator in validators) {
    val error = validator.validate(value)
    if (error != null) return error
  }
  return null
}

class AsyncValidationGate {
  private var latestToken: Long = 0

  fun nextToken(): Long {
    latestToken += 1
    return latestToken
  }

  fun isLatest(token: Long): Boolean = token == latestToken
}

object BuiltInValidators {
  fun required(message: String = "Required"): Validator<String> = Validator { value ->
    if (value.isBlank()) FormError(code = "required", message = message) else null
  }

  fun minLength(min: Int, message: String = "Must be at least $min characters"): Validator<String> =
    Validator { value ->
      if (value.length < min) FormError(code = "minLength", message = message) else null
    }

  fun maxLength(max: Int, message: String = "Must be at most $max characters"): Validator<String> =
    Validator { value ->
      if (value.length > max) FormError(code = "maxLength", message = message) else null
    }

  fun pattern(regex: Regex, message: String = "Invalid format"): Validator<String> =
    Validator { value ->
      if (regex.matches(value)) null else FormError(code = "pattern", message = message)
    }

  fun email(message: String = "Invalid email"): Validator<String> {
    val regex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")
    return Validator { value ->
      if (regex.matches(value)) null else FormError(code = "email", message = message)
    }
  }
}
