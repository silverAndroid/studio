package dev.rururu.cops.shared.di.runtime

interface Scope : AutoCloseable {
  override fun close() = Unit
}

object AppRootScope

data class NavEntryScope(val key: Any)

data class ViewModelGroupScope(val key: Any)
