package dev.rururu.navigation.impl

import dev.rururu.navigation.api.Navigator
import kotlin.concurrent.Volatile

object NavigatorRuntimeHolder {
  @Volatile private var activeNavigator: Navigator? = null

  fun publish(navigator: Navigator) {
    activeNavigator = navigator
  }

  fun current(): Navigator =
    activeNavigator ?: error("Navigator has not been initialized for this app session yet.")

  fun clear() {
    activeNavigator = null
  }
}
