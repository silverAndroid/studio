plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.ksp)
}

kotlin {
  android {
    namespace = "dev.rururu.grimoire.shared"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
  }

  listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
    iosTarget.binaries.framework {
      baseName = "GrimoireShared"
      isStatic = true
    }
  }

  sourceSets {
    androidMain.dependencies {
      implementation(libs.compose.uiToolingPreview)

      implementation(libs.androidx.activity.compose)
      implementation(libs.jellyfin)
    }

    commonMain.dependencies {
      implementation(projects.apps.grimoire.feature.auth.ui)
      implementation(projects.apps.grimoire.feature.home.ui)
      implementation(projects.core.katana.core)

      implementation(libs.compose.components.resources)
      implementation(libs.compose.foundation)
      implementation(libs.compose.runtime)
      implementation(libs.compose.ui)
      implementation(libs.compose.uiToolingPreview)

      implementation(libs.androidx.lifecycle.runtimeCompose)
      implementation(libs.androidx.lifecycle.viewmodelCompose)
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
