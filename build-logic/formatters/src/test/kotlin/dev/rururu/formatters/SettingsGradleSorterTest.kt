package dev.rururu.formatters

import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsGradleSorterTest {
  private val sorter = SettingsGradleSorter()

  @Test
  fun `sorts modules alphabetically within sections`() {
    val input =
      """
      // App modules
      include(":app-b")
      include(":app-a")

      // Feature modules
      include(":feature-z")
      include(":feature-y")
      """
        .trimIndent()

    val expected =
      """
      // App modules
      include(":app-a")

      include(":app-b")

      // Feature modules
      include(":feature-y")

      include(":feature-z")
      """
        .trimIndent() + "\n"

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `pairs projectDir with include statement`() {
    val input =
      """
      include(":module-b")
      project(":module-b").projectDir = file("path/b")
      include(":module-a")
      project(":module-a").projectDir = file("path/a")
      """
        .trimIndent()

    val expected =
      """
      include(":module-a")

      project(":module-a").projectDir = file("path/a")

      include(":module-b")

      project(":module-b").projectDir = file("path/b")
      """
        .trimIndent() + "\n"

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `deduplicates modules`() {
    val input =
      """
      include(":module-a")
      include(":module-a")
      """
        .trimIndent()

    val expected =
      """
      include(":module-a")
      """
        .trimIndent() + "\n"

    assertEquals(expected, sorter.apply(input))
  }
}
