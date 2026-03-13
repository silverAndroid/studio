package dev.rururu.formatters

import com.diffplug.spotless.FormatterFunc
import java.io.Serializable

/**
 * Custom Spotless formatter that sorts dependencies in build.gradle.kts files.
 *
 * Features:
 * - Identifies dependencies blocks (including nested ones in sourceSets).
 * - Groups dependencies by their catalog prefix (e.g., libs.compose, libs.firebase).
 * - Prioritizes projects.* dependencies at the top.
 * - Handles BOMs by placing platform() calls at the top of their respective groups.
 * - Deduplicates dependencies within each block, merging all associated comments.
 * - Separates each group with a blank line for readability.
 */
class BuildGradleDependenciesSorter : FormatterFunc, Serializable {
  override fun apply(content: String): String {
    var result = content

    // Regex to find plugins { ... } blocks (top-level only)
    val pluginsRegex = Regex("""plugins\s*\{""")
    val pluginsMatches = pluginsRegex.findAll(result).toList()
    for (match in pluginsMatches.reversed()) {
      // Check if this plugins block is at top level by counting braces before it
      val precedingText = result.substring(0, match.range.first)
      val openBraces = precedingText.count { it == '{' }
      val closeBraces = precedingText.count { it == '}' }

      // Only process top-level blocks (balanced braces = not nested)
      if (openBraces == closeBraces) {
        val blockStart = match.range.last + 1
        val blockEnd = findClosingBrace(result, blockStart)
        if (blockEnd != -1) {
          val blockContent = result.substring(blockStart, blockEnd)
          val sortedBlock = sortPluginsBlock(blockContent)
          result = result.substring(0, blockStart) + sortedBlock + result.substring(blockEnd)
        }
      }
    }

    // Regex to find dependencies { ... } blocks.
    // Supports: dependencies {, commonMain.dependencies {, val commonMain by getting { dependencies
    // {
    val dependenciesRegex = Regex("""(?:\w+\.)?dependencies\s*\{""")
    val dependenciesMatches = dependenciesRegex.findAll(result).toList()

    // Process blocks in reverse order to maintain correct indices
    for (match in dependenciesMatches.reversed()) {
      val blockStart = match.range.last + 1
      val blockEnd = findClosingBrace(result, blockStart)

      if (blockEnd != -1) {
        val blockContent = result.substring(blockStart, blockEnd)
        val sortedBlock = sortDependenciesBlock(blockContent)
        result = result.substring(0, blockStart) + sortedBlock + result.substring(blockEnd)
      }
    }

    return result
  }

  private fun findClosingBrace(content: String, start: Int): Int {
    var count = 1
    for (i in start until content.length) {
      when (content[i]) {
        '{' -> count++
        '}' -> count--
      }
      if (count == 0) return i
    }
    return -1
  }

