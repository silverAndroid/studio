import com.diffplug.spotless.FormatterStep
import dev.rururu.formatters.BuildGradleDependenciesSorter
import dev.rururu.formatters.LibsVersionsTomlSorter
import dev.rururu.formatters.SettingsGradleSorter
import dev.rururu.generators.AppGeneratorTask
import dev.rururu.generators.ModuleGeneratorTask
import dev.rururu.screenshot.testing.EnsureScreenshotsEnabledTask

plugins {
  // this is necessary to avoid the plugins to be loaded multiple times
  // in each subproject's classloader
  alias(libs.plugins.androidApplication) apply false
  alias(libs.plugins.androidLibrary) apply false
  alias(libs.plugins.composeCompiler) apply false
  alias(libs.plugins.composeMultiplatform) apply false
  id("dev.rururu.formatters")
  id("dev.rururu.generators")
  id("dev.rururu.screenshotTesting")
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.kotlinMultiplatform) apply false
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.ktor) apply false
  alias(libs.plugins.roborazzi) apply false
  alias(libs.plugins.spotless)
}

spotless {
  kotlin {
    target("**/*.kt")
    targetExclude("**/build/**/*.kt", "**/venv/**/*.kt", "**/.venv/**/*.kt")
    ktlint()
      .customRuleSets(listOf("io.nlopez.compose.rules:ktlint:0.5.6"))
      .editorConfigOverride(
        mapOf(
          "compose_allowed_composition_locals" to
            "LocalCOpsColors,LocalCOpsTypography,LocalKatanaComponent,LocalNavigator"
        )
      )
    ktfmt().googleStyle()
  }
  kotlinGradle {
    target("**/*.gradle.kts")
    targetExclude("**/build/**/*.gradle.kts", "**/venv/**/*.gradle.kts", "**/.venv/**/*.gradle.kts")
    ktlint()
    addStep(
      FormatterStep.create("sortDependencies", BuildGradleDependenciesSorter()) { sorter -> sorter }
    )
    ktfmt().googleStyle()
  }
  format("markdown") {
    target("**/*.md")
    targetExclude("**/venv/**/*.md", "**/.venv/**/*.md")
    trimTrailingWhitespace()
    leadingTabsToSpaces(2)
    endWithNewline()
  }

  format("settingsGradle") {
    target("**/settings.gradle.kts")
    addStep(FormatterStep.create("sortModules", SettingsGradleSorter()) { sorter -> sorter })
  }

  format("libsVersionsToml") {
    target("gradle/libs.versions.toml")
    addStep(FormatterStep.create("sortToml", LibsVersionsTomlSorter()) { sorter -> sorter })
  }
}

tasks.register<ModuleGeneratorTask>("generateModule") {
  moduleType.set(providers.gradleProperty("moduleType"))
  moduleName.set(providers.gradleProperty("moduleName"))
  appName.set(providers.gradleProperty("appName"))
  submodules.set(providers.gradleProperty("submodules").orElse(""))
  dryRun.set(providers.gradleProperty("dryRun").map { it.toBoolean() }.orElse(false))
  iconUrl.set(providers.gradleProperty("iconUrl"))
  autoMirror.set(providers.gradleProperty("autoMirror").map { it.toBoolean() }.orElse(false))
  namespace.set(providers.gradleProperty("namespace"))
}

tasks.register<AppGeneratorTask>("generateApp") {
  appName.set(providers.gradleProperty("appName"))
  template.set(providers.gradleProperty("template"))
  dryRun.set(providers.gradleProperty("dryRun").map { it.toBoolean() }.orElse(false))
}

val installGitHooks by
  tasks.registering(Copy::class) {
    from(file("$rootDir/scripts")) { include("pre-commit", "pre-push") }
    into(file("$rootDir/.git/hooks"))
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
  }

// Ensure hooks are installed when syncing gradle
tasks.register("prepareGitHooks") { dependsOn(installGitHooks) }

subprojects {
  tasks.withType<Test>().configureEach {
    systemProperty("user.language", "en")
    systemProperty("user.country", "US")
    systemProperty("user.timezone", "UTC")
  }
}

val activeAppsProperty = providers.gradleProperty("activeApps").orElse("cops").get()
val isSequenceApp = activeAppsProperty.contains("sequence")

val previewModules =
  listOf(
    ":apps:cops:feature:auth:ui",
    ":apps:cops:shared:components:button:ui",
    ":apps:cops:feature:home:ui",
  )

val screenshotsEnabledProvider =
  providers.gradleProperty("enableScreenshots").map(String::toBoolean).orElse(false)

val checkScreenshotsEnabled by
  tasks.register<EnsureScreenshotsEnabledTask>("checkScreenshotsEnabled") {
    screenshotsEnabled.set(screenshotsEnabledProvider)
  }

tasks.register("verifyScreenshots") {
  if (!isSequenceApp) {
    dependsOn(checkScreenshotsEnabled)
    dependsOn(
      previewModules
        .filter { findProject(it) != null }
        .map { project(it).tasks.getByName("verifyRoborazziAndroidHostTest") }
    )
  } else {
    doFirst { println("Skipping screenshot verification for Sequence app") }
  }
}

if (isSequenceApp) {
  tasks.named("checkScreenshotsEnabled") { enabled = false }
}

tasks.register("recordScreenshots") {
  if (!isSequenceApp) {
    dependsOn(checkScreenshotsEnabled)
    dependsOn(
      previewModules
        .filter { findProject(it) != null }
        .map { project(it).tasks.getByName("syncRoborazziScreenshots") }
    )
  } else {
    doFirst { println("Skipping screenshot recording for Sequence app") }
  }
}
