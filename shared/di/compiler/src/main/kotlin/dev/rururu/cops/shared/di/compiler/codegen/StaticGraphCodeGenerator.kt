package dev.rururu.cops.shared.di.compiler.codegen

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import dev.rururu.cops.shared.di.compiler.model.BindingRef
import dev.rururu.cops.shared.di.compiler.model.GraphIr
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.jar.JarFile

class StaticGraphCodeGenerator(private val codeGenerator: CodeGenerator) {
  fun generate(graph: GraphIr) {
    generateSetContributionIndex(graph)
    if (!graph.isAggregatorModule || graph.roots.isEmpty()) return

    val root = graph.roots.first()
    val appPackage = root.componentType.substringBeforeLast('.')
    val appGraphName = root.componentType.substringAfterLast('.')

    val byKey = graph.bindings.filter { it.scope == root.scope }.associateBy { it.key.id }
    val localSetByType =
      graph.setBindings
        .filter { it.scope == root.scope }
        .groupBy { it.key.type }
        .mapValues { (_, refs) -> refs.map { it.implementationType } }
    val externalSetByType = loadExternalSetBindings(root.scope)
    val setByType =
      (localSetByType.keys + externalSetByType.keys).associateWith { type ->
        (localSetByType[type].orEmpty() + externalSetByType[type].orEmpty()).distinct()
      }
    val allBindingsByScope = graph.bindings.groupBy { it.scope }

    val providerFunctions =
      graph.bindings
        .filter { it.scope == root.scope }
        .joinToString("\n\n") { binding -> providerFunction(binding, byKey, setByType) }

    val requestAssignments =
      root.requests.joinToString(",\n      ") { request ->
        val binding =
          byKey[request.key.id]
            ?: allBindingsByScope[root.scope].orEmpty().firstOrNull { candidate ->
              candidate.implementationType == request.key.type
            }

        if (binding != null) {
          "${request.propertyName} = provide_${sanitize(binding.key.type)}()"
        } else {
          syntheticRootAssignment(request.propertyName, request.key.type, setByType)
        }
      }

    codeGenerator.createNewFile(Dependencies(false), appPackage, "GeneratedAppGraph").use { out ->
      out.write(
        ("""
            package $appPackage

            internal object GeneratedAppGraph {
              internal fun create(): $appGraphName {
                return AppGraphImpl(
                  $requestAssignments
                )
              }

              $providerFunctions
            }
            """
            .trimIndent())
          .toByteArray()
      )
    }

    codeGenerator
      .createNewFile(
        Dependencies(false),
        "dev.rururu.cops.shared.di.generated",
        "GeneratedAssistedFactories",
      )
      .use { out ->
        out.write(
          ("""
          package dev.rururu.cops.shared.di.generated

          import dev.rururu.cops.shared.di.runtime.JsonStringArgsDecoder
          import dev.rururu.cops.shared.di.runtime.StringArgsDecoder

          object GeneratedAssistedFactories {
            fun <A> decoder(serializer: kotlinx.serialization.KSerializer<A>): StringArgsDecoder<A> =
              JsonStringArgsDecoder(serializer)
          }
          """
            .trimIndent())
            .toByteArray()
        )
      }
  }

  private fun generateSetContributionIndex(graph: GraphIr) {
    val lines =
      graph.setBindings
        .map { binding -> "${binding.scope}|${binding.key.type}|${binding.implementationType}" }
        .distinct()
        .sorted()
    codeGenerator
      .createNewFileByPath(
        Dependencies(false),
        path = "META-INF/cops-di/set-contributions",
        extensionName = "txt",
      )
      .use { out -> out.write(lines.joinToString("\n").toByteArray()) }
  }

  private fun loadExternalSetBindings(scope: String): Map<String, List<String>> {
    val byType = mutableMapOf<String, MutableList<String>>()

    val classpathResources =
      javaClass.classLoader.getResources("META-INF/cops-di/set-contributions.txt")
    while (classpathResources.hasMoreElements()) {
      val url = classpathResources.nextElement()
      BufferedReader(InputStreamReader(url.openStream())).use { reader ->
        collectScopedSetBindings(reader.lineSequence(), scope, byType)
      }
    }

    // KSP generated resources across project modules
    val workspaceRoot = File(System.getProperty("user.dir"))
    workspaceRoot
      .walkTopDown()
      .filter {
        it.isFile &&
          it.path.endsWith(
            "/build/generated/ksp/metadata/commonMain/resources/META-INF/cops-di/set-contributions.txt"
          )
      }
      .forEach { file ->
        BufferedReader(file.reader()).use { reader ->
          collectScopedSetBindings(reader.lineSequence(), scope, byType)
        }
      }

    // Dependency jars on processor classpath (other modules)
    val processorClasspath = System.getProperty("java.class.path")
    if (!processorClasspath.isNullOrBlank()) {
      processorClasspath
        .split(File.pathSeparator)
        .asSequence()
        .filter { it.endsWith(".jar") }
        .forEach { jarPath ->
          runCatching {
              JarFile(jarPath).use { jar ->
                val entry = jar.getJarEntry("META-INF/cops-di/set-contributions.txt") ?: return@use
                jar.getInputStream(entry).bufferedReader().use { reader ->
                  collectScopedSetBindings(reader.lineSequence(), scope, byType)
                }
              }
            }
            .getOrNull()
        }
    }

    return byType.mapValues { (_, impls) -> impls.distinct() }
  }

