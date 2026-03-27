package dev.rururu.cops.shared.di.testing

interface TestComponentOverride {
  fun apply(overrides: MutableMap<String, Any>)
}

class TestComponentBuilder {
  private val overrides = mutableMapOf<String, Any>()

  fun withOverride(key: String, value: Any): TestComponentBuilder {
    overrides[key] = value
    return this
  }

  fun buildOverrides(): Map<String, Any> = overrides.toMap()
}
