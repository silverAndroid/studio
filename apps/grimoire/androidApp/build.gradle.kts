plugins {
  alias(libs.plugins.androidApplication)
  alias(libs.plugins.composeCompiler)
}

android {
  namespace = "dev.rururu.grimoire"
  compileSdk = libs.versions.android.compileSdk.get().toInt()

  defaultConfig {
    applicationId = "dev.rururu.grimoire"
    minSdk = libs.versions.android.minSdk.get().toInt()
    targetSdk = libs.versions.android.targetSdk.get().toInt()
    versionCode = 1
    versionName = "1.0"
  }

  buildTypes { getByName("release") { isMinifyEnabled = false } }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }

  buildFeatures { compose = true }
}

dependencies {
  implementation(projects.apps.grimoire.feature.auth.api)
  implementation(projects.apps.grimoire.feature.auth.impl)
  implementation(projects.apps.grimoire.feature.home.api)
  implementation(projects.apps.grimoire.feature.home.impl)
  implementation(projects.apps.grimoire.shared)
  implementation(projects.apps.grimoire.shared.jellyfin.impl)

  compileOnly(libs.navigation3)
  implementation(libs.androidx.activity.compose)

  debugImplementation(libs.compose.uiTooling)
}
