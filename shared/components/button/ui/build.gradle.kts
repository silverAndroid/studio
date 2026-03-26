@file:OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)

import org.gradle.api.provider.Provider
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.roborazzi)
}

val enableScreenshots: Provider<Boolean> =
  providers.gradleProperty("enableScreenshots").map { it.toBoolean() }.orElse(false)

kotlin {
  android {
    namespace = "dev.rururu.cops.shared.components.button.ui"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()

    withHostTest { isIncludeAndroidResources = true }
  }

  iosArm64()
  iosSimulatorArm64()

  jvm()

  js { browser() }

  @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }

  sourceSets {
    androidMain.dependencies { implementation(libs.compose.uiTooling) }

    commonMain.dependencies {
      implementation(projects.shared.components.ui)

      implementation(libs.compose.components.resources)
      implementation(libs.compose.foundation)
      implementation(libs.compose.material3)
      implementation(libs.compose.runtime)
      implementation(libs.compose.ui)
      implementation(libs.compose.uiToolingPreview)
    }
    commonTest.dependencies { implementation(libs.kotlin.test) }

    getByName("androidHostTest").dependencies {
      implementation(libs.compose.uiTestJunit4)

      implementation(libs.androidx.test.core)
      implementation(libs.composablePreviewScanner.android)
      implementation(libs.junit)
      implementation(libs.robolectric)
      implementation(libs.roborazzi.compose)
      implementation(libs.roborazzi.composePreviewScannerSupport)
    }
  }
}

if (enableScreenshots.get()) {
  roborazzi {
    generateComposePreviewRobolectricTests {
      enable = true
      packages = listOf("dev.rururu.cops.shared.components.button.ui")
      robolectricConfig = mapOf("sdk" to "[32]")
      includePrivatePreviews = true
    }
  }

  tasks.register<Copy>("syncRoborazziScreenshots") {
    dependsOn("recordRoborazziAndroidHostTest")

    val screenshotsDir = layout.projectDirectory.dir("screenshots").asFile
    from(layout.buildDirectory.dir("outputs/roborazzi"))
    into(screenshotsDir)

    doFirst {
      screenshotsDir.mkdirs()
      screenshotsDir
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
    }
  }
}
