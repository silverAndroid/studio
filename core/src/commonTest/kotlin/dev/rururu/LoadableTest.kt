package dev.rururu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoadableTest {
  @Test
  fun dataOrNull_returns_previous_for_loading() {
    val state: Loadable<Int> = Loadable.loading(previous = 42)

    assertEquals(42, state.dataOrNull)
  }

  @Test
  fun dataOrNull_returns_value_for_ready() {
    val state: Loadable<Int> = Loadable.ready(7)

    assertEquals(7, state.dataOrNull)
  }

  @Test
  fun dataOrNull_returns_previous_for_error() {
    val state: Loadable<Int> = Loadable.error(message = "boom", previous = 9)

    assertEquals(9, state.dataOrNull)
  }

  @Test
  fun map_transforms_ready_value() {
    val state: Loadable<Int> = Loadable.ready(3)

    val mapped = state.map { "n=$it" }

    assertEquals("n=3", mapped.dataOrNull)
    assertTrue(mapped is Loadable.Ready)
  }

  @Test
  fun map_transforms_previous_on_loading_and_error() {
    val loading: Loadable<Int> = Loadable.loading(previous = 5)
    val error: Loadable<Int> = Loadable.error(message = "nope", previous = 6)

    val mappedLoading = loading.map { it * 10 }
    val mappedError = error.map { it * 10 }

    assertEquals(50, mappedLoading.dataOrNull)
    assertEquals(60, mappedError.dataOrNull)
    assertTrue(mappedLoading is Loadable.Loading)
    assertTrue(mappedError is Loadable.Error)
  }

  @Test
  fun map_keeps_null_previous_for_loading_and_error() {
    val loading: Loadable<Int> = Loadable.loading(previous = null)
    val error: Loadable<Int> = Loadable.error(message = "oops", previous = null)

    val mappedLoading = loading.map { it * 2 }
    val mappedError = error.map { it * 2 }

    assertNull(mappedLoading.dataOrNull)
    assertNull(mappedError.dataOrNull)
  }
}
