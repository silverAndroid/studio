plugins {
  `kotlin-dsl`
  alias(libs.plugins.kotlinJvm)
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
