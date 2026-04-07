plugins {
  alias(libs.plugins.androidApplication)
  alias(libs.plugins.composeCompiler)
}

android {
  namespace = "dev.rururu.cops"
  compileSdk = libs.versions.android.compileSdk.get().toInt()

  defaultConfig {
    applicationId = "dev.rururu.cops"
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
  implementation(projects.apps.cops.composeApp)
  implementation(projects.apps.cops.feature.auth.api)
  implementation(projects.apps.cops.feature.auth.impl)
  implementation(projects.apps.cops.feature.home.api)
  implementation(projects.core.katana.core)
  implementation(projects.core.navigation.api)

  implementation(libs.compose.material3)

  implementation(project.dependencies.platform(libs.supabase.bom))
  implementation(libs.supabase.auth)

  implementation(libs.androidx.activity.compose)

  debugImplementation(libs.compose.uiTooling)
}
