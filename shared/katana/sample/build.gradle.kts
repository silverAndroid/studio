plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.multiplatform)
  jacoco
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

kotlin {
  jvm()
  androidTarget()
  iosArm64()
  iosSimulatorArm64()

  sourceSets {
    val commonMain by getting {
      dependencies {
        implementation(libs.compose.foundation)
        implementation(libs.compose.material3)
        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)

        implementation(libs.androidx.lifecycle.viewmodel.compose)
        implementation(libs.kotlinx.coroutines.core)
        implementation(libs.navigation3.ui)
        implementation(project(":core"))
        implementation(project(":library"))
      }
    }

    val commonTest by getting {
      dependencies {
        @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
        implementation(compose.uiTest)
        implementation(kotlin("test"))
        implementation(libs.kotlinx.coroutines.test)
      }
    }
  }
}

android {
  namespace = "katana.sample"
  compileSdk = 36
  defaultConfig {
    applicationId = "katana.sample"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
  }
}

dependencies {
  add("kspAndroid", projects.shared.katana.compiler)
  add("kspCommonMainMetadata", projects.shared.katana.compiler)
  add("kspIosArm64", projects.shared.katana.compiler)
  add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}

// apply(from = "jacoco.gradle.kts")
