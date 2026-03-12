package dev.rururu.generators

enum class SubmoduleType {
  API,
  IMPL,
  UI;

  override fun toString(): String = name.lowercase()
}
