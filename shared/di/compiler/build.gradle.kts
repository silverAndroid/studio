plugins { alias(libs.plugins.kotlinJvm) }

dependencies {
  implementation(projects.shared.di.annotations)

  implementation(libs.ksp.symbolProcessingApi)

  testImplementation(libs.kotlin.test)
}
