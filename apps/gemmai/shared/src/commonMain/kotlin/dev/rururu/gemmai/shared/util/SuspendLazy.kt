package dev.rururu.gemmai.shared.util

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SuspendLazy<out T>(private val initializer: suspend () -> T) {
  private val mutex = Mutex()

  @Volatile private var instance: Any? = UNINITIALIZED

  suspend fun getValue(): T {
    val existing = instance
    if (existing !== UNINITIALIZED) {
      @Suppress("UNCHECKED_CAST")
      return existing as T
    }
    return mutex.withLock {
      val existingLock = instance
      if (existingLock !== UNINITIALIZED) {
        @Suppress("UNCHECKED_CAST")
        return existingLock as T
      }
      val newInstance = initializer()
      instance = newInstance
      newInstance
    }
  }

  fun reset() {
    instance = UNINITIALIZED
  }

  companion object {
    private val UNINITIALIZED = Any()
  }
}

fun <T> suspendLazy(initializer: suspend () -> T): SuspendLazy<T> = SuspendLazy(initializer)
