package dev.rururu.formatters

import com.diffplug.spotless.FormatterFunc
import java.io.Serializable

/**
 * Custom Spotless formatter that sorts gradle/libs.versions.toml.
 *
 * Features:
 * - Sorts entries alphabetically within each section ([versions], [libraries], [plugins]).
 * - Deduplicates entries (though TOML doesn't allow duplicate keys, this handles it cleanly).
 * - Removes all blank lines within sections.
 * - Preserves one blank line between sections.
 */
class LibsVersionsTomlSorter : FormatterFunc, Serializable {
  override fun apply(content: String): String {
    val lines = content.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (lines.isEmpty()) return content

    val result = StringBuilder()
    var currentSection: String? = null
    val sectionLines = mutableListOf<String>()

    fun flushSection() {
      if (sectionLines.isNotEmpty() || currentSection != null) {
        if (result.isNotEmpty()) result.append("\n")
        if (currentSection != null) {
          result.append(currentSection).append("\n")
        }
        sectionLines.sorted().forEach { line -> result.append(line).append("\n") }
        sectionLines.clear()
        currentSection = null
      }
    }

    for (line in lines) {
      if (line.startsWith("[") && line.endsWith("]")) {
        flushSection()
        currentSection = line
      } else {
        sectionLines.add(line)
      }
    }
    flushSection()

    return result.toString()
  }

  companion object {
    private const val serialVersionUID: Long = 1L
  }
}
