@file:OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)

import dev.rururu.screenshot.testing.SyncRoborazziScreenshotsTask

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  id("dev.rururu.screenshotTesting")
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.kotlinSerialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.sqldelight)
}

kotlin {
  android {
    namespace = "dev.rururu.gemmai.shared"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()

    withHostTest { isIncludeAndroidResources = true }
  }

  listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
    iosTarget.binaries.framework {
      baseName = "GemmaiShared"
      isStatic = true
    }
  }

  sourceSets {
    androidMain.dependencies {
      implementation(libs.compose.uiToolingPreview)

      implementation(libs.androidx.activity.compose)
      implementation(libs.androidx.datastore)
      implementation(libs.kinference.core)
      // AI & ONNX dependencies
      implementation(libs.nobodywho.android)
      implementation(libs.sqldelight.android.driver)
    }

    commonMain.dependencies {
      implementation(projects.core.uiModel)
      // Projects
      implementation(projects.katana.core)

      implementation(libs.compose.components.resources)
      implementation(libs.compose.foundation)
      implementation(libs.compose.material3)
      implementation(libs.compose.runtime)
      implementation(libs.compose.ui)
      implementation(libs.compose.uiToolingPreview)

      implementation(libs.androidx.lifecycle.runtimeCompose)
      implementation(libs.androidx.lifecycle.viewmodelCompose)
      implementation(libs.ktor.client)
      implementation(libs.okio)
      // Database, DataStore, and Ktor client
      implementation(libs.sqldelight.coroutines.extensions)
      implementation(libs.sqldelight.runtime)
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
  add("kspAndroid", projects.katana.compiler)
  add("kspCommonMainMetadata", projects.katana.compiler)
  add("kspIosArm64", projects.katana.compiler)
  add("kspIosSimulatorArm64", projects.katana.compiler)
}

sqldelight {
  databases { create("GemmaiDatabase") { packageName.set("dev.rururu.gemmai.shared.db") } }
}

roborazzi {
  generateComposePreviewRobolectricTests {
    enable = true
    packages = listOf("dev.rururu.gemmai.shared")
    robolectricConfig = mapOf("sdk" to "[32]")
    includePrivatePreviews = true
  }
}

tasks.register<SyncRoborazziScreenshotsTask>("syncRoborazziScreenshots") {
  dependsOn("recordRoborazziAndroidHostTest")
  roborazziOutputDir.set(layout.buildDirectory.dir("outputs/roborazzi"))
  screenshotsDir.set(layout.projectDirectory.dir("screenshots"))
}
