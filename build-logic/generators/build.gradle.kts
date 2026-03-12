plugins {
  `kotlin-dsl`
  alias(libs.plugins.kotlin.jvm)
}

gradlePlugin {
  plugins {
    create("Generators") {
      id = "dev.rururu.generators"
      implementationClass = "dev.rururu.generators.GeneratorsPlugin"
    }
  }
}

dependencies { testImplementation(libs.kotlin.test) }
