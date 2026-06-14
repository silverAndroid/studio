import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.kotlinSerialization)
  alias(libs.plugins.ksp)
}

kotlin {
  android {
    namespace = "dev.rururu.snackbar.impl"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
  }

  iosArm64()
  iosSimulatorArm64()

  js { browser() }

  @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }

  sourceSets {
    commonMain.dependencies {
      implementation(projects.core.snackbar.api)
      implementation(projects.katana.core)

      implementation(libs.kotlinx.coroutines.core)
    }
    commonTest.dependencies { implementation(libs.kotlin.test) }
  }
}

dependencies {
  add("kspAndroid", projects.katana.compiler)
  add("kspCommonMainMetadata", projects.katana.compiler)
  add("kspIosArm64", projects.katana.compiler)
  add("kspIosSimulatorArm64", projects.katana.compiler)
}
