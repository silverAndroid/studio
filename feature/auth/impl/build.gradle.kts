import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.ksp)
}

kotlin {
  android {
    namespace = "dev.rururu.cops.feature.auth.impl"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
  }

  iosArm64()
  iosSimulatorArm64()

  js { browser() }

  @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }

  sourceSets {
    commonMain.dependencies {
      implementation(projects.feature.auth.api)
      implementation(projects.shared.katana.core)

      implementation(project.dependencies.platform(libs.supabase.bom))
      implementation(libs.supabase.auth)
      implementation(libs.supabase.compose.auth)
    }
    commonTest.dependencies { implementation(libs.kotlin.test) }
  }
}

dependencies {
  add("kspAndroid", projects.shared.katana.compiler)
  add("kspCommonMainMetadata", projects.shared.katana.compiler)
  add("kspIosArm64", projects.shared.katana.compiler)
  add("kspIosSimulatorArm64", projects.shared.katana.compiler)
}
