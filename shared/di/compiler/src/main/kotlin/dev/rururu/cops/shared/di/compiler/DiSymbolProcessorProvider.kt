package dev.rururu.cops.shared.di.compiler

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.validate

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
    val invalidSymbols = mutableListOf<KSAnnotated>()

    val intoSetContributors =
      resolver
        .getSymbolsWithAnnotation("dev.rururu.cops.shared.di.annotations.ContributesIntoSet")
        .onEach { if (!it.validate()) invalidSymbols += it }
        .filterIsInstance<KSClassDeclaration>()
        .mapNotNull { it.qualifiedName?.asString() }
        .sorted()
        .toList()

    if (!generated) {
      val body = intoSetContributors.joinToString(",\n") { "    \"$it\"" }

      codeGenerator
        .createNewFile(
          dependencies = Dependencies(false),
          packageName = "dev.rururu.cops.shared.di.generated",
          fileName = "GeneratedSetContributors",
        )
        .use { out ->
          out.write(
            ("package dev.rururu.cops.shared.di.generated\n\n" +
                "object GeneratedSetContributors {\n" +
                "  val fqcn: Set<String> = setOf(\n$body\n  )\n" +
                "}\n")
              .toByteArray()
          )
        }

      logger.info("DI processor generated ${intoSetContributors.size} set contributors")
      generated = true
    }

    return invalidSymbols
  }
}
