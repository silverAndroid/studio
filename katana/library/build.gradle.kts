plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.ksp)
}

kotlin {
  jvm()
  android {
    namespace = "katana.core"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
  }
  iosX64()
  iosArm64()
  iosSimulatorArm64()

  sourceSets { commonMain { dependencies { implementation(projects.katana.core) } } }
}

dependencies {
  add("kspAndroid", projects.katana.compiler)
  add("kspCommonMainMetadata", projects.katana.compiler)
  add("kspIosArm64", projects.katana.compiler)
  add("kspIosSimulatorArm64", projects.katana.compiler)
  add("kspJvm", projects.katana.compiler)
}
