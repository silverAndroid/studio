@file:OptIn(ExperimentalRoborazziApi::class)

import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.kotlinSerialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.roborazzi)
}

val enableScreenshots: Provider<Boolean> =
  providers.gradleProperty("enableScreenshots").map { it.toBoolean() }.orElse(false)

kotlin {
  android {
    namespace = "dev.rururu.cops.feature.auth.ui"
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
    commonMain {
      dependencies {
        implementation(projects.apps.cops.feature.auth.api)
        implementation(projects.apps.cops.feature.auth.impl)
        implementation(projects.apps.cops.feature.home.api)
        implementation(projects.apps.cops.shared.components.button.ui)
        implementation(projects.apps.cops.shared.components.ui)
        implementation(projects.core)
        implementation(projects.core.katana.core)
        implementation(projects.core.navigation.api)
        implementation(projects.core.snackbar.api)
        implementation(projects.icons.apple)
        implementation(projects.icons.google)
        implementation(projects.icons.importContacts)

        implementation(libs.compose.components.resources)
        implementation(libs.compose.foundation)
        implementation(libs.compose.material3)
        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)
        implementation(libs.compose.uiToolingPreview)

        implementation(project.dependencies.platform(libs.supabase.bom))
        implementation(libs.supabase.auth)
        implementation(libs.supabase.composeAuth)

        implementation(libs.androidx.lifecycle.viewmodelCompose)
        implementation(libs.ktor.client)
        implementation(libs.navigation3)
      }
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

if (enableScreenshots.get()) {
  roborazzi {
    generateComposePreviewRobolectricTests {
      enable = true
      packages = listOf("dev.rururu.cops.feature.auth.ui")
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
