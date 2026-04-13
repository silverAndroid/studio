package dev.rururu.screenshot.testing

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

abstract class SyncRoborazziScreenshotsTask : DefaultTask() {
  @get:InputDirectory abstract val roborazziOutputDir: DirectoryProperty

  @get:OutputDirectory abstract val screenshotsDir: DirectoryProperty

  init {
    doNotTrackState("Roborazzi outputs are volatile during/after test task finalization")
  }

  @TaskAction
  fun sync() {
    val sourceRoot = roborazziOutputDir.get().asFile
    val targetRoot = screenshotsDir.get().asFile

    targetRoot.mkdirs()
    targetRoot
      .resolve(".gitignore")
      .writeText(
        """
        *_actual.png
        *_compare.png
        build.gradle.kts
        /build
        """
          .trimIndent() + "\n"
      )

    if (!sourceRoot.exists()) {
      logger.lifecycle(
        "No Roborazzi output directory found at ${sourceRoot.path}. Nothing to sync."
      )
      return
    }

    val filesToCopy = sourceRoot.walkTopDown().filter { it.isFile }.toList()
    var copiedCount = 0
    var retriedCount = 0
    var skippedCount = 0

    filesToCopy.forEach { sourceFile ->
      val relativePath = sourceFile.relativeTo(sourceRoot).path
      val targetFile = File(targetRoot, relativePath)
      targetFile.parentFile?.mkdirs()

      val copyResult = copyWithRetries(sourceFile, targetFile)
      if (copyResult.success) {
        copiedCount += 1
      } else {
        skippedCount += 1
      }
      if (copyResult.retriesUsed > 0) {
        retriedCount += 1
      }
    }

    logger.lifecycle(
      "Synced Roborazzi screenshots: copied=$copiedCount, retriedOrMissing=$retriedCount, skippedAfterRetry=$skippedCount"
    )
  }

  private fun copyWithRetries(sourceFile: File, targetFile: File): CopyResult {
    var retriesUsed = 0
    while (retriesUsed <= 2) {
      try {
        Files.copy(sourceFile.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        return CopyResult(success = true, retriesUsed = retriesUsed)
      } catch (_: Exception) {
        if (retriesUsed >= 2) {
          logger.warn("Skipping screenshot after 2 retries: ${sourceFile.path}")
          return CopyResult(success = false, retriesUsed = retriesUsed)
        }
        retriesUsed += 1
        runBlocking { delay(150) }
      }
    }
    return CopyResult(success = false, retriesUsed = 2)
  }

  private data class CopyResult(val success: Boolean, val retriesUsed: Int)
}
