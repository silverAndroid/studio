@file:OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)

import dev.rururu.screenshot.testing.SyncRoborazziScreenshotsTask
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  id("dev.rururu.screenshotTesting")
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.ksp)
  alias(libs.plugins.roborazzi)
}

kotlin {
  android {
    namespace = "dev.rururu.feature.home.ui"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()

    withHostTest { isIncludeAndroidResources = true }
  }

  iosArm64()
  iosSimulatorArm64()

  js { browser() }

  @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }

  sourceSets {
    androidMain.dependencies { implementation(libs.compose.uiTooling) }
    commonMain.dependencies {
      implementation(projects.apps.cops.feature.home.api)
      implementation(projects.apps.cops.shared.components.button.ui)
      implementation(projects.apps.cops.shared.components.card.ui)
      implementation(projects.apps.cops.shared.ui)
      implementation(projects.core.katana.core)
      implementation(projects.core.navigation.api)
      implementation(projects.core.snackbar.api)
      implementation(projects.core.snackbar.impl)
      implementation(projects.icons.add)
      implementation(projects.icons.arrowForward)
      implementation(projects.icons.close)
      implementation(projects.icons.remove)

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
      implementation(libs.composablePreviewScanner.common)
      implementation(libs.junit)
      implementation(libs.robolectric)
      implementation(libs.roborazzi.compose)
      implementation(libs.roborazzi.composePreviewScannerSupport)
    }
  }
}

dependencies {
  add("kspAndroid", projects.core.katana.compiler)
  add("kspCommonMainMetadata", projects.core.katana.compiler)
  add("kspIosArm64", projects.core.katana.compiler)
  add("kspIosSimulatorArm64", projects.core.katana.compiler)
}

roborazzi {
  generateComposePreviewRobolectricTests {
    enable = true
    packages = listOf("dev.rururu.cops.feature.home.ui")
    robolectricConfig = mapOf("sdk" to "[32]")
    includePrivatePreviews = true
  }
}

tasks.register<SyncRoborazziScreenshotsTask>("syncRoborazziScreenshots") {
  dependsOn("recordRoborazziAndroidHostTest")
  roborazziOutputDir.set(layout.buildDirectory.dir("outputs/roborazzi"))
  screenshotsDir.set(layout.projectDirectory.dir("screenshots"))
}
