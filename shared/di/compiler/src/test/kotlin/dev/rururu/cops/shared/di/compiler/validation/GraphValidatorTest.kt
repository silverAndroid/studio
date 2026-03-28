package dev.rururu.cops.shared.di.compiler.validation

import dev.rururu.cops.shared.di.compiler.model.BindingKind
import dev.rururu.cops.shared.di.compiler.model.BindingRef
import dev.rururu.cops.shared.di.compiler.model.ComponentRootRef
import dev.rururu.cops.shared.di.compiler.model.DependencyRef
import dev.rururu.cops.shared.di.compiler.model.GraphIr
import dev.rururu.cops.shared.di.compiler.model.KeyRef
import dev.rururu.cops.shared.di.compiler.model.QualifierRef
import dev.rururu.cops.shared.di.compiler.model.RootRequestRef
import kotlin.test.Test
import kotlin.test.assertTrue

class GraphValidatorTest {
  private val validator = GraphValidator()

  @Test
  fun duplicateBindings_areReported() {
    val key = KeyRef("foo.Api")
    val graph =
      GraphIr(
        bindings = listOf(binding("foo.ImplA", key), binding("foo.ImplB", key)),
        setBindings = emptyList(),
        roots = emptyList(),
        isAggregatorModule = false,
      )

    val diagnostics = validator.validate(graph)
    assertTrue(diagnostics.any { it.message.contains("Duplicate binding") })
  }

  @Test
  fun dependencyCycles_areReported() {
    val a = KeyRef("foo.A")
    val b = KeyRef("foo.B")
    val graph =
      GraphIr(
        bindings =
          listOf(
            binding("foo.AImpl", a, dependencies = listOf(DependencyRef(b))),
            binding("foo.BImpl", b, dependencies = listOf(DependencyRef(a))),
          ),
        setBindings = emptyList(),
        roots = emptyList(),
        isAggregatorModule = false,
      )

    val diagnostics = validator.validate(graph)
    assertTrue(diagnostics.any { it.message.contains("cycle", ignoreCase = true) })
  }

  @Test
  fun missingDependencies_areReported() {
    val graph =
      GraphIr(
        bindings =
          listOf(
            binding(
              "foo.Impl",
              KeyRef("foo.Api"),
              dependencies = listOf(DependencyRef(KeyRef("foo.Missing"))),
            )
          ),
        setBindings = emptyList(),
        roots =
          listOf(
            ComponentRootRef(
              componentType = "foo.Root",
              scope = "scope",
              requests = listOf(RootRequestRef("api", KeyRef("foo.Api"))),
            )
          ),
        isAggregatorModule = true,
      )

    val diagnostics = validator.validate(graph)
    assertTrue(diagnostics.any { it.message.contains("Missing dependency") })
  }

  @Test
  fun qualifierAmbiguity_isReported() {
    val keyA = KeyRef("foo.Api")
    val keyB = KeyRef("foo.Api", qualifier = QualifierRef("dev.Named", "x"))
    val graph =
      GraphIr(
        bindings = listOf(binding("foo.A", keyA), binding("foo.B", keyB)),
        setBindings = emptyList(),
        roots = emptyList(),
        isAggregatorModule = false,
      )

    val diagnostics = validator.validate(graph)
    assertTrue(diagnostics.any { it.message.contains("Qualifier ambiguity") })
  }

  private fun binding(
    impl: String,
    key: KeyRef,
    dependencies: List<DependencyRef> = emptyList(),
  ): BindingRef =
    BindingRef(
      key = key,
      implementationType = impl,
      scope = "scope",
      kind = BindingKind.CONTRIBUTES_BINDING,
      dependencies = dependencies,
      source = impl,
    )
}
