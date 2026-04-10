package dev.rururu.screenshot.testing

import org.gradle.api.Plugin
import org.gradle.api.Project

class ScreenshotTestingPlugin : Plugin<Project> {
  override fun apply(project: Project) {
    // No-op plugin to expose screenshot testing task types.
  }
}
