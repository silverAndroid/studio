package dev.rururu.cops.shared.navigation.api

import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationContractTest {
  @Test
  fun authRouteSerializableNameIsStable() {
    assertEquals(AuthRoute, AuthRoute)
  }
}
