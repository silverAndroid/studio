package dev.rururu.cops.shared.di.compiler.validation

import dev.rururu.cops.shared.di.compiler.model.BindingRef
import dev.rururu.cops.shared.di.compiler.model.GraphDiagnostic
import dev.rururu.cops.shared.di.compiler.model.GraphIr

class GraphValidator {
  fun validate(graph: GraphIr): List<GraphDiagnostic> {
    val diagnostics = mutableListOf<GraphDiagnostic>()

    diagnostics += findDuplicateBindings(graph)
    diagnostics += findMissingBindings(graph)
    diagnostics += findCycles(graph)
    diagnostics += findQualifierAmbiguity(graph)

    return diagnostics
  }

  private fun findDuplicateBindings(graph: GraphIr): List<GraphDiagnostic> {
    val duplicates =
      graph.bindings.groupBy { it.scope + "|" + it.key.id }.filterValues { it.size > 1 }

    return duplicates.values.map { entries ->
      GraphDiagnostic(
        message =
          "Duplicate binding for ${entries.first().key.type} in scope ${entries.first().scope}: " +
            entries.joinToString { it.implementationType },
        source = entries.first().source,
      )
    }
  }

  private fun findMissingBindings(graph: GraphIr): List<GraphDiagnostic> {
    val byScope = graph.bindings.groupBy { it.scope }
    return buildList {
      graph.bindings.forEach { binding ->
        binding.dependencies.forEach { dep ->
          val exists = graph.bindings.any { it.scope == binding.scope && it.key.id == dep.key.id }
          val setExists =
            graph.setBindings.any { it.scope == binding.scope && it.key.id == dep.key.id }
          if (!exists && !setExists) {
            add(
              GraphDiagnostic(
                message =
                  "Missing dependency ${dep.key.type} required by ${binding.implementationType}",
                source = binding.source,
              )
            )
          }
        }
      }
    }
  }

  private fun findCycles(graph: GraphIr): List<GraphDiagnostic> {
    val byKey = graph.bindings.associateBy { it.scope + "|" + it.key.id }
    val diagnostics = mutableListOf<GraphDiagnostic>()

    graph.bindings.forEach { binding ->
      val seen = linkedSetOf<String>()
      detectCycle(binding, binding, byKey, seen)?.let { cycle -> diagnostics += cycle }
    }

    return diagnostics.distinctBy { it.message }
  }

  private fun detectCycle(
    start: BindingRef,
    current: BindingRef,
    byKey: Map<String, BindingRef>,
    seen: LinkedHashSet<String>,
  ): GraphDiagnostic? {
    val currentId = current.scope + "|" + current.key.id
    if (!seen.add(currentId)) return null

    current.dependencies.forEach { dep ->
      val depId = current.scope + "|" + dep.key.id
      if (depId == start.scope + "|" + start.key.id) {
        return GraphDiagnostic(
          message = "Dependency cycle detected at ${start.key.type}",
          source = start.source,
        )
      }
      val next = byKey[depId] ?: return@forEach
      val nested = detectCycle(start, next, byKey, seen)
      if (nested != null) return nested
    }

    seen.remove(currentId)
    return null
  }

  private fun findQualifierAmbiguity(graph: GraphIr): List<GraphDiagnostic> {
    val grouped = graph.bindings.groupBy { it.scope + "|" + it.key.type }
    return grouped.values.mapNotNull { candidates ->
      val hasQualified = candidates.any { it.key.qualifier != null }
      val hasUnqualified = candidates.any { it.key.qualifier == null }
      if (hasQualified && hasUnqualified) {
        GraphDiagnostic(
          message =
            "Qualifier ambiguity for ${candidates.first().key.type} in ${candidates.first().scope}. " +
              "Mix of qualified and unqualified bindings.",
          source = candidates.first().source,
        )
      } else {
        null
      }
    }
  }
}
