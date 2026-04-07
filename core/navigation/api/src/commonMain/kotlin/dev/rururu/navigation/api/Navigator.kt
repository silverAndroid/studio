package dev.rururu.navigation.api

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

interface Navigator {
  fun navigate(route: AppRoute)

  fun replace(route: AppRoute)

  fun pop(): Boolean

  fun interface Factory {
    fun create(backStack: NavBackStack<NavKey>): Navigator
  }
}
