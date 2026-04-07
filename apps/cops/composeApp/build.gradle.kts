import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.kotlinSerialization)
  alias(libs.plugins.ksp)
}

kotlin {
  android {
    namespace = "dev.rururu.cops.compose"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
  }

  listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
    iosTarget.binaries.framework {
      baseName = "ComposeApp"
      isStatic = true
    }
  }

  js {
    browser()
    binaries.executable()
  }

  @OptIn(ExperimentalWasmDsl::class)
  wasmJs {
    browser()
    binaries.executable()
  }

  sourceSets {
    androidMain {
      dependencies {
        implementation(projects.apps.cops.feature.home.impl)

        implementation(libs.compose.uiToolingPreview)

        implementation(libs.androidx.activity.compose)
      }
    }
    commonMain {
      dependencies {
        implementation(projects.apps.cops.feature.auth.impl)
        implementation(projects.apps.cops.feature.auth.ui)
        implementation(projects.apps.cops.feature.home.ui)
        implementation(projects.apps.cops.shared.components.ui)
        implementation(projects.core)
        implementation(projects.core.katana.core)
        implementation(projects.core.navigation.api)
        implementation(projects.core.navigation.impl)
        implementation(projects.core.snackbar.api)
        implementation(projects.core.snackbar.impl)

        implementation(libs.compose.components.resources)
        implementation(libs.compose.foundation)
        implementation(libs.compose.material3)
        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)
        implementation(libs.compose.uiToolingPreview)

        implementation(libs.androidx.lifecycle.runtimeCompose)
        implementation(libs.androidx.lifecycle.viewmodelCompose)
        implementation(libs.navigation3)
      }
    }
    commonTest.dependencies { implementation(libs.kotlin.test) }
  }
}

dependencies {
  add("kspAndroid", projects.core.katana.compiler)
  add("kspCommonMainMetadata", projects.core.katana.compiler)
  add("kspIosArm64", projects.core.katana.compiler)
  add("kspIosSimulatorArm64", projects.core.katana.compiler)
}
