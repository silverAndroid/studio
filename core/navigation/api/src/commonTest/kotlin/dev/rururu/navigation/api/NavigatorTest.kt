package dev.rururu.navigation.api

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class NavigatorTest {
  @Test
  fun navigatorBackStackOperationsWork() {
    val backStack = mutableListOf<AppRoute>(TestRoute)
    val navigator: Navigator = TestNavigator(backStack)

    navigator.navigate(TestRoute)
    assertEquals(2, backStack.size)
    assertEquals(TestRoute, backStack.last())

    navigator.replace(TestRoute)
    assertEquals(TestRoute, backStack.last())

    assertTrue(navigator.pop())
    assertFalse(navigator.pop())
  }

  @Test
  fun navigatorFactoryCreatesUsableNavigator() {
    val factory = Navigator.Factory { backStack -> TestBackStackNavigator(backStack) }
    val navigator = factory.create(NavBackStack(TestRoute))

    navigator.navigate(TestRoute)
    assertTrue(navigator.pop())
  }
}

private class TestNavigator(private val backStack: MutableList<AppRoute>) : Navigator {
  override fun navigate(route: AppRoute) {
    backStack += route
  }

  override fun replace(route: AppRoute) {
    if (backStack.isNotEmpty()) {
      backStack.removeAt(backStack.lastIndex)
    }
    backStack += route
  }

  override fun pop(): Boolean {
    if (backStack.size <= 1) return false
    backStack.removeAt(backStack.lastIndex)
    return true
  }
}

private class TestBackStackNavigator(private val backStack: NavBackStack<NavKey>) : Navigator {
  override fun navigate(route: AppRoute) {
    backStack.add(route)
  }

  override fun replace(route: AppRoute) {
    if (backStack.isNotEmpty()) {
      backStack.removeAt(backStack.lastIndex)
    }
    backStack.add(route)
  }

  override fun pop(): Boolean {
    if (backStack.size <= 1) return false
    backStack.removeAt(backStack.lastIndex)
    return true
  }
}

@Serializable @SerialName("test-route") private data object TestRoute : AppRoute
