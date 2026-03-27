package dev.rururu.cops.shared.di.runtime

import kotlin.test.Test
import kotlin.test.assertEquals

private class CountingCloseable : AutoCloseable {
  var closes = 0

  override fun close() {
    closes += 1
  }
}

class ScopeRegistryTest {
  @Test
  fun closesScopeOnce() {
    val registry = ScopeRegistry()
    val closeable = registry.getOrCreate("scope") { CountingCloseable() }

    registry.closeScope("scope")

    assertEquals(1, closeable.closes)
  }
}
