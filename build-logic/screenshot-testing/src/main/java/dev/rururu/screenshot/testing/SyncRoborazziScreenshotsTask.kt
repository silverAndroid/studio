package dev.rururu.screenshot.testing

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

abstract class SyncRoborazziScreenshotsTask : Copy() {
  @get:InputDirectory abstract val roborazziOutputDir: DirectoryProperty

  @get:OutputDirectory abstract val screenshotsDir: DirectoryProperty

  init {
    from(roborazziOutputDir)
    into(screenshotsDir)
  }

  @TaskAction
  override fun copy() {
    val screenshotsDirectory = screenshotsDir.get().asFile
    screenshotsDirectory.mkdirs()
    screenshotsDirectory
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

    super.copy()
  }
}
