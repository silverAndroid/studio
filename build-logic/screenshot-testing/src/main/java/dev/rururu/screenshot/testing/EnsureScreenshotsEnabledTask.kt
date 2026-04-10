package dev.rururu.screenshot.testing

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction

abstract class EnsureScreenshotsEnabledTask : DefaultTask() {
  @get:Input abstract val screenshotsEnabled: Property<Boolean>

  @TaskAction
  fun ensureEnabled() {
    if (!screenshotsEnabled.get()) {
      throw GradleException("Screenshots are disabled. Re-run with -PenableScreenshots=true")
    }
  }
}
