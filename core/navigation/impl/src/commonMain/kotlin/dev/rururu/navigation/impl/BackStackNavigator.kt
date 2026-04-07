package dev.rururu.navigation.impl

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.rururu.navigation.api.AppRoute
import dev.rururu.navigation.api.Navigator

internal class BackStackNavigator(private val backStack: NavBackStack<NavKey>) : Navigator {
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
    if (backStack.size <= 1) {
      return false
    }

    backStack.removeAt(backStack.lastIndex)
    return true
  }
}