  private fun sortDependenciesBlock(content: String): String {
    val rawLines = content.lines()

    // Collect lines preserving comment-dependency associations
    data class Entry(
      val comments: MutableList<String> = mutableListOf(),
      var dependency: String? = null,
    )

    val entries = mutableListOf<Entry>()
    var currentEntry = Entry()
    val trailingComments = mutableListOf<String>()

    for (rawLine in rawLines) {
      val line = rawLine.trim()
      if (line.isBlank()) continue

      if (line.startsWith("//")) {
        // Comment line - add to current entry's comments or trailing comments
        if (currentEntry.dependency == null) {
          currentEntry.comments.add(line)
        } else {
          // Comment after a dependency starts a new entry
          entries.add(currentEntry)
          currentEntry = Entry(comments = mutableListOf(line))
        }
      } else {
        // Dependency line
        if (currentEntry.dependency != null) {
          // Multiple dependencies in a row (shouldn't happen with valid input)
          entries.add(currentEntry)
          currentEntry = Entry()
        }
        currentEntry.dependency = line
        entries.add(currentEntry)
        currentEntry = Entry()
      }
    }

    // Handle any remaining comments at the end
    if (currentEntry.comments.isNotEmpty()) {
      trailingComments.addAll(currentEntry.comments)
    }

    if (entries.isEmpty()) return content

    // Deduplicate entries based on dependency, merging comments
    val dependencyToEntry = mutableMapOf<String, Entry>()

    for (entry in entries) {
      val dep = entry.dependency ?: continue
      if (dep in dependencyToEntry) {
        // Merge comments from duplicate entry
        dependencyToEntry[dep]!!.comments.addAll(entry.comments)
      } else {
        dependencyToEntry[dep] = entry
      }
    }

    val uniqueEntries = dependencyToEntry.values.toList()

    // 1. Identify "real" groups for libs.* (those that have a BOM or are "compose")
    val realGroups =
      uniqueEntries
        .filter { it.dependency?.contains("libs.") == true }
        .mapNotNull { entry ->
          val line = entry.dependency!!
          val accessor = line.substringAfter("libs.").substringBefore(")").substringBefore(" ")
          val prefix = accessor.substringBefore(".")
          val isBom =
            line.contains("platform(") && (line.contains(".bom") || line.contains(".platform"))
          val isCompose = prefix == "compose"
          if (isBom || isCompose) prefix else null
        }
        .toSet()

    // 2. Assign each entry to a group key for sorting
    data class GroupedEntry(val key: String, val entry: Entry)

    val groupedEntries =
      uniqueEntries.map { entry ->
        val line = entry.dependency!!
        val key =
          when {
            line.contains("projects.") -> {
              "00_projects"
            }

            line.startsWith("ksp(") -> {
              "50_ksp"
            }

            line.startsWith("testImplementation(") -> {
              "51_testImplementation"
            }

            line.startsWith("androidTestImplementation(") -> {
              "52_androidTestImplementation"
            }

            line.startsWith("debugImplementation(") -> {
              "53_debugImplementation"
            }

            line.contains("libs.") -> {
              val accessor = line.substringAfter("libs.").substringBefore(")").substringBefore(" ")
              val prefix = accessor.substringBefore(".")
              if (prefix in realGroups) {
                "10_$prefix"
              } else {
                "20_others"
              }
            }

            else -> {
              "20_others"
            }
          }
        GroupedEntry(key, entry)
      }

    // Sort by key, then by dependency within each group (platform() first)
    val sortedEntries =
      groupedEntries.sortedWith { a, b ->
        val keyCompare = a.key.compareTo(b.key)
        if (keyCompare != 0) return@sortedWith keyCompare

        // Same key - prioritize platform() calls
        val aIsPlatform = a.entry.dependency!!.contains("platform(")
        val bIsPlatform = b.entry.dependency!!.contains("platform(")
        when {
          aIsPlatform && !bIsPlatform -> -1
          !aIsPlatform && bIsPlatform -> 1
          else -> a.entry.dependency!!.compareTo(b.entry.dependency!!)
        }
      }

    // Build result lines
    val resultLines = mutableListOf<String>()
    var previousKey: String? = null

    for (groupedEntry in sortedEntries) {
      val (key, entry) = groupedEntry

      // Add blank line between different groups
      if (previousKey != null && key != previousKey) {
        resultLines.add("")
      }
      previousKey = key

      // Add comments before the dependency
      for (comment in entry.comments) {
        resultLines.add(comment)
      }

      // Add the dependency
      resultLines.add(entry.dependency!!)
    }

    // Add trailing comments at the end
    for (comment in trailingComments) {
      if (resultLines.isNotEmpty() && resultLines.last().isNotEmpty()) {
        resultLines.add("")
      }
      resultLines.add(comment)
    }

    // Default indentation; ktfmt will fix this to project style later
    val indentation = "  "
    return "\n" +
      resultLines.joinToString("\n") { if (it.isEmpty()) "" else indentation + it } +
      "\n"
  }

