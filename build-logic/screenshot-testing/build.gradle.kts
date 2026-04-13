plugins {
  `kotlin-dsl`
  alias(libs.plugins.kotlinJvm)
}

gradlePlugin {
  plugins {
    create("ScreenshotTesting") {
      id = "dev.rururu.screenshotTesting"
      implementationClass = "dev.rururu.screenshot.testing.ScreenshotTestingPlugin"
    }
  }
}

dependencies {
  implementation(libs.kotlinx.coroutines.core)

  testImplementation(libs.kotlin.test)
}
