package dev.rururu.cops.shared.di.compiler

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import dev.rururu.cops.shared.di.compiler.codegen.StaticGraphCodeGenerator
import dev.rururu.cops.shared.di.compiler.resolver.GraphResolver
import dev.rururu.cops.shared.di.compiler.validation.GraphValidator

class DiSymbolProcessorProvider : SymbolProcessorProvider {
  override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
    DiSymbolProcessor(environment.codeGenerator, environment.logger)
}

private class DiSymbolProcessor(
  private val codeGenerator: CodeGenerator,
  private val logger: KSPLogger,
) : SymbolProcessor {
  private var generated = false

  override fun process(resolver: Resolver): List<KSAnnotated> {
    if (generated) return emptyList()

    val graph = GraphResolver(logger).resolve(resolver)
    val diagnostics = GraphValidator().validate(graph)

    if (diagnostics.isNotEmpty()) {
      diagnostics.forEach { logger.error(it.message) }
      return emptyList()
    }

    val hasWork =
      graph.roots.isNotEmpty() || graph.setBindings.isNotEmpty() || graph.bindings.isNotEmpty()
    if (!hasWork) {
      logger.info("Skipping DI generation this round: no discoverable symbols yet")
      return emptyList()
    }

    StaticGraphCodeGenerator(codeGenerator).generate(graph)
    logger.info(
      "Generated static DI graph with ${graph.bindings.size} bindings, ${graph.setBindings.size} set bindings, ${graph.roots.size} root(s)"
    )
    generated = true

    return emptyList()
  }
}
