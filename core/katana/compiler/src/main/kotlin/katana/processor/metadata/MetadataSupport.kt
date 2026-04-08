package katana.processor.metadata

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import java.io.File
import java.io.OutputStream
import katana.processor.model.AggregatedMetadata
import katana.processor.model.ScreenInfo
import katana.processor.model.SubcomponentDescriptor

class MetadataSupport(
  private val codeGenerator: CodeGenerator,
  private val logger: KSPLogger,
  private val options: Map<String, String>,
) {
  fun getAggregatedMetadata(
    resolver: Resolver,
    onAggregationError: (String) -> Unit,
  ): AggregatedMetadata {
    val descriptors = mutableListOf<SubcomponentDescriptor>()

    val manualPaths =
      options["katana.metadata.paths"]?.split(";")?.map { it.trim() }?.filter { it.isNotEmpty() }
        ?: emptyList()

    val manualFiles =
      manualPaths.mapNotNull { path ->
        val file = File(path)
        if (!file.exists()) {
          logger.warn("[Katana] Skipping missing metadata path: $path")
          null
        } else {
          file
        }
      }

    val discoveredFiles = discoverConventionalMetadataFiles(resolver)

    val classLoaders =
      listOfNotNull(Thread.currentThread().contextClassLoader, this.javaClass.classLoader)
        .distinct()

    val classpathResources =
      classLoaders
        .flatMap { classLoader ->
          listOf("META-INF/katana/metadata.json", "katana/metadata.json").flatMap { path ->
            classLoader.getResources(path).asSequence().toList()
          }
        }
        .distinct()

    val fileSources =
      (manualFiles + discoveredFiles).distinctBy { it.absolutePath }.map { it.toURI().toURL() }

    val resources = classpathResources + fileSources

    resources.forEach { url ->
      val source = url.toString()
      val content = url.readText()
      val itemRegex =
        Regex(
          "\\{\\s*\"sourceModuleId\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"sourceMetadata\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"subcomponentQualifiedName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"exportedProviderKeys\"\\s*:\\s*\\[(.*?)]\\s*,\\s*\"exportedViewModelKeys\"\\s*:\\s*\\[(.*?)]\\s*,\\s*\"screens\"\\s*:\\s*\\[(.*?)]\\s*,\\s*\"capabilities\"\\s*:\\s*\\{.*?}\\s*\\}",
          RegexOption.DOT_MATCHES_ALL,
        )

      itemRegex.findAll(content).forEach { match ->
        val sourceModuleId = match.groupValues[1]
        val sourceMetadata = match.groupValues[2].ifBlank { source }
        val subcomponent = match.groupValues[3]
        val providerKeys = parseQuotedArray(match.groupValues[4])
        val viewModelKeys = parseQuotedArray(match.groupValues[5])
        val screens = parseScreens(match.groupValues[6])

        val descriptor =
          SubcomponentDescriptor(
            sourceModuleId = sourceModuleId,
            sourceMetadata = sourceMetadata,
            subcomponentQualifiedName = subcomponent,
            exportedProviderKeys = providerKeys,
            exportedViewModelKeys = viewModelKeys,
            screens = screens,
          )

        val existing =
          descriptors.find { it.subcomponentQualifiedName == descriptor.subcomponentQualifiedName }
        if (existing != null) {
          onAggregationError(
            "[Katana] Duplicate subcomponent descriptor '${descriptor.subcomponentQualifiedName}' from '${existing.sourceMetadata}' and '${descriptor.sourceMetadata}'."
          )
        } else {
          descriptors += descriptor
        }
      }
    }

    return AggregatedMetadata(subcomponents = descriptors)
  }

  fun generateMetadata(descriptor: SubcomponentDescriptor) {
    val file: OutputStream =
      try {
        codeGenerator.createNewFile(
          dependencies = Dependencies(true),
          packageName = "",
          fileName = "katana/metadata",
          extensionName = "json",
        )
      } catch (_: Exception) {
        return
      }

    file.use { outputStream ->
      val writer = outputStream.bufferedWriter()
      writer.write("{\n")
      writer.write("  \"schemaVersion\": 2,\n")
      writer.write("  \"subcomponents\": [\n")
      writer.write("    {\n")
      writer.write("      \"sourceModuleId\": \"${descriptor.sourceModuleId}\",\n")
      writer.write("      \"sourceMetadata\": \"${descriptor.sourceMetadata}\",\n")
      writer.write(
        "      \"subcomponentQualifiedName\": \"${descriptor.subcomponentQualifiedName}\",\n"
      )

      writer.write("      \"exportedProviderKeys\": [\n")
      descriptor.exportedProviderKeys.forEachIndexed { index, key ->
        writer.write("        \"$key\"")
        if (index < descriptor.exportedProviderKeys.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("      ],\n")

      writer.write("      \"exportedViewModelKeys\": [\n")
      descriptor.exportedViewModelKeys.forEachIndexed { index, key ->
        writer.write("        \"$key\"")
        if (index < descriptor.exportedViewModelKeys.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("      ],\n")

      writer.write("      \"screens\": [\n")
      descriptor.screens.forEachIndexed { index, screen ->
        writer.write("        {\n")
        writer.write("          \"name\": \"${screen.name}\",\n")
        writer.write("          \"packageName\": \"${screen.packageName}\",\n")
        writer.write("          \"navKeyQualifiedName\": \"${screen.navKeyQualifiedName}\",\n")
        writer.write("          \"navKeySimpleName\": \"${screen.navKeySimpleName}\",\n")
        writer.write(
          "          \"viewModelQualifiedName\": \"${screen.viewModelQualifiedName}\",\n"
        )
        writer.write("          \"viewModelSimpleName\": \"${screen.viewModelSimpleName}\",\n")
        writer.write("          \"isFunction\": ${screen.isFunction}\n")
        writer.write("        }")
        if (index < descriptor.screens.lastIndex) writer.write(",")
        writer.write("\n")
      }
      writer.write("      ],\n")

      writer.write("      \"capabilities\": {\n")
      writer.write(
        "        \"providers\": [${descriptor.exportedProviderKeys.joinToString(",") { "\"$it\"" }}],\n"
      )
      writer.write(
        "        \"viewModels\": [${descriptor.exportedViewModelKeys.joinToString(",") { "\"$it\"" }}],\n"
      )
      writer.write(
        "        \"screens\": [${descriptor.screens.joinToString(",") { "\"${it.packageName}.${it.name}\"" }}],\n"
      )
      writer.write(
        "        \"navKeys\": [${descriptor.screens.map { it.navKeyQualifiedName }.distinct().joinToString(",") { "\"$it\"" }}]\n"
      )
      writer.write("      }\n")

      writer.write("    }\n")
      writer.write("  ]\n")
      writer.write("}\n")
      writer.flush()
    }
  }

  private fun discoverConventionalMetadataFiles(resolver: Resolver): List<File> {
    val roots = linkedSetOf<File>()

    val firstPath = pickSourceFilePath(resolver).orEmpty()
    if (firstPath.isNotBlank()) {
      val marker = "/src/"
      val idx = firstPath.indexOf(marker)
      if (idx > 0) {
        val moduleDir = File(firstPath.substring(0, idx))
        var cursor: File? = moduleDir
        repeat(5) {
          if (cursor != null) {
            roots += cursor!!
            cursor = cursor?.parentFile
          }
        }
      }
    }

    options["ksp.projectBaseDir"]?.let { roots += File(it) }
    options["projectDir"]?.let { roots += File(it) }
    options["user.dir"]?.let { roots += File(it) }
    System.getProperty("user.dir")?.let { roots += File(it) }

    val result = linkedSetOf<File>()
    roots
      .filter { it.exists() && it.isDirectory }
      .forEach { root ->
        root
          .walkTopDown()
          .onEnter { dir ->
            val name = dir.name
            name != ".gradle" && name != "build-logic" && name != ".git" && name != "build"
          }
          .maxDepth(4)
          .filter { moduleDir ->
            moduleDir.isDirectory && moduleDir.resolve("build/generated/ksp").exists()
          }
          .forEach { moduleDir ->
            val candidates =
              listOf(
                moduleDir.resolve(
                  "build/generated/ksp/metadata/commonMain/resources/katana/metadata.json"
                ),
                moduleDir.resolve(
                  "build/generated/ksp/android/androidMain/resources/katana/metadata.json"
                ),
                moduleDir.resolve("build/generated/ksp/jvm/jvmMain/resources/katana/metadata.json"),
              )
            candidates.filter { it.exists() && it.isFile }.forEach { result += it }
          }
      }

    return result.toList()
  }

  private fun pickSourceFilePath(resolver: Resolver): String? =
    resolver
      .getAllFiles()
      .map { it.filePath }
      .firstOrNull { path -> path.contains("/src/") && !path.contains("/build/") }
      ?: resolver.getAllFiles().firstOrNull()?.filePath

  private fun parseQuotedArray(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return raw.split(',').map { it.trim().removeSurrounding("\"") }.filter { it.isNotBlank() }
  }

  private fun parseScreens(raw: String): List<ScreenInfo> {
    if (raw.isBlank()) return emptyList()
    val regex =
      Regex(
        "\\{\\s*\"name\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"packageName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"navKeyQualifiedName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"navKeySimpleName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"viewModelQualifiedName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"viewModelSimpleName\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"isFunction\"\\s*:\\s*(true|false)\\s*\\}",
        RegexOption.DOT_MATCHES_ALL,
      )
    return regex
      .findAll(raw)
      .map { match ->
        ScreenInfo(
          name = match.groupValues[1],
          packageName = match.groupValues[2],
          navKeyQualifiedName = match.groupValues[3],
          navKeySimpleName = match.groupValues[4],
          viewModelQualifiedName = match.groupValues[5],
          viewModelSimpleName = match.groupValues[6],
          isFunction = match.groupValues[7].toBoolean(),
        )
      }
      .toList()
  }
}
