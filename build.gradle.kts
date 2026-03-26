import com.diffplug.spotless.FormatterStep
import dev.rururu.formatters.BuildGradleDependenciesSorter
import dev.rururu.formatters.LibsVersionsTomlSorter
import dev.rururu.formatters.SettingsGradleSorter
import dev.rururu.generators.ModuleGeneratorTask

plugins {
  // this is necessary to avoid the plugins to be loaded multiple times
  // in each subproject's classloader
  alias(libs.plugins.androidApplication) apply false
  alias(libs.plugins.androidLibrary) apply false
  alias(libs.plugins.composeCompiler) apply false
  alias(libs.plugins.composeMultiplatform) apply false
  id("dev.rururu.formatters")
  id("dev.rururu.generators")
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.kotlinMultiplatform) apply false
  alias(libs.plugins.ktor) apply false
  alias(libs.plugins.roborazzi) apply false
  alias(libs.plugins.spotless)
}

spotless {
  kotlin {
    target("**/*.kt")
    targetExclude("**/build/**/*.kt")
    ktlint()
      .customRuleSets(listOf("io.nlopez.compose.rules:ktlint:0.5.6"))
      .editorConfigOverride(
        mapOf("compose_allowed_composition_locals" to "LocalCOpsColors,LocalCOpsTypography")
      )
    ktfmt().googleStyle()
  }
  kotlinGradle {
    target("**/*.gradle.kts")
    ktlint()
    addStep(
      FormatterStep.create("sortDependencies", BuildGradleDependenciesSorter()) { sorter -> sorter }
    )
    ktfmt().googleStyle()
  }
  format("markdown") {
    target("**/*.md")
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
  submodules.set(providers.gradleProperty("submodules").orElse(""))
  dryRun.set(providers.gradleProperty("dryRun").map { it.toBoolean() }.orElse(false))
  iconUrl.set(providers.gradleProperty("iconUrl"))
  autoMirror.set(providers.gradleProperty("autoMirror").map { it.toBoolean() }.orElse(false))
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

  tasks
    .matching { task ->
      val n = task.name.lowercase()
      n.contains("compilekotlinjs") ||
        n.contains("compiletestkotlinjs") ||
        n.contains("compiletstkotlinjs") ||
        n.contains("compilekotlinwasmjs") ||
        n.contains("compiletestkotlinwasmjs") ||
        n.contains("compiletstdevelopmentexecutablekotlinwasmjs") ||
        n.contains("jsbrowsertest") ||
        n.contains("jstest") ||
        n.contains("wasmjsbrowsertest") ||
        n.contains("wasmjstest") ||
        n.contains("kotlinnodejssetup") ||
        n.contains("kotlinwasmnodejssetup") ||
        n.contains("kotlinnpm") ||
        n.contains("kotlinwasmnpm") ||
        n.contains("kotlinyarn") ||
        n.contains("kotlinwasmyarn")
    }
    .configureEach { enabled = false }
}

tasks.register("verifyScreenshots") {
  dependsOn(
    ":feature:auth:ui:verifyRoborazziAndroidHostTest",
    ":shared:components:button:ui:verifyRoborazziAndroidHostTest",
  )
}

tasks.register("recordScreenshots") {
  dependsOn(
    ":feature:auth:ui:syncRoborazziScreenshots",
    ":shared:components:button:ui:syncRoborazziScreenshots",
  )
}
