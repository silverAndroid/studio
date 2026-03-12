package dev.rururu.formatters

import kotlin.test.Test
import kotlin.test.assertEquals

class LibsVersionsTomlSorterTest {
  private val sorter = LibsVersionsTomlSorter()

  @Test
  fun `sorts all sections alphabetically and removes blank lines within sections`() {
    val input =
      """
      [versions]
      kotlin = "2.3.0"
      agp = "9.0.0"

      android-compileSdk = "36"

      androidx-core = "1.17.0"

      [libraries]
      kotlin-test = { module = "org.jetbrains.kotlin:kotlin-test", version.ref = "kotlin" }
      androidx-core-ktx = { module = "androidx.core:core-ktx", version.ref = "androidx-core" }

      junit = { module = "junit:junit", version.ref = "junit" }

      [plugins]
      spotless = { id = "com.diffplug.spotless", version.ref = "spotless" }
      androidApplication = { id = "com.android.application", version.ref = "agp" }
      """
        .trimIndent()

    val expected =
      """
      [versions]
      agp = "9.0.0"
      android-compileSdk = "36"
      androidx-core = "1.17.0"
      kotlin = "2.3.0"

      [libraries]
      androidx-core-ktx = { module = "androidx.core:core-ktx", version.ref = "androidx-core" }
      junit = { module = "junit:junit", version.ref = "junit" }
      kotlin-test = { module = "org.jetbrains.kotlin:kotlin-test", version.ref = "kotlin" }

      [plugins]
      androidApplication = { id = "com.android.application", version.ref = "agp" }
      spotless = { id = "com.diffplug.spotless", version.ref = "spotless" }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input).trim())
  }

  @Test
  fun `handles empty groups and preserve one blank line between them`() {
    val input =
      """
      [versions]
      z = "1"
      a = "2"

      [libraries]
      x = "1"
      """
        .trimIndent()

    val expected =
      """
      [versions]
      a = "2"
      z = "1"

      [libraries]
      x = "1"
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input).trim())
  }

  @Test
  fun `handles file without sections`() {
    val input =
      """
      kotlin = "2.3.0"
      agp = "9.0.0"
      """
        .trimIndent()

    val expected =
      """
      agp = "9.0.0"
      kotlin = "2.3.0"
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input).trim())
  }
}
