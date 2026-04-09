plugins {
  alias(libs.plugins.kotlinJvm)
  alias(libs.plugins.kotlinSerialization)
  alias(libs.plugins.ksp)
}

dependencies {
  implementation(projects.core.katana.core)

  implementation(libs.kotlinpoet)
  implementation(libs.kotlinpoet.ksp)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.ksp)
  implementation(libs.ksp.api)

  testImplementation(kotlin("test"))
  testImplementation(libs.kotlin.compile.testing.core)
  testImplementation(libs.kotlin.compile.testing.ksp)
  testImplementation(libs.kotlin.compiler)
  testImplementation(libs.ksp)
  testImplementation(libs.ksp.api)
}
