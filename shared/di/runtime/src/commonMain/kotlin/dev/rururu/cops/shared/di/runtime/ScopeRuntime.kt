package dev.rururu.cops.shared.di.runtime

import kotlin.native.concurrent.ThreadLocal

interface ScopedComponent<out S> {
  val scope: S
}

class ScopeRegistry {
  private val instances = mutableMapOf<Any, AutoCloseable>()

  fun <T : AutoCloseable> getOrCreate(key: Any, create: () -> T): T {
    @Suppress("UNCHECKED_CAST")
    return instances.getOrPut(key) { create() } as T
  }

  fun closeScope(key: Any) {
    instances.remove(key)?.close()
  }

  fun closeAll() {
    instances.values.forEach { it.close() }
    instances.clear()
  }
}

@ThreadLocal
object GlobalScopeRegistryHolder {
  val registry = ScopeRegistry()
}
