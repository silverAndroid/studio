plugins {
  alias(libs.plugins.kotlinJvm)
  alias(libs.plugins.kotlinSerialization)
  alias(libs.plugins.ktor)
}

application { mainClass.set("dev.rururu.symphony.server.ApplicationKt") }

dependencies {
  implementation("io.ktor:ktor-serialization-kotlinx-json:3.3.3")
  implementation("io.ktor:ktor-server-content-negotiation:3.3.3")
  implementation("io.ktor:ktor-server-cors:3.3.3")
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.ktor.client)
  implementation(libs.ktor.serverCore)
  implementation(libs.ktor.serverNetty)
  implementation(libs.logback)

  testImplementation(libs.kotest.assertions.core)
  testImplementation(libs.kotest.property)
  testImplementation(libs.kotest.runner.junit5)
  testImplementation(libs.ktor.serverTestHost)
}

tasks.withType<Test> { useJUnitPlatform() }
