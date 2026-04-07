package dev.rururu

sealed interface Loadable<out T> {
  data class Loading<T>(val previous: T? = null) : Loadable<T>

  data class Ready<T>(val value: T) : Loadable<T>

  data class Error<T>(
    val cause: Throwable? = null,
    val message: String? = cause?.message,
    val previous: T? = null,
  ) : Loadable<T>

  companion object {
    fun <T> loading(previous: T? = null): Loadable<T> = Loading(previous)

    fun <T> ready(value: T): Loadable<T> = Ready(value)

    fun <T> error(
      cause: Throwable? = null,
      message: String? = cause?.message,
      previous: T? = null,
    ): Loadable<T> = Error(cause = cause, message = message, previous = previous)
  }
}

val <T> Loadable<T>.dataOrNull: T?
  get() =
    when (this) {
      is Loadable.Loading -> previous
      is Loadable.Ready -> value
      is Loadable.Error -> previous
    }

inline fun <T, R> Loadable<T>.map(transform: (T) -> R): Loadable<R> =
  when (this) {
    is Loadable.Loading -> Loadable.Loading(previous = previous?.let(transform))

    is Loadable.Ready -> Loadable.Ready(value = transform(value))

    is Loadable.Error ->
      Loadable.Error(cause = cause, message = message, previous = previous?.let(transform))
  }
