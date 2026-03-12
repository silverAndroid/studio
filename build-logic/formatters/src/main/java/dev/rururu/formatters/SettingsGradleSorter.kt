package dev.rururu.formatters

import com.diffplug.spotless.FormatterFunc
import java.io.Serializable

/**
 * Custom Spotless formatter that sorts Gradle module declarations alphabetically in
 * settings.gradle.kts.
 *
 * Features:
 * - Sorts all include() statements alphabetically within their sections (App modules, Feature
 *   modules, Common modules, Tools)
 * - Automatically deduplicates module declarations
 * - Matches include() statements with their corresponding project().projectDir lines, even when
 *   they're not adjacent
 * - Handles both modules with project().projectDir lines and standalone includes
 */
class SettingsGradleSorter : FormatterFunc, Serializable {
  override fun apply(content: String): String {
    val lines = content.lines()
    val result = mutableListOf<String>()
    // Collect all includes and project lines in current section
    val includes = mutableListOf<String>()
    val projects = mutableMapOf<String, String>() // module name -> project line

    var i = 0
    while (i < lines.size) {
      val line = lines[i]

      // Check if this is an include() statement
      if (line.trim().startsWith("include(")) {
        includes.add(line)
        // Skip include and any trailing blank lines
        i++
        while (i < lines.size && lines[i].isBlank()) {
          i++
        }
      } else if (line.trim().startsWith("project(") && line.trim().contains(".projectDir")) {
        // Extract module name from project line
        val moduleName =
          line.trim().substringAfter("project(\"").substringBefore("\")").removePrefix(":")
        projects[moduleName] = line
        // Skip project and any trailing blank lines
        i++
        while (i < lines.size && lines[i].isBlank()) {
          i++
        }
      } else if (
        line.trim().startsWith("// App modules") ||
          line.trim().startsWith("// Feature modules") ||
          line.trim().startsWith("// Common modules") ||
          line.trim().startsWith("// Tools")
      ) {
        // Flush and sort accumulated modules before section comment
        flushModules(result, includes, projects)
        // Only add blank line if the previous line is not already blank
        if (result.isNotEmpty() && result.last().isNotBlank()) {
          result.add("")
        }
        result.add(line)
        i++
      } else {
        result.add(line)
        i++
      }
    }

    // Flush any remaining modules at the end
    flushModules(result, includes, projects)

    // Remove trailing empty lines and ensure single newline at end
    while (result.isNotEmpty() && result.last().isBlank()) {
      result.removeAt(result.lastIndex)
    }

    return result.joinToString("\n") + "\n"
  }

  private fun flushModules(
    result: MutableList<String>,
    includes: MutableList<String>,
    projects: MutableMap<String, String>,
  ) {
    if (includes.isEmpty()) return

    // Deduplicate and sort includes
    val sortedIncludes =
      includes.distinct().sortedBy { it.substringAfter("include(\"").substringBefore("\")") }

    sortedIncludes.forEachIndexed { index, inc ->
      val moduleName = inc.substringAfter("include(\"").substringBefore("\")").removePrefix(":")
      val projectLine = projects[moduleName]

      result.add(inc)

      if (projectLine != null) {
        // This module has a project line
        result.add("")
        result.add(projectLine)
      }

      // Add blank line if not the last one
      if (index < sortedIncludes.size - 1) {
        result.add("")
      }
    }

    includes.clear()
    projects.clear()
  }

  companion object {
    private const val serialVersionUID: Long = 4L
  }
}
