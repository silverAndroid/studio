plugins {
  `kotlin-dsl`
  alias(libs.plugins.kotlin.jvm)
}

gradlePlugin {
  plugins {
    create("Formatters") {
      id = "dev.rururu.formatters"
      implementationClass = "dev.rururu.formatters.FormattersPlugin"
    }
  }
}

dependencies {
  implementation(libs.spotless)
  implementation(libs.spotless.extra)

  testImplementation(libs.kotlin.test)
}
