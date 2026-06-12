package katana.processor.codegen

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.ksp.writeTo
import katana.processor.util.findQualifier

class AndroidEntryPointGenerator(private val codeGenerator: CodeGenerator) {
  fun generate(entryPoints: List<KSClassDeclaration>) {
    if (entryPoints.isEmpty()) return

    val sourceFiles = entryPoints.mapNotNull { it.containingFile }.distinct()

    // 1. Generate katana.generated.KatanaAndroidExtensions.kt
    val extensionsPackage = "katana.generated"
    val extensionsClass = "KatanaAndroidExtensions"
    val componentClass = ClassName("katana.generated", "KatanaComponent")
    val contextClass = ClassName("android.content", "Context")

    val extensionsFile =
      FileSpec.builder(extensionsPackage, extensionsClass)
        .addProperty(
          PropertySpec.builder(
              "cachedComponent",
              componentClass.copy(nullable = true),
              KModifier.PRIVATE,
            )
            .mutable(true)
            .initializer("null")
            .build()
        )
        .addProperty(
          PropertySpec.builder("katanaComponent", componentClass)
            .receiver(contextClass)
            .getter(
              FunSpec.getterBuilder()
                .addCode(
                  "return cachedComponent ?: KatanaComponent(%T().apply {\n" +
                    "  set(%T.APPLICATION_CONTEXT, applicationContext)\n" +
                    "}).also { cachedComponent = it }\n",
                  ClassName("androidx.lifecycle.viewmodel", "MutableCreationExtras"),
                  ClassName("katana", "KatanaCreationExtras"),
                )
                .build()
            )
            .build()
        )
        .build()

    try {
      extensionsFile.writeTo(
        codeGenerator = codeGenerator,
        aggregating = true,
        originatingKSFiles = sourceFiles,
      )
    } catch (_: Exception) {}

    // 2. Generate individual entry point extensions
    for (entryPoint in entryPoints) {
      val packageName = entryPoint.packageName.asString()
      val className = entryPoint.simpleName.asString()
      val entryPointClass = ClassName(packageName, className)

      val originatingFile = entryPoint.containingFile
      val originatingFiles = if (originatingFile != null) listOf(originatingFile) else emptyList()

      // Find all @Inject properties
      val injectProperties =
        entryPoint.declarations
          .filterIsInstance<KSPropertyDeclaration>()
          .filter { prop ->
            prop.annotations.any {
              it.annotationType.resolve().declaration.qualifiedName?.asString() == "katana.Inject"
            }
          }
          .toList()

      val isContext = entryPoint.isSubclassOf("android.content.Context")

      val injectFunBuilder = FunSpec.builder("katanaInject").receiver(entryPointClass)

      if (isContext) {
        // No arguments, uses `this.applicationContext`
        injectFunBuilder.addCode(
          "val component = (this as %T).applicationContext.katanaComponent\n",
          contextClass,
        )
      } else {
        // Requires a context argument
        injectFunBuilder.addParameter(ParameterSpec.builder("context", contextClass).build())
        injectFunBuilder.addCode("val component = context.applicationContext.katanaComponent\n")
      }

      for (prop in injectProperties) {
        val propName = prop.simpleName.asString()
        val propTypeDec = prop.type.resolve().declaration
        val propTypeFqcn =
          propTypeDec.qualifiedName?.asString() ?: propTypeDec.simpleName.asString()
        val propTypeClass = ClassName.bestGuess(propTypeFqcn)

        val qualifier = findQualifier(prop)
        if (qualifier != null) {
          injectFunBuilder.addCode(
            "this.%N = component.injectQualified(%T::class, %S)\n",
            propName,
            propTypeClass,
            qualifier,
          )
        } else {
          injectFunBuilder.addCode(
            "this.%N = component.injectQualified(%T::class, null)\n",
            propName,
            propTypeClass,
          )
        }
      }

      val entryPointFile =
        FileSpec.builder(packageName, "${className}_KatanaInject")
          .addImport("katana.generated", "katanaComponent")
          .addFunction(injectFunBuilder.build())
          .build()

      try {
        entryPointFile.writeTo(
          codeGenerator = codeGenerator,
          aggregating = false,
          originatingKSFiles = originatingFiles,
        )
      } catch (_: Exception) {}
    }
  }

  private fun KSClassDeclaration.isSubclassOf(qualifiedName: String): Boolean {
    if (this.qualifiedName?.asString() == qualifiedName) return true
    return superTypes.any { typeRef ->
      val decl = typeRef.resolve().declaration
      decl is KSClassDeclaration && decl.isSubclassOf(qualifiedName)
    }
  }
}