  private fun collectScopedSetBindings(
    lines: Sequence<String>,
    scope: String,
    byType: MutableMap<String, MutableList<String>>,
  ) {
    val scopeSimpleName = scope.substringAfterLast('.')
    lines
      .filter { it.isNotBlank() }
      .forEach { line ->
        val parts = line.split('|', limit = 3)
        val indexedScope = parts.getOrNull(0).orEmpty()
        val scopeMatches = indexedScope == scope || indexedScope == scopeSimpleName
        if (parts.size == 3 && scopeMatches) {
          byType.getOrPut(parts[1]) { mutableListOf() }.add(parts[2])
        }
      }
  }

  private fun providerFunction(
    binding: BindingRef,
    byKey: Map<String, BindingRef>,
    setByType: Map<String, List<String>>,
  ): String {
    val deps =
      binding.dependencies.joinToString(", ") { dep ->
        if (dep.lazy) {
          "lazy { ${dependencyExpr(dep.key.id, dep.setElementType, byKey, setByType)} }"
        } else {
          dependencyExpr(dep.key.id, dep.setElementType, byKey, setByType)
        }
      }

    val impl =
      if (binding.isObject) {
        binding.implementationType.substringAfterLast('.')
      } else {
        "${binding.implementationType}($deps)"
      }

    return "private fun provide_${sanitize(binding.key.type)}(): ${binding.key.type} = $impl"
  }

  private fun dependencyExpr(
    keyId: String,
    setElementType: String?,
    byKey: Map<String, BindingRef>,
    setByType: Map<String, List<String>>,
  ): String {
    val target = byKey[keyId]
    if (target != null) return "provide_${sanitize(target.key.type)}()"

    if (setElementType != null) {
      val set = setByType[setElementType].orEmpty()
      if (set.isNotEmpty()) return "setOf(${set.joinToString { instanceRef(it) }})"
      return "emptySet()"
    }

    val plainType = keyId.substringBefore('|')
    val set = setByType[plainType].orEmpty()
    return if (set.isNotEmpty()) {
      "setOf(${set.joinToString { instanceRef(it) }})"
    } else {
      "error(\"Missing dependency: $plainType\")"
    }
  }

  private fun syntheticRootAssignment(
    propertyName: String,
    type: String,
    setByType: Map<String, List<String>>,
  ): String {
    val serializerContributors =
      setByType["dev.rururu.cops.shared.navigation.api.NavKeySerializerContributor"].orEmpty()
    val destinationContributors =
      setByType["dev.rururu.cops.shared.navigation.api.DestinationEntryContributor"].orEmpty()

    return when (type) {
      "dev.rururu.cops.shared.navigation.api.NavHostConfigProvider" ->
        "$propertyName = dev.rururu.cops.shared.navigation.impl.DefaultNavHostConfigProvider(startRouteProvider = DefaultStartRouteProvider, routeSerializerContributors = setOf(${serializerContributors.joinToString { instanceRef(it) }}))"

      "dev.rururu.cops.shared.navigation.api.DestinationEntryProvider" ->
        "$propertyName = dev.rururu.cops.shared.navigation.impl.DefaultDestinationEntryProvider(contributors = setOf(${destinationContributors.joinToString { instanceRef(it) }}))"

      "dev.rururu.cops.shared.navigation.api.NavigatorFactory" ->
        "$propertyName = dev.rururu.cops.shared.navigation.impl.DefaultNavigatorFactory()"

      else -> "$propertyName = error(\"Missing binding for $type\")"
    }
  }

  private fun instanceRef(qualifiedName: String): String = qualifiedName

  private fun sanitize(type: String): String =
    type.replace('.', '_').replace('<', '_').replace('>', '_').replace(',', '_').replace(' ', '_')
}
