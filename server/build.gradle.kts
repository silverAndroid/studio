plugins {
  application
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.ktor)
}

group = "dev.rururu.cops"

version = "1.0.0"

application {
  mainClass.set("dev.rururu.cops.ApplicationKt")

  val isDevelopment: Boolean = project.ext.has("development")
  applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment")
}

dependencies {
  implementation(projects.shared)

  implementation(libs.ktor.serverCore)
  implementation(libs.ktor.serverNetty)
  implementation(libs.logback)

  testImplementation(libs.kotlin.testJunit)
  testImplementation(libs.ktor.serverTestHost)
}
