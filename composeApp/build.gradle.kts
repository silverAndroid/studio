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
        implementation(libs.compose.uiToolingPreview)

        implementation(libs.androidx.activity.compose)
      }
    }
    commonMain {
      kotlin.srcDir(layout.buildDirectory.dir("generated/ksp/metadata/commonMain/kotlin"))
      dependencies {
        implementation(projects.feature.auth.impl)
        implementation(projects.feature.auth.ui)
        implementation(projects.shared)
        implementation(projects.shared.components.ui)
        implementation(projects.shared.di.annotations)
        implementation(projects.shared.di.runtime)
        implementation(projects.shared.navigation.api)
        implementation(projects.shared.navigation.impl)

        implementation(libs.compose.components.resources)
        implementation(libs.compose.foundation)
        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)
        implementation(libs.compose.uiToolingPreview)

        implementation(libs.androidx.lifecycle.runtimeCompose)
        implementation(libs.androidx.lifecycle.viewmodelCompose)
        implementation(libs.navigation3.ui)
      }
    }
    commonTest.dependencies { implementation(libs.kotlin.test) }
  }
}

dependencies { add("kspCommonMainMetadata", projects.shared.di.compiler) }

tasks
  .matching {
    it.name == "kspAndroidMain" ||
      it.name.startsWith("compileKotlin") ||
      it.name == "compileAndroidMain" ||
      it.name == "compileCommonMainKotlinMetadata"
  }
  .configureEach { dependsOn("kspCommonMainKotlinMetadata") }
