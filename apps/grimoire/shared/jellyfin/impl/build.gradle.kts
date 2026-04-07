plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.ksp)
  alias(libs.plugins.sqldelight)
}

kotlin {
  android {
    namespace = "dev.rururu.grimoire.shared.jellyfin.impl"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
  }

  listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
    iosTarget.binaries.framework {
      baseName = "GrimoireSharedJellyfinImpl"
      isStatic = true
    }
  }

  sourceSets {
    androidMain.dependencies { implementation(libs.sqldelight.android.driver) }

    commonMain.dependencies {
      implementation(projects.apps.grimoire.shared.jellyfin.api)
      implementation(projects.core.katana.core)

      implementation(libs.sqldelight.coroutines.extensions)
      implementation(libs.sqldelight.runtime)
      implementation(libs.store5)
    }

    iosMain.dependencies { implementation(libs.sqldelight.native.driver) }

    commonTest.dependencies { implementation(libs.kotlin.test) }
  }
}

sqldelight {
  databases {
    create("JellyfinStoreDatabase") {
      packageName.set("dev.rururu.grimoire.shared.jellyfin.impl.store.db")
    }
  }
}

dependencies {
  add("kspAndroid", projects.core.katana.compiler)
  add("kspCommonMainMetadata", projects.core.katana.compiler)
  add("kspIosArm64", projects.core.katana.compiler)
  add("kspIosSimulatorArm64", projects.core.katana.compiler)
}
