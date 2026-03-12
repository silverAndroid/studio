plugins {
  // this is necessary to avoid the plugins to be loaded multiple times
  // in each subproject's classloader
  alias(libs.plugins.androidApplication) apply false
  alias(libs.plugins.androidLibrary) apply false
  alias(libs.plugins.composeMultiplatform) apply false
  alias(libs.plugins.composeCompiler) apply false
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.kotlinMultiplatform) apply false
  alias(libs.plugins.ktor) apply false
  alias(libs.plugins.spotless)
}

spotless {
  kotlin {
    target("shared/src/**/*.kt", "composeApp/src/**/*.kt", "server/src/**/*.kt")
    ktlint().customRuleSets(listOf("io.nlopez.compose.rules:ktlint:0.5.6"))
    ktfmt().googleStyle()
  }
  kotlinGradle {
    target("*.gradle.kts", "shared/*.gradle.kts", "composeApp/*.gradle.kts", "server/*.gradle.kts")
    ktlint()
    ktfmt().googleStyle()
  }
  format("markdown") {
    target("*.md", "shared/src/**/*.md", "composeApp/src/**/*.md", "server/src/**/*.md")
    trimTrailingWhitespace()
    leadingTabsToSpaces(2)
    endWithNewline()
  }
}
