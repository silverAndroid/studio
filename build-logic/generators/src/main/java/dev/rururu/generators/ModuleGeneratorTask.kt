package dev.rururu.generators

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ProjectLayout
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction

abstract class ModuleGeneratorTask @Inject constructor(private val layout: ProjectLayout) :
  DefaultTask() {
  @get:Input abstract val moduleType: Property<String>

  @get:Input abstract val moduleName: Property<String>

  @get:Input @get:Optional abstract val appName: Property<String>

  @get:Input abstract val submodules: Property<String>

  @get:Input abstract val dryRun: Property<Boolean>

  @get:Input @get:Optional abstract val iconUrl: Property<String>

  @get:Input @get:Optional abstract val autoMirror: Property<Boolean>

  @get:Input @get:Optional abstract val namespace: Property<String>

  private val appsRoot = File(layout.projectDirectory.asFile, "apps")
  private val isMonorepoAppsProject = appsRoot.exists()

  @TaskAction
  fun generate() {
    val moduleType = ModuleType.valueOf(this@ModuleGeneratorTask.moduleType.get().uppercase())
    val name = normalizeName(moduleName.get())
    val submodulesStr = submodules.getOrElse("")
    val isDryRun = dryRun.getOrElse(false)

    val submodulesList =
      if (submodulesStr.isBlank()) {
        when (moduleType) {
          ModuleType.FEATURE -> SubmoduleType.entries
          ModuleType.COMMON -> listOf(SubmoduleType.API, SubmoduleType.IMPL)
          else -> emptyList()
        }
      } else {
        submodulesStr
          .split(",")
          .filter { it.isNotBlank() }
          .map { SubmoduleType.valueOf(it.trim().uppercase()) }
      }

    val normalizedAppName = appName.orNull?.trim().orEmpty()
    val requiresAppScope = moduleType == ModuleType.FEATURE

    if (requiresAppScope && normalizedAppName.isBlank()) {
      throw GradleException(
        "Missing required -PappName=<app>. Feature modules must specify an app name."
      )
    }

    val moduleRelativePath =
      when (moduleType) {
        ModuleType.FEATURE -> "apps/$normalizedAppName/feature/$name"

        ModuleType.COMMON ->
          if (normalizedAppName.isBlank()) {
            "core/$name"
          } else {
            "apps/$normalizedAppName/shared/$name"
          }

        ModuleType.STANDALONE -> name

        ModuleType.ICON -> "icons/${toHyphenCase(name)}"
      }

    val targetRootDir =
      if (isDryRun) {
        File("/tmp/module_generator").also { it.mkdirs() }
      } else {
        layout.projectDirectory.asFile
      }

    val moduleDir = File(targetRootDir, moduleRelativePath)

    println("Generating module at: ${moduleDir.absolutePath}")
    if (isDryRun) println("!! DRY RUN MODE !!")

    if (submodulesList.isEmpty()) {
      generateSubmodule(moduleDir, moduleType, submodule = null, emptyList(), moduleRelativePath)
    } else {
      submodulesList.forEach { submodule ->
        generateSubmodule(
          File(moduleDir, submodule.toString()),
          moduleType,
          submodule,
          submodulesList,
          moduleRelativePath,
        )
      }
    }

    if (moduleType == ModuleType.ICON) {
      val customNamespace = namespace.orNull?.trim().orEmpty()
      val fixedPackageName =
        if (customNamespace.isNotEmpty()) customNamespace else "dev.rururu.icons"
      val packagePath = fixedPackageName.replace(".", "/")
      val kotlinDir = File(moduleDir, "src/commonMain/kotlin/$packagePath")
      kotlinDir.mkdirs()

      val iconCode =
        downloadIconCode(
          iconUrl.getOrElse(
            "https://composables.com/download/icons/material-symbols/${toSnakeCase(name)}?ext=kt"
          )
        )
      val transformedCode =
        transformIconCode(
          code = iconCode,
          packageName = fixedPackageName,
          moduleName = name,
          autoMirror = autoMirror.getOrElse(false),
        )

      val iconFile = File(kotlinDir, "${toPascalCase(name)}Icon.kt")
      iconFile.writeText(transformedCode)
    }

    if (isDryRun) {
      val includedProjects =
        if (submodulesList.isEmpty()) {
          listOf(moduleRelativePath)
        } else {
          submodulesList.map { "$moduleRelativePath:$it" }
        }
      bootstrapDryRunGradleProject(targetRootDir, includedProjects)
      verifyGeneratedModulesCompile(targetRootDir, includedProjects)
    } else {
      updateSettingsModules(moduleRelativePath, submodulesList, normalizedAppName)
      updateAppBuildGradle(moduleRelativePath, submodulesList, normalizedAppName)
      updateRootScreenshotTasks(moduleRelativePath, submodulesList)
    }
  }

  fun toHyphenCase(name: String): String {
    val normalized = normalizeName(name)
    val result = StringBuilder()
    for (i in normalized.indices) {
      val char = normalized[i]
      if (char.isUpperCase()) {
        if (i > 0 && normalized[i - 1] != '-') {
          result.append('-')
        }
        result.append(char.lowercaseChar())
      } else {
        result.append(char)
      }
    }
    return result.toString()
  }

  fun normalizeName(name: String): String = name.replace("_", "-")

  fun toPascalCase(name: String): String {
    val normalized = normalizeName(name)
    return normalized
      .split("-")
      .filter { it.isNotEmpty() }
      .joinToString("") { word -> word.replaceFirstChar { it.uppercase() } }
  }

  fun toSnakeCase(name: String): String = toHyphenCase(name).replace("-", "_")

  fun toTypesafeAccessor(path: String): String =
    "projects." +
      path
        .replace("/", ".")
        .replace(":", ".")
        .split(".")
        .filter { it.isNotEmpty() }
        .joinToString(".") { part ->
          val result = StringBuilder()
          var capitalizeNext = false
          for (char in part) {
            if (char == '-' || char == '_') {
              capitalizeNext = true
            } else {
              if (capitalizeNext) {
                result.append(char.uppercaseChar())
                capitalizeNext = false
              } else {
                result.append(char)
              }
            }
          }
          result.toString()
        }

  fun generateNamespace(
    moduleRelativePath: String,
    moduleType: ModuleType,
    submodule: SubmoduleType?,
  ): String {
    val customNamespace = namespace.orNull?.trim().orEmpty()
    if (customNamespace.isNotEmpty()) {
      return if (submodule == null) {
        customNamespace
      } else {
        "$customNamespace.$submodule"
      }
    }

    if (moduleType == ModuleType.ICON) {
      return "dev.rururu.icons.${toHyphenCase(moduleName.get()).replace("-", "")}"
    }

    val app = appName.orNull?.trim().orEmpty()
    val rawNamespacePath =
      when (moduleType) {
        ModuleType.FEATURE -> moduleRelativePath.removePrefix("apps/$app/")

        ModuleType.COMMON -> {
          if (app.isBlank()) {
            moduleRelativePath
          } else {
            val sharedPath = moduleRelativePath.removePrefix("apps/$app/shared/")
            "$app/$sharedPath"
          }
        }

        else -> moduleRelativePath
      }

    val namespacePath = rawNamespacePath.replace("/", ".").replace("-", "")

    return if (submodule == null) {
      "dev.rururu.$namespacePath"
    } else {
      "dev.rururu.$namespacePath.$submodule"
    }
  }

  private fun downloadIconCode(url: String): String = java.net.URI(url).toURL().readText()

  fun transformIconCode(
    code: String,
    packageName: String,
    moduleName: String,
    autoMirror: Boolean = false,
  ): String {
    val iconName = toPascalCase(moduleName) + "Icon"

    // Extract imports
    val importRegex = Regex("import [\\w.]+")
    val imports = importRegex.findAll(code).map { it.value }.distinct().sorted().joinToString("\n")

    // Extract the ImageVector.Builder block
    val builderStart = "ImageVector.Builder("
    val startIndex = code.indexOf(builderStart)
    if (startIndex == -1) return code // Fallback

    // Find the matching closing brace for the apply block
    var braceCount = 0
    var endIndex = -1
    for (i in startIndex until code.length) {
      if (code[i] == '(' || code[i] == '{') braceCount++
      if (code[i] == ')' || code[i] == '}') braceCount--
      if (braceCount == 0 && i > startIndex) {
        // Look ahead for .build()
        val remaining = code.substring(i + 1)
        if (remaining.startsWith(".build()")) {
          endIndex = i + 1 + ".build()".length
          break
        }
      }
    }

    if (endIndex == -1) return code // Fallback

    var builderBlock = code.substring(startIndex, endIndex)

    if (autoMirror) {
      builderBlock =
        builderBlock.replaceFirst(
          "ImageVector.Builder(",
          "ImageVector.Builder(\n            autoMirror = true,",
        )
    }

    return """
            |package $packageName
            |
            |$imports
            |
            |public val $iconName: ImageVector by lazy {
            |    $builderBlock
            |}
                """
      .trimMargin()
      .trimIndent()
  }

  fun generateBuildGradle(
    moduleRelativePath: String,
    moduleType: ModuleType,
    submodule: SubmoduleType?,
    allSubmodules: List<SubmoduleType>,
  ): String {
    val namespace = generateNamespace(moduleRelativePath, moduleType, submodule)
    val moduleName = toTypesafeAccessor(moduleRelativePath)
    val hasApiSubmodule = allSubmodules.contains(SubmoduleType.API)

    val dependencies =
      buildList {
          if (
            (submodule == SubmoduleType.IMPL || submodule == SubmoduleType.UI) && hasApiSubmodule
          ) {
            add("implementation($moduleName.api)")
          }
          if (submodule == SubmoduleType.UI || moduleType == ModuleType.ICON) {
            add("implementation(libs.compose.runtime)")
            add("implementation(libs.compose.foundation)")
            add("implementation(libs.compose.material3)")
            add("implementation(libs.compose.ui)")
            add("implementation(libs.compose.uiToolingPreview)")
            add("implementation(libs.compose.components.resources)")
          }
          if (submodule == null && moduleType != ModuleType.ICON) {
            add("implementation(libs.compose.runtime)")
            add("implementation(libs.compose.foundation)")
            add("implementation(libs.compose.material3)")
            add("implementation(libs.compose.ui)")
            add("implementation(libs.compose.components.resources)")
            add("implementation(libs.compose.uiToolingPreview)")
          }
        }
        .joinToString("\n        ") { it }

    val composePlugin =
      if (submodule == SubmoduleType.UI) {
        "\n    alias(libs.plugins.composeCompiler)\n    alias(libs.plugins.composeMultiplatform)"
      } else {
        ""
      }

    val roborazziPlugin =
      if (submodule == SubmoduleType.UI) {
        "\n    alias(libs.plugins.roborazzi)"
      } else {
        ""
      }

    val hostTestConfig =
      if (submodule == SubmoduleType.UI) {
        "\n\n        withHostTest { isIncludeAndroidResources = true }"
      } else {
        ""
      }

    val androidMainDependencies =
      if (submodule == SubmoduleType.UI) {
        """
        |
        |        androidMain.dependencies { implementation(libs.compose.uiTooling) }
        """
          .trimMargin()
      } else {
        ""
      }

    val androidHostTestDependencies =
      if (submodule == SubmoduleType.UI) {
        """
        |
        |        getByName("androidHostTest").dependencies {
        |            implementation(libs.androidx.test.core)
        |            implementation(libs.compose.uiTestJunit4)
        |            implementation(libs.junit)
        |            implementation(libs.robolectric)
        |            implementation(libs.roborazzi.compose)
        |            implementation(libs.roborazzi.composePreviewScannerSupport)
        |            implementation(libs.composablePreviewScanner.android)
        |            implementation(libs.composablePreviewScanner.common)
        |        }
        """
          .trimMargin()
      } else {
        ""
      }

    val roborazziConfig =
      if (submodule == SubmoduleType.UI) {
        """
        |
        |roborazzi {
        |    generateComposePreviewRobolectricTests {
        |        enable = true
        |        packages = listOf("$namespace")
        |        robolectricConfig = mapOf("sdk" to "[32]")
        |        includePrivatePreviews = true
        |    }
        |}
                    """
          .trimMargin()
      } else {
        ""
      }

    val syncRoborazziTask =
      if (submodule == SubmoduleType.UI) {
        """
        |
        |tasks.register<SyncRoborazziScreenshotsTask>("syncRoborazziScreenshots") {
        |    dependsOn("recordRoborazziAndroidHostTest")
        |    roborazziOutputDir.set(layout.buildDirectory.dir("outputs/roborazzi"))
        |    screenshotsDir.set(layout.projectDirectory.dir("screenshots"))
        |}
        """
          .trimMargin()
      } else {
        ""
      }

    val screenshotTestingPlugin =
      if (submodule == SubmoduleType.UI) {
        "\n    id(\"dev.rururu.screenshotTesting\")"
      } else {
        ""
      }

    return """
        |import dev.rururu.screenshot.testing.SyncRoborazziScreenshotsTask
        |import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
        |
        |plugins {
        |    alias(libs.plugins.kotlinMultiplatform)
        |    alias(libs.plugins.androidLibrary)$composePlugin$roborazziPlugin$screenshotTestingPlugin
        |}
        |
        |kotlin {
        |    android {
        |        namespace = "$namespace"
        |        compileSdk = libs.versions.android.compileSdk.get().toInt()
        |        minSdk = libs.versions.android.minSdk.get().toInt()$hostTestConfig
        |    }
        |
        |    iosArm64()
        |    iosSimulatorArm64()
        |
        |    js { browser() }
        |
        |    @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }
        |
        |    sourceSets {$androidMainDependencies
        |        commonMain.dependencies {
        |            $dependencies
        |        }
        |        commonTest.dependencies {
        |            implementation(libs.kotlin.test)
        |        }$androidHostTestDependencies
        |    }
        |}$roborazziConfig$syncRoborazziTask
                """
      .trimMargin()
  }

  private fun generateSubmodule(
    subDir: File,
    moduleType: ModuleType,
    submodule: SubmoduleType?,
    allSubmodules: List<SubmoduleType>,
    moduleRelativePath: String,
  ) {
    val packageName = generateNamespace(moduleRelativePath, moduleType, submodule)
    val subPackagePath = packageName.replace(".", "/")

    val kotlinDir = File(subDir, "src/commonMain/kotlin/$subPackagePath")
    kotlinDir.mkdirs()

    val buildFile = File(subDir, "build.gradle.kts")
    val buildContent = generateBuildGradle(moduleRelativePath, moduleType, submodule, allSubmodules)
    buildFile.writeText(buildContent)

    val gitignoreFile = File(subDir, ".gitignore")
    gitignoreFile.writeText("/build")

    println("Created submodule at: ${subDir.absolutePath}")
  }

  private fun bootstrapDryRunGradleProject(tmpRootDir: File, includedProjects: List<String>) {
    val sourceRoot = layout.projectDirectory.asFile

    val gradleDir = File(tmpRootDir, "gradle")
    gradleDir.mkdirs()
    copyFile(File(sourceRoot, "gradle/libs.versions.toml"), File(gradleDir, "libs.versions.toml"))
    copyFile(
      File(sourceRoot, "gradle/gradle-daemon-jvm.properties"),
      File(gradleDir, "gradle-daemon-jvm.properties"),
    )

    val wrapperDir = File(gradleDir, "wrapper")
    wrapperDir.mkdirs()
    copyFile(
      File(sourceRoot, "gradle/wrapper/gradle-wrapper.jar"),
      File(wrapperDir, "gradle-wrapper.jar"),
    )
    copyFile(
      File(sourceRoot, "gradle/wrapper/gradle-wrapper.properties"),
      File(wrapperDir, "gradle-wrapper.properties"),
    )

    val gradlew = File(sourceRoot, "gradlew")
    val gradlewTarget = File(tmpRootDir, "gradlew")
    copyFile(gradlew, gradlewTarget)
    gradlewTarget.setExecutable(true)
    copyFile(File(sourceRoot, "gradlew.bat"), File(tmpRootDir, "gradlew.bat"))
    copyFile(File(sourceRoot, "gradle.properties"), File(tmpRootDir, "gradle.properties"))

    val buildLogicSource = File(sourceRoot, "build-logic")
    val buildLogicTarget = File(tmpRootDir, "build-logic")
    copyDirectory(buildLogicSource, buildLogicTarget)

    val settingsFile = File(tmpRootDir, "settings.gradle.kts")
    val includeLines =
      includedProjects.joinToString("\n") { projectPath ->
        "include(\":${projectPath.replace("/", ":")}\")"
      }

    settingsFile.writeText(
      """
      |rootProject.name = "module-generator-dry-run"
      |
      |enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
      |
      |pluginManagement {
      |  repositories {
      |    google {
      |      mavenContent {
      |        includeGroupAndSubgroups("androidx")
      |        includeGroupAndSubgroups("com.android")
      |        includeGroupAndSubgroups("com.google")
      |      }
      |    }
      |    mavenCentral()
      |    gradlePluginPortal()
      |  }
      |}
      |
      |plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }
      |
      |dependencyResolutionManagement {
      |  repositories {
      |    google {
      |      mavenContent {
      |        includeGroupAndSubgroups("androidx")
      |        includeGroupAndSubgroups("com.android")
      |        includeGroupAndSubgroups("com.google")
      |      }
      |    }
      |    mavenCentral()
      |  }
      |}
      |
      |includeBuild("build-logic")
      |
      |$includeLines
      |"""
        .trimMargin() + "\n"
    )

    File(tmpRootDir, "build.gradle.kts")
      .writeText(
        """
        |plugins {
        |  alias(libs.plugins.androidApplication) apply false
        |  alias(libs.plugins.androidLibrary) apply false
        |  alias(libs.plugins.composeCompiler) apply false
        |  alias(libs.plugins.composeMultiplatform) apply false
        |  alias(libs.plugins.kotlinJvm) apply false
        |  alias(libs.plugins.kotlinMultiplatform) apply false
        |  alias(libs.plugins.ktor) apply false
        |  alias(libs.plugins.roborazzi) apply false
        |}
        """
          .trimMargin() + "\n"
      )
  }

  private fun verifyGeneratedModulesCompile(tmpRootDir: File, includedProjects: List<String>) {
    val projectPaths = includedProjects.map { ":${it.replace("/", ":")}" }
    val taskCandidates =
      listOf(
        "compileCommonMainKotlinMetadata",
        "compileKotlinJvm",
        "compileDebugKotlinAndroid",
        "compileReleaseKotlinAndroid",
        "compileKotlinAndroid",
      )

    val compileTasks =
      projectPaths
        .flatMap { projectPath ->
          val availableTaskNames = listProjectTaskNames(tmpRootDir, projectPath)
          taskCandidates.mapNotNull { taskName ->
            if (availableTaskNames.contains(taskName)) "$projectPath:$taskName" else null
          }
        }
        .distinct()

    if (compileTasks.isEmpty()) {
      throw GradleException(
        "Dry-run verification could not find compile tasks for generated modules in ${tmpRootDir.absolutePath}."
      )
    }

    val command = listOf("./gradlew", "--no-daemon") + compileTasks
    println("Dry-run compile verification command: ${command.joinToString(" ")}")

    val exitCode = runProcess(tmpRootDir, command)

    if (exitCode != 0) {
      throw GradleException(
        "Dry-run compilation failed for generated modules in ${tmpRootDir.absolutePath}."
      )
    }

    println("Dry-run compilation succeeded for generated modules in ${tmpRootDir.absolutePath}")
  }

  private fun listProjectTaskNames(tmpRootDir: File, projectPath: String): Set<String> {
    val process =
      ProcessBuilder("./gradlew", "--no-daemon", "$projectPath:tasks", "--all")
        .directory(tmpRootDir)
        .redirectErrorStream(true)
        .start()

    val output = process.inputStream.bufferedReader().readText()
    val exitCode = process.waitFor()

    if (exitCode != 0) {
      throw GradleException("Failed to query tasks for $projectPath in ${tmpRootDir.absolutePath}.")
    }

    return output
      .lineSequence()
      .map { it.trim() }
      .filter { it.contains(" - ") && !it.startsWith("-") }
      .map { it.substringBefore(" - ").trim() }
      .filter { it.isNotBlank() && !it.contains(" ") }
      .toSet()
  }

  private fun runProcess(workingDir: File, command: List<String>): Int {
    val process = ProcessBuilder(command).directory(workingDir).redirectErrorStream(true).start()

    process.inputStream.bufferedReader().useLines { lines -> lines.forEach(::println) }
    return process.waitFor()
  }

  private fun copyFile(source: File, target: File) {
    if (!source.exists()) {
      throw GradleException(
        "Required file not found while bootstrapping dry-run project: ${source.path}"
      )
    }
    target.parentFile?.mkdirs()
    Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
  }

  private fun copyDirectory(source: File, target: File) {
    source
      .walkTopDown()
      .onEnter { file ->
        val name = file.name
        name != "build" && !name.startsWith(".")
      }
      .forEach { file ->
        val relativePath = file.relativeTo(source)
        val targetFile = File(target, relativePath.path)
        if (file.isDirectory) {
          targetFile.mkdirs()
        } else {
          targetFile.parentFile?.mkdirs()
          Files.copy(file.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
      }
  }

  private fun updateSettingsModules(
    moduleRelativePath: String,
    submodules: List<SubmoduleType>,
    targetAppName: String,
  ) {
    val includePaths =
      if (submodules.isEmpty()) {
        listOf(moduleRelativePath)
      } else {
        submodules.map { sub -> "$moduleRelativePath:$sub" }
      }

    val isAppScoped =
      targetAppName.isNotBlank() && moduleRelativePath.startsWith("apps/$targetAppName/")

    if (isAppScoped) {
      val appSettingsFile =
        File(layout.projectDirectory.asFile, "settings.$targetAppName.gradle.kts")
      if (!appSettingsFile.exists()) {
        println("settings.$targetAppName.gradle.kts not found, skipping include update...")
        return
      }

      val includeLines = includePaths.map { "include(\":${it.replace("/", ":")}\")" }
      val changed = insertIncludesBeforeSharedModulesCall(appSettingsFile, includeLines)

      if (changed) {
        println("Updated settings.$targetAppName.gradle.kts with app-specific includes")
      }
      return
    }

    val settingsModulesFile =
      File(layout.projectDirectory.asFile, "gradle/settings.modules.gradle.kts")
    if (!settingsModulesFile.exists()) {
      println("gradle/settings.modules.gradle.kts not found, skipping include update...")
      return
    }

    val includeLines = includePaths.map { "  includeIfExists(\":${it.replace("/", ":")}\")" }
    val changed = insertIncludesIntoSharedModulesBlock(settingsModulesFile, includeLines)

    if (changed) {
      println("Updated gradle/settings.modules.gradle.kts with shared includes")
    }
  }

  private fun insertIncludesBeforeSharedModulesCall(
    settingsFile: File,
    includeLines: List<String>,
  ): Boolean {
    val lines = settingsFile.readLines().toMutableList()
    val existing = lines.map { it.trim() }.toSet()
    val linesToInsert = includeLines.filter { it.trim() !in existing }

    if (linesToInsert.isEmpty()) {
      return false
    }

    val anchorIndex = lines.indexOfFirst { it.trim() == "includeSharedModules()" }
    val insertionIndex = if (anchorIndex >= 0) anchorIndex else lines.size

    lines.addAll(insertionIndex, linesToInsert)
    settingsFile.writeText(lines.joinToString("\n") + "\n")
    return true
  }

  private fun insertIncludesIntoSharedModulesBlock(
    settingsModulesFile: File,
    includeLines: List<String>,
  ): Boolean {
    val lines = settingsModulesFile.readLines().toMutableList()
    val sharedModulesStart =
      lines.indexOfFirst { it.contains("val includeSharedModules: () -> Unit = {") }

    if (sharedModulesStart < 0) {
      println("includeSharedModules block not found in gradle/settings.modules.gradle.kts")
      return false
    }

    var braceDepth = 0
    var sharedModulesEnd = -1
    for (i in sharedModulesStart until lines.size) {
      braceDepth += lines[i].count { it == '{' }
      braceDepth -= lines[i].count { it == '}' }
      if (braceDepth == 0 && i > sharedModulesStart) {
        sharedModulesEnd = i
        break
      }
    }

    if (sharedModulesEnd < 0) {
      println("Could not determine end of includeSharedModules block")
      return false
    }

    var changed = false
    var insertIndex = sharedModulesEnd
    includeLines.forEach { includeLine ->
      if (lines.subList(sharedModulesStart, insertIndex).none { it.trim() == includeLine.trim() }) {
        lines.add(insertIndex, includeLine)
        insertIndex++
        changed = true
      }
    }

    if (changed) {
      settingsModulesFile.writeText(lines.joinToString("\n") + "\n")
    }

    return changed
  }

  private fun updateAppBuildGradle(
    moduleRelativePath: String,
    submodules: List<SubmoduleType>,
    targetAppName: String,
  ) {
    if (!submodules.contains(SubmoduleType.IMPL) || targetAppName.isBlank()) {
      return
    }

    val buildFile =
      if (isMonorepoAppsProject) {
        File(layout.projectDirectory.asFile, "apps/$targetAppName/composeApp/build.gradle.kts")
      } else {
        File(layout.projectDirectory.asFile, "composeApp/build.gradle.kts")
      }
    if (!buildFile.exists()) {
      println("App build.gradle.kts not found for app=$targetAppName, skipping update...")
      return
    }

    val lines = buildFile.readLines().toMutableList()
    val accessor = toTypesafeAccessor("$moduleRelativePath:impl")
    val dep = "      implementation($accessor)"
    var dependenciesStartIndex = -1
    for (i in lines.indices) {
      val line = lines[i]
      if (line.contains("commonMain.dependencies {") || line.contains("dependencies {")) {
        dependenciesStartIndex = i
        continue
      }
      if (dependenciesStartIndex > -1 && line.trim() == "}") {
        if (lines.drop(dependenciesStartIndex).none { it.trim() == dep.trim() }) {
          lines.add(i, dep)
          println(
            "Added :${
                            moduleRelativePath.replace(
                                "/",
                                ":",
                            )
                        }:impl to ${buildFile.path}"
          )
        }
        break
      }
    }
    buildFile.writeText(lines.joinToString("\n") + "\n")
  }

  private fun updateRootScreenshotTasks(
    moduleRelativePath: String,
    submodules: List<SubmoduleType>,
  ) {
    if (!submodules.contains(SubmoduleType.UI)) {
      return
    }

    val rootBuildFile = File(layout.projectDirectory.asFile, "build.gradle.kts")
    if (!rootBuildFile.exists()) {
      println("Root build.gradle.kts not found, skipping screenshot task updates...")
      return
    }

    val modulePath = ":${moduleRelativePath.replace("/", ":")}:ui"
    val verifyTaskDependency = "\"$modulePath:verifyRoborazziAndroidHostTest\","
    val recordTaskDependency = "\"$modulePath:syncRoborazziScreenshots\","

    val lines = rootBuildFile.readLines().toMutableList()
    var changed = false

    changed =
      insertDependsOnTaskLine(
        lines = lines,
        taskName = "verifyScreenshots",
        dependencyLine = verifyTaskDependency,
      ) || changed

    changed =
      insertDependsOnTaskLine(
        lines = lines,
        taskName = "recordScreenshots",
        dependencyLine = recordTaskDependency,
      ) || changed

    if (changed) {
      rootBuildFile.writeText(lines.joinToString("\n") + "\n")
      println("Updated root build.gradle.kts screenshot aggregate tasks")
    }
  }

  private fun insertDependsOnTaskLine(
    lines: MutableList<String>,
    taskName: String,
    dependencyLine: String,
  ): Boolean {
    if (lines.any { it.trim() == dependencyLine.trim() }) {
      return false
    }

    var taskStartIndex = -1
    var dependsOnStartIndex = -1
    for (i in lines.indices) {
      val line = lines[i]
      if (line.contains("tasks.register(\"$taskName\")")) {
        taskStartIndex = i
      }

      if (
        taskStartIndex > -1 && dependsOnStartIndex == -1 && line.trim().startsWith("dependsOn(")
      ) {
        dependsOnStartIndex = i
      }

      if (dependsOnStartIndex > -1 && line.trim() == ")") {
        lines.add(i, "    $dependencyLine")
        return true
      }

      if (
        taskStartIndex > -1 && i > taskStartIndex && line.trim() == "}" && dependsOnStartIndex == -1
      ) {
        break
      }
    }

    return false
  }
}
