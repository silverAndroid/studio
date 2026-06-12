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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class MetadataSupport(
  private val codeGenerator: CodeGenerator,
  private val logger: KSPLogger,
  private val options: Map<String, String>,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
    encodeDefaults = true
  }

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
      val content = runCatching { url.readText() }.getOrNull()
      if (content == null) {
        logger.warn("[Katana] Skipped missing or unreadable metadata file: $source")
        return@forEach
      }
      val decoded =
        runCatching { json.decodeFromString(MetadataDocument.serializer(), content) }
          .getOrElse {
            logger.warn("[Katana] Failed to parse metadata from '$source': ${it.message}")
            return@forEach
          }

      decoded.subcomponents.forEach { item ->
        val descriptor = item.toDomain(source)

        val existingIndex =
          descriptors.indexOfFirst {
            it.subcomponentQualifiedName == descriptor.subcomponentQualifiedName
          }
        if (existingIndex != -1) {
          val existing = descriptors[existingIndex]
          if (existing.sourceModuleId != descriptor.sourceModuleId) {
            onAggregationError(
              "[Katana] Duplicate subcomponent descriptor '${descriptor.subcomponentQualifiedName}' across different modules: '${existing.sourceModuleId}' vs '${descriptor.sourceModuleId}'."
            )
          } else {
            descriptors[existingIndex] =
              existing.copy(
                exportedProviderKeys =
                  (existing.exportedProviderKeys + descriptor.exportedProviderKeys)
                    .distinct()
                    .sorted(),
                singletonProviderKeys =
                  (existing.singletonProviderKeys + descriptor.singletonProviderKeys)
                    .distinct()
                    .sorted(),
                exportedViewModelKeys =
                  (existing.exportedViewModelKeys + descriptor.exportedViewModelKeys)
                    .distinct()
                    .sorted(),
                screens =
                  (existing.screens + descriptor.screens).distinctBy {
                    "${it.packageName}.${it.name}"
                  },
                requiredProviderKeys =
                  (existing.requiredProviderKeys + descriptor.requiredProviderKeys)
                    .distinct()
                    .sorted(),
              )
          }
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

    val document =
      MetadataDocument(
        schemaVersion = 3,
        subcomponents = listOf(MetadataSubcomponent.fromDomain(descriptor)),
      )

    file.use { outputStream ->
      outputStream.bufferedWriter().use { writer ->
        writer.write(json.encodeToString(MetadataDocument.serializer(), document))
      }
    }
  }

  private fun discoverConventionalMetadataFiles(resolver: Resolver): List<File> {
    val roots = linkedSetOf<File>()

    var currentModuleDir: File? = null
    val firstPath = pickSourceFilePath(resolver).orEmpty()
    if (firstPath.isNotBlank()) {
      val marker = "/src/"
      val idx = firstPath.indexOf(marker)
      if (idx > 0) {
        val moduleDir = File(firstPath.substring(0, idx))
        currentModuleDir = moduleDir
        var cursor: File? = moduleDir
        repeat(5) {
          if (cursor != null) {
            roots += cursor
            cursor = cursor.parentFile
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
            if (
              currentModuleDir != null && moduleDir.canonicalPath == currentModuleDir.canonicalPath
            ) {
              return@forEach
            }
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
}

@Serializable
private data class MetadataDocument(
  val schemaVersion: Int,
  val subcomponents: List<MetadataSubcomponent>,
)

@Serializable
private data class MetadataSubcomponent(
  val sourceModuleId: String,
  val sourceMetadata: String,
  val subcomponentQualifiedName: String,
  val exportedProviderKeys: List<String> = emptyList(),
  val singletonProviderKeys: List<String> = emptyList(),
  val exportedViewModelKeys: List<String> = emptyList(),
  val screens: List<MetadataScreen> = emptyList(),
  val requiredProviderKeys: List<String> = emptyList(),
  val capabilities: MetadataCapabilities? = null,
) {
  fun toDomain(source: String): SubcomponentDescriptor =
    SubcomponentDescriptor(
      sourceModuleId = sourceModuleId,
      sourceMetadata = sourceMetadata.ifBlank { source },
      subcomponentQualifiedName = subcomponentQualifiedName,
      exportedProviderKeys = exportedProviderKeys,
      singletonProviderKeys = singletonProviderKeys,
      exportedViewModelKeys = exportedViewModelKeys,
      screens = screens.map { it.toDomain() },
      requiredProviderKeys = requiredProviderKeys,
    )

  companion object {
    fun fromDomain(descriptor: SubcomponentDescriptor): MetadataSubcomponent =
      MetadataSubcomponent(
        sourceModuleId = descriptor.sourceModuleId,
        sourceMetadata = descriptor.sourceMetadata,
        subcomponentQualifiedName = descriptor.subcomponentQualifiedName,
        exportedProviderKeys = descriptor.exportedProviderKeys,
        singletonProviderKeys = descriptor.singletonProviderKeys,
        exportedViewModelKeys = descriptor.exportedViewModelKeys,
        screens = descriptor.screens.map(MetadataScreen::fromDomain),
        requiredProviderKeys = descriptor.requiredProviderKeys,
        capabilities =
          MetadataCapabilities(
            providers = descriptor.exportedProviderKeys,
            singletonProviders = descriptor.singletonProviderKeys,
            viewModels = descriptor.exportedViewModelKeys,
            screens = descriptor.screens.map { "${it.packageName}.${it.name}" },
            navKeys = descriptor.screens.map { it.navKeyQualifiedName }.distinct(),
            requiredProviders = descriptor.requiredProviderKeys,
          ),
      )
  }
}

@Serializable
private data class MetadataScreen(
  val name: String,
  val packageName: String,
  val navKeyQualifiedName: String,
  val navKeySimpleName: String,
  val viewModelQualifiedName: String,
  val viewModelSimpleName: String,
  val isFunction: Boolean,
) {
  fun toDomain(): ScreenInfo =
    ScreenInfo(
      name = name,
      packageName = packageName,
      navKeyQualifiedName = navKeyQualifiedName,
      navKeySimpleName = navKeySimpleName,
      viewModelQualifiedName = viewModelQualifiedName,
      viewModelSimpleName = viewModelSimpleName,
      isFunction = isFunction,
    )

  companion object {
    fun fromDomain(screen: ScreenInfo): MetadataScreen =
      MetadataScreen(
        name = screen.name,
        packageName = screen.packageName,
        navKeyQualifiedName = screen.navKeyQualifiedName,
        navKeySimpleName = screen.navKeySimpleName,
        viewModelQualifiedName = screen.viewModelQualifiedName,
        viewModelSimpleName = screen.viewModelSimpleName,
        isFunction = screen.isFunction,
      )
  }
}

@Serializable
private data class MetadataCapabilities(
  val providers: List<String> = emptyList(),
  val singletonProviders: List<String> = emptyList(),
  val viewModels: List<String> = emptyList(),
  val screens: List<String> = emptyList(),
  val navKeys: List<String> = emptyList(),
  val requiredProviders: List<String> = emptyList(),
)
