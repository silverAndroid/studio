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
    androidMain {
      dependencies {
        implementation(libs.androidx.credentials)
        implementation(libs.androidx.credentials.playServicesAuth)
      }
    }

    commonMain {
      dependencies {
        implementation(projects.apps.cops.feature.auth.api)
        implementation(projects.core.katana.core)

        implementation(project.dependencies.platform(libs.supabase.bom))
        implementation(libs.supabase.auth)
        implementation(libs.supabase.composeAuth)

        implementation(libs.androidx.lifecycle.runtimeCompose)
        implementation(libs.androidx.lifecycle.viewmodelCompose)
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
