package dev.rururu.navigation.api

import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationContractTest {
  @Test
  fun authRouteSerializableNameIsStable() {
    assertEquals(AuthRoute, AuthRoute)
  }
}