  private fun sortPluginsBlock(content: String): String {
    val rawLines = content.lines()

    // Collect entries preserving comment-plugin associations
    data class Entry(
      val comments: MutableList<String> = mutableListOf(),
      var plugin: String? = null,
    )

    val entries = mutableListOf<Entry>()
    var currentEntry = Entry()
    val trailingComments = mutableListOf<String>()

    for (rawLine in rawLines) {
      val line = rawLine.trim()
      if (line.isBlank()) continue

      if (line.startsWith("//")) {
        // Comment line - add to current entry's comments or trailing comments
        if (currentEntry.plugin == null) {
          currentEntry.comments.add(line)
        } else {
          // Comment after a plugin starts a new entry
          entries.add(currentEntry)
          currentEntry = Entry(comments = mutableListOf(line))
        }
      } else {
        // Plugin line (id(...) or alias(...))
        if (currentEntry.plugin != null) {
          // Multiple plugins in a row (shouldn't happen with valid input)
          entries.add(currentEntry)
          currentEntry = Entry()
        }
        currentEntry.plugin = line
        entries.add(currentEntry)
        currentEntry = Entry()
      }
    }

    // Handle any remaining comments at the end
    if (currentEntry.comments.isNotEmpty()) {
      trailingComments.addAll(currentEntry.comments)
    }

    if (entries.isEmpty()) return content

    // Deduplicate entries based on plugin, merging comments
    val pluginToEntry = mutableMapOf<String, Entry>()

    for (entry in entries) {
      val plugin = entry.plugin ?: continue
      if (plugin in pluginToEntry) {
        // Merge comments from duplicate entry
        pluginToEntry[plugin]!!.comments.addAll(entry.comments)
      } else {
        pluginToEntry[plugin] = entry
      }
    }

    val uniqueEntries = pluginToEntry.values.toList()

    // Extract sortable key from plugin line
    fun extractSortKey(pluginLine: String): String =
      when {
        pluginLine.contains("id(") -> {
          // Extract id value: id("plugin.id") or id("plugin.id") version "x"
          val idMatch = Regex("""id\("([^"]+)"\)""").find(pluginLine)
          idMatch?.groupValues?.get(1) ?: pluginLine
        }

        pluginLine.contains("alias(libs.plugins") -> {
          // Extract alias: alias(libs.plugins.plugin.id)
          val accessor = pluginLine.substringAfter("alias(libs.plugins.").substringBefore(")")
          accessor
        }

        pluginLine.contains("""kotlin("""") -> {
          // Extract kotlin plugin: kotlin("jvm") -> "kotlin.jvm"
          val kotlinMatch = Regex("""kotlin\("([^"]+)"\)""").find(pluginLine)
          "kotlin." + (kotlinMatch?.groupValues?.get(1) ?: pluginLine)
        }

        pluginLine.contains("""kotlin("""") -> {
          // Handle backtick syntax: `kotlin-dsl`
          pluginLine.trim().removeSurrounding("`")
        }

        else -> {
          pluginLine
        }
      }

    // Sort entries by extracted key
    val sortedEntries = uniqueEntries.sortedBy { extractSortKey(it.plugin!!) }

    // Build result lines
    val resultLines = mutableListOf<String>()

    for (entry in sortedEntries) {
      // Add comments before the plugin
      for (comment in entry.comments) {
        resultLines.add(comment)
      }

      // Add the plugin
      resultLines.add(entry.plugin!!)
    }

    // Add trailing comments at the end
    for (comment in trailingComments) {
      if (resultLines.isNotEmpty() && resultLines.last().isNotEmpty()) {
        resultLines.add("")
      }
      resultLines.add(comment)
    }

    val indentation = "  "
    return "\n" +
      resultLines.joinToString("\n") { if (it.isEmpty()) "" else indentation + it } +
      "\n"
  }

  companion object {
    private const val serialVersionUID: Long = 1L
  }
}
