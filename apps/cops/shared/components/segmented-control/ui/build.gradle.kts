import dev.rururu.screenshot.testing.SyncRoborazziScreenshotsTask
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  id("dev.rururu.screenshotTesting")
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.roborazzi)
}

kotlin {
  android {
    namespace = "dev.rururu.cops.components.segmentedcontrol.ui"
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
      implementation(projects.apps.cops.shared.ui)

      implementation(libs.compose.components.resources)
      implementation(libs.compose.foundation)
      implementation(libs.compose.material3)
      implementation(libs.compose.runtime)
      implementation(libs.compose.ui)
      implementation(libs.compose.uiToolingPreview)

      implementation(libs.kotlinx.immutableCollections)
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

roborazzi {
  generateComposePreviewRobolectricTests {
    enable = true
    packages = listOf("dev.rururu.cops.components.segmentedcontrol.ui")
    robolectricConfig = mapOf("sdk" to "[32]")
    includePrivatePreviews = true
  }
}

tasks.register<SyncRoborazziScreenshotsTask>("syncRoborazziScreenshots") {
  dependsOn("recordRoborazziAndroidHostTest")
  roborazziOutputDir.set(layout.buildDirectory.dir("outputs/roborazzi"))
  screenshotsDir.set(layout.projectDirectory.dir("screenshots"))
}
