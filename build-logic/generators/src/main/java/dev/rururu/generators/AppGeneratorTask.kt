package dev.rururu.generators

import java.io.File
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.ProjectLayout
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

abstract class AppGeneratorTask @Inject constructor(private val layout: ProjectLayout) :
  DefaultTask() {
  @get:Input abstract val appName: Property<String>

  @get:Input abstract val template: Property<String>

  @get:Input @get:Optional abstract val dryRun: Property<Boolean>

  @get:OutputDirectory @get:Optional abstract val outputDirectory: DirectoryProperty

  private lateinit var targetRootDir: File

  @TaskAction
  fun generate() {
    val normalizedAppName = normalizeName(appName.get())
    if (normalizedAppName.isBlank()) {
      throw GradleException(
        "Missing required -PappName=<app>. App generation requires an app name."
      )
    }
    if (!normalizedAppName.matches(Regex("[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*"))) {
      throw GradleException(
        "Invalid app name '$normalizedAppName'. Use letters, numbers, and single hyphens only."
      )
    }

    val selectedTemplate = AppTemplate.valueOf(normalizeTemplateValue(template.get()))
    val isDryRun = dryRun.getOrElse(false)

    val selectedRootDir =
      if (isDryRun) {
        File("/tmp/app_generator")
      } else {
        outputDirectory.orNull?.asFile ?: layout.projectDirectory.asFile
      }
    targetRootDir = selectedRootDir.canonicalFile
    if (targetRootDir.exists() && !targetRootDir.isDirectory) {
      throw GradleException("App generator output is not a directory: ${targetRootDir.path}")
    }
    if (!targetRootDir.exists() && !targetRootDir.mkdirs()) {
      throw GradleException(
        "Could not create app generator output directory: ${targetRootDir.path}"
      )
    }

    when (selectedTemplate) {
      AppTemplate.MOBILE_SHARED -> generateMobileShared(targetRootDir, normalizedAppName)

      AppTemplate.MOBILE_NATIVE -> generateMobileNative(targetRootDir, normalizedAppName)

      AppTemplate.ALL_FRONTENDS_SHARED ->
        generateAllFrontendsShared(targetRootDir, normalizedAppName)

      AppTemplate.ALL_FRONTENDS_NATIVE ->
        generateAllFrontendsNative(targetRootDir, normalizedAppName)

      AppTemplate.ALL_TARGETS -> generateAllTargets(targetRootDir, normalizedAppName)
    }

    generateAppSettings(targetRootDir, normalizedAppName)

    if (isDryRun) {
      println("Generated app scaffolding in dry-run mode at ${targetRootDir.absolutePath}")
      return
    }

    println("Generated app scaffolding for app=$normalizedAppName, template=$selectedTemplate")
  }

  private fun generateMobileShared(rootDir: File, targetAppName: String) {
    generateAndroidApp(rootDir, targetAppName)
    generateSharedCmpModule(rootDir, targetAppName, includeWeb = false)
    generateIosAppShell(rootDir, targetAppName)
  }

  private fun generateMobileNative(rootDir: File, targetAppName: String) {
    generateAndroidApp(rootDir, targetAppName)
    generateSharedBusinessModule(rootDir, targetAppName, includeWeb = false)
    generateIosAppShell(rootDir, targetAppName)
  }

  private fun generateAllFrontendsShared(rootDir: File, targetAppName: String) {
    generateAndroidApp(rootDir, targetAppName)
    generateSharedCmpModule(rootDir, targetAppName, includeWeb = true)
    generateIosAppShell(rootDir, targetAppName)
    generateWebApp(rootDir, targetAppName, sharedUi = true)
  }

  private fun generateAllFrontendsNative(rootDir: File, targetAppName: String) {
    generateAndroidApp(rootDir, targetAppName)
    generateSharedBusinessModule(rootDir, targetAppName, includeWeb = true)
    generateIosAppShell(rootDir, targetAppName)
    generateWebApp(rootDir, targetAppName, sharedUi = false)
  }

  private fun generateAllTargets(rootDir: File, targetAppName: String) {
    generateAllFrontendsShared(rootDir, targetAppName)
    generateServer(rootDir, targetAppName)
  }

  private fun generateAndroidApp(rootDir: File, targetAppName: String) {
    val moduleDir = File(rootDir, "apps/$targetAppName/androidApp")

    writeFile(File(moduleDir, "build.gradle.kts"), androidAppBuildGradle(targetAppName))
    writeFile(File(moduleDir, ".gitignore"), "/build\n")
    writeFile(
      File(moduleDir, "src/main/kotlin/dev/rururu/$targetAppName/MainActivity.kt"),
      mainActivityKt(targetAppName),
    )
  }

  private fun generateSharedCmpModule(rootDir: File, targetAppName: String, includeWeb: Boolean) {
    val moduleDir = File(rootDir, "apps/$targetAppName/shared")

    writeFile(File(moduleDir, "build.gradle.kts"), sharedCmpBuildGradle(targetAppName, includeWeb))
    writeFile(File(moduleDir, ".gitignore"), "/build\n")
    writeFile(
      File(moduleDir, "src/commonMain/kotlin/dev/rururu/$targetAppName/shared/App.kt"),
      sharedCmpAppKt(targetAppName),
    )
  }

  private fun generateSharedBusinessModule(
    rootDir: File,
    targetAppName: String,
    includeWeb: Boolean,
  ) {
    val moduleDir = File(rootDir, "apps/$targetAppName/shared")

    writeFile(File(moduleDir, "build.gradle.kts"), sharedBusinessBuildGradle(includeWeb))
    writeFile(File(moduleDir, ".gitignore"), "/build\n")
    writeFile(
      File(moduleDir, "src/commonMain/kotlin/dev/rururu/$targetAppName/shared/AppState.kt"),
      appStateKt(targetAppName),
    )
  }

  private fun generateWebApp(rootDir: File, targetAppName: String, sharedUi: Boolean) {
    val moduleDir = File(rootDir, "apps/$targetAppName/webApp")

    writeFile(File(moduleDir, "build.gradle.kts"), webAppBuildGradle(targetAppName, sharedUi))
    writeFile(File(moduleDir, ".gitignore"), "/build\n")
    writeFile(
      File(moduleDir, "src/jsMain/kotlin/dev/rururu/$targetAppName/web/main.kt"),
      webMainKt(targetAppName, sharedUi),
    )
  }

  private fun generateServer(rootDir: File, targetAppName: String) {
    val moduleDir = File(rootDir, "apps/$targetAppName/server")

    writeFile(File(moduleDir, "build.gradle.kts"), serverBuildGradle())
    writeFile(File(moduleDir, ".gitignore"), "/build\n")
    writeFile(
      File(moduleDir, "src/main/kotlin/dev/rururu/$targetAppName/server/Application.kt"),
      serverAppKt(targetAppName),
    )
  }

  private fun generateIosAppShell(rootDir: File, targetAppName: String) {
    val iosDir = File(rootDir, "apps/$targetAppName/iosApp")

    writeFile(File(iosDir, ".gitignore"), "DerivedData/\n")
    writeFile(File(iosDir, "README.md"), iosReadme(targetAppName))
    writeFile(File(iosDir, "iosApp/ContentView.swift"), iosContentViewSwift(targetAppName))
    writeFile(File(iosDir, "iosApp/iOSApp.swift"), iosAppSwift(targetAppName))
  }

  private fun generateAppSettings(rootDir: File, targetAppName: String) {
    writeFile(File(rootDir, "settings.$targetAppName.gradle.kts"), appSettingsGradle(targetAppName))
  }

  private fun normalizeName(name: String): String = name.trim().replace("_", "-")

  private fun normalizeTemplateValue(value: String): String =
    value.trim().replace("-", "_").replace(" ", "_").uppercase()

  private fun toPascalCase(name: String): String =
    name
      .split("-")
      .filter { it.isNotBlank() }
      .joinToString("") { word -> word.replaceFirstChar { it.uppercase() } }

  private fun toModuleAccessor(path: String): String =
    "projects." +
      path
        .split("/")
        .filter { it.isNotBlank() }
        .joinToString(".") { part ->
          val result = StringBuilder()
          var uppercaseNext = false
          for (c in part) {
            if (c == '-' || c == '_') {
              uppercaseNext = true
            } else {
              if (uppercaseNext) {
                result.append(c.uppercaseChar())
                uppercaseNext = false
              } else {
                result.append(c)
              }
            }
          }
          result.toString()
        }

  private fun writeFile(file: File, content: String) {
    val confinedFile = file.canonicalFile
    if (!confinedFile.toPath().startsWith(targetRootDir.toPath())) {
      throw GradleException(
        "Refusing to write outside app generator output directory: ${confinedFile.path}"
      )
    }
    val parentDir = confinedFile.parentFile
    if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs()) {
      throw GradleException("Could not create generated file directory: ${parentDir.path}")
    }
    if (confinedFile.exists()) {
      println("Skipping existing file: ${confinedFile.path}")
      return
    }
    confinedFile.writeText(content)
    println("Created ${confinedFile.path}")
  }

  private fun androidAppBuildGradle(targetAppName: String): String {
    val namespace = "dev.rururu.$targetAppName"
    val sharedAccessor = toModuleAccessor("apps/$targetAppName/shared")

    return """
      |plugins {
      |  alias(libs.plugins.androidApplication)
      |  alias(libs.plugins.composeCompiler)
      |}
      |
      |android {
      |  namespace = "$namespace"
      |  compileSdk = libs.versions.android.compileSdk.get().toInt()
      |
      |  defaultConfig {
      |    applicationId = "$namespace"
      |    minSdk = libs.versions.android.minSdk.get().toInt()
      |    targetSdk = libs.versions.android.targetSdk.get().toInt()
      |    versionCode = 1
      |    versionName = "1.0"
      |  }
      |
      |  buildTypes { getByName("release") { isMinifyEnabled = false } }
      |
      |  compileOptions {
      |    sourceCompatibility = JavaVersion.VERSION_11
      |    targetCompatibility = JavaVersion.VERSION_11
      |  }
      |
      |  buildFeatures { compose = true }
      |}
      |
      |dependencies {
      |  implementation($sharedAccessor)
      |  implementation(libs.androidx.activity.compose)
      |  debugImplementation(libs.compose.uiTooling)
      |}
      |
            """
      .trimMargin()
  }

  private fun sharedCmpBuildGradle(targetAppName: String, includeWeb: Boolean): String {
    val namespace = "dev.rururu.$targetAppName.shared"
    val webTargets =
      if (includeWeb) {
        """
        |  js {
        |    browser()
        |    binaries.executable()
        |  }
        |
        |  @OptIn(ExperimentalWasmDsl::class)
        |  wasmJs {
        |    browser()
        |    binaries.executable()
        |  }
        |"""
          .trimMargin()
      } else {
        ""
      }

    return """
      |import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
      |
      |plugins {
      |  alias(libs.plugins.androidLibrary)
      |  alias(libs.plugins.composeCompiler)
      |  alias(libs.plugins.composeMultiplatform)
      |  alias(libs.plugins.kotlinMultiplatform)
      |}
      |
      |kotlin {
      |  android {
      |    namespace = "$namespace"
      |    compileSdk = libs.versions.android.compileSdk.get().toInt()
      |    minSdk = libs.versions.android.minSdk.get().toInt()
      |  }
      |
      |  listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
      |    iosTarget.binaries.framework {
      |      baseName = "${toPascalCase(targetAppName)}Shared"
      |      isStatic = true
      |    }
      |  }
      |
      |$webTargets  sourceSets {
      |    androidMain.dependencies {
      |      implementation(libs.compose.uiToolingPreview)
      |      implementation(libs.androidx.activity.compose)
      |    }
      |
      |    commonMain.dependencies {
      |      implementation(libs.compose.components.resources)
      |      implementation(libs.compose.foundation)
      |      implementation(libs.compose.runtime)
      |      implementation(libs.compose.ui)
      |      implementation(libs.compose.uiToolingPreview)
      |      implementation(libs.androidx.lifecycle.runtimeCompose)
      |      implementation(libs.androidx.lifecycle.viewmodelCompose)
      |    }
      |
      |    commonTest.dependencies {
      |      implementation(libs.kotlin.test)
      |    }
      |  }
      |}
      |
            """
      .trimMargin()
  }

  private fun sharedBusinessBuildGradle(includeWeb: Boolean): String {
    val webTarget = if (includeWeb) "  js { browser() }\n" else ""

    return """
      |plugins {
      |  alias(libs.plugins.kotlinMultiplatform)
      |}
      |
      |kotlin {
      |  iosArm64()
      |  iosSimulatorArm64()
      |$webTarget
      |  sourceSets {
      |    commonMain.dependencies {
      |      implementation(libs.kotlinx.coroutines.core)
      |    }
      |    commonTest.dependencies {
      |      implementation(libs.kotlin.test)
      |    }
      |  }
      |}
      |
            """
      .trimMargin()
  }

  private fun webAppBuildGradle(targetAppName: String, sharedUi: Boolean): String {
    val sharedAccessor = toModuleAccessor("apps/$targetAppName/shared")
    val composePlugins =
      if (sharedUi) {
        "  alias(libs.plugins.composeCompiler)\n  alias(libs.plugins.composeMultiplatform)\n"
      } else {
        ""
      }
    val composeDeps =
      if (sharedUi) {
        """
        |      implementation(libs.compose.runtime)
        |      implementation(libs.compose.ui)
        """
          .trimMargin()
      } else {
        ""
      }

    return """
      |plugins {
      |  alias(libs.plugins.kotlinMultiplatform)
      |$composePlugins}
      |
      |kotlin {
      |  js {
      |    browser()
      |    binaries.executable()
      |  }
      |
      |  sourceSets {
      |    jsMain.dependencies {
      |      implementation($sharedAccessor)
      |$composeDeps
      |    }
      |  }
      |}
      |
            """
      .trimMargin()
  }

  private fun serverBuildGradle(): String =
    """
    |plugins {
    |  alias(libs.plugins.kotlinJvm)
    |  alias(libs.plugins.ktor)
    |}
    |
    |dependencies {
    |  implementation(libs.ktor.server.core)
    |  implementation(libs.ktor.server.netty)
    |}
    |"""
      .trimMargin()

  private fun appSettingsGradle(targetAppName: String): String =
    """
    |extra["entryActiveApps"] = "$targetAppName"
    |
    |apply(from = "gradle/settings.modules.gradle.kts")
    |
    |val includeCommonAppModules =
    |  settings.extensions.extraProperties["includeCommonAppModules"] as (String) -> Unit
    |val includeSharedModules = settings.extensions.extraProperties["includeSharedModules"] as () -> Unit
    |
    |includeCommonAppModules("$targetAppName")
    |
    |includeSharedModules()
    |"""
      .trimMargin() + "\n"

  private fun mainActivityKt(targetAppName: String): String {
    val packageName = "dev.rururu.$targetAppName"

    return """
      |package $packageName
      |
      |import android.os.Bundle
      |import androidx.activity.ComponentActivity
      |import androidx.activity.compose.setContent
      |import androidx.compose.material3.Text
      |
      |class MainActivity : ComponentActivity() {
      |  override fun onCreate(savedInstanceState: Bundle?) {
      |    super.onCreate(savedInstanceState)
      |    setContent { Text("$targetAppName Android App") }
      |  }
      |}
      |
            """
      .trimMargin()
  }

  private fun sharedCmpAppKt(targetAppName: String): String {
    val packageName = "dev.rururu.$targetAppName.shared"

    return """
      |package $packageName
      |
      |import androidx.compose.material3.Text
      |import androidx.compose.runtime.Composable
      |
      |@Composable
      |fun App() {
      |  Text("$targetAppName CMP Shared App")
      |}
      |
            """
      .trimMargin()
  }

  private fun webMainKt(targetAppName: String, sharedUi: Boolean): String {
    val packageName = "dev.rururu.$targetAppName.web"
    val body =
      if (sharedUi) {
        """
      |import androidx.compose.ui.ExperimentalComposeUiApi
      |import androidx.compose.ui.window.ComposeViewport
      |import dev.rururu.$targetAppName.shared.App
      |import kotlinx.browser.document
      |
      |@OptIn(ExperimentalComposeUiApi::class)
      |fun main() {
      |  ComposeViewport(document.body!!) { App() }
      |}
        """
          .trimMargin()
      } else {
        """
      |import dev.rururu.$targetAppName.shared.AppState
      |
      |fun main() {
      |  println("web app started with shared state = " + AppState())
      |}
        """
          .trimMargin()
      }

    return """
      |package $packageName
      |
      |$body
      |
            """
      .trimMargin()
  }

  private fun appStateKt(targetAppName: String): String {
    val packageName = "dev.rururu.$targetAppName.shared"

    return """
      |package $packageName
      |
      |data class AppState(
      |  val isInitialized: Boolean = false,
      |)
      |
            """
      .trimMargin()
  }

  private fun serverAppKt(targetAppName: String): String {
    val packageName = "dev.rururu.$targetAppName.server"

    return """
      |package $packageName
      |
      |import io.ktor.server.engine.embeddedServer
      |import io.ktor.server.netty.Netty
      |
      |fun main() {
      |  embeddedServer(Netty, port = 8080).start(wait = true)
      |}
      |
            """
      .trimMargin()
  }

  private fun iosReadme(targetAppName: String): String =
    """
      |# iOS App Shell
      |
      |This `iosApp` folder is generated as an iOS entrypoint shell for `$targetAppName`.
      |Open in Xcode and connect to Kotlin modules under `apps/$targetAppName`.
      |
            """
      .trimMargin()

  private fun iosContentViewSwift(targetAppName: String): String {
    val className = toPascalCase(targetAppName)

    return """
      |import SwiftUI
      |
      |struct ContentView: View {
      |    var body: some View {
      |        Text("$className iOS App")
      |    }
      |}
      |
            """
      .trimMargin()
  }

  private fun iosAppSwift(targetAppName: String): String {
    val className = toPascalCase(targetAppName)

    return """
      |import SwiftUI
      |
      |@main
      |struct ${className}IOSApp: App {
      |    var body: some Scene {
      |        WindowGroup {
      |            ContentView()
      |        }
      |    }
      |}
      |
            """
      .trimMargin()
  }
}
