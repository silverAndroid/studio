import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.kotlinSerialization)
  alias(libs.plugins.metro)
}

kotlin {
  android {
    namespace = "dev.rururu.cops.shared.navigation.impl"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
  }

  iosArm64()
  iosSimulatorArm64()

  jvm()

  js { browser() }

  @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }

  sourceSets {
    commonMain.dependencies {
      implementation(projects.shared.navigation.api)

      implementation(libs.kotlinx.serialization.core)
      implementation(libs.metro.runtime)
      implementation(libs.navigation3.ui)
    }
    commonTest.dependencies { implementation(libs.kotlin.test) }
  }
}
