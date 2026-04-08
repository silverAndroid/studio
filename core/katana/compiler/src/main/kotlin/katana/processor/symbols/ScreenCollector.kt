package katana.processor.symbols

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSType
import katana.processor.KatanaProcessorException
import katana.processor.model.ScreenInfo

class ScreenCollector(private val logger: KSPLogger) {
  fun validateAndCollectScreens(
    screens: List<KSAnnotated>,
    viewModels: List<KSClassDeclaration>,
  ): List<ScreenInfo> {
    val infos = mutableListOf<ScreenInfo>()
    screens.forEach { screen ->
      val screenAnnotation = screen.annotations.first { it.shortName.asString() == "Screen" }

      val navKeyType =
        screenAnnotation.arguments.first { it.name?.asString() == "navKey" }.value as KSType
      val navKeyQualifiedName = navKeyType.declaration.qualifiedName?.asString() ?: ""
      val navKeySimpleName = navKeyType.declaration.simpleName.asString()

      val explicitVm =
        screenAnnotation.arguments.firstOrNull { it.name?.asString() == "viewModel" }?.value
          as? KSType
      val explicitVmName = explicitVm?.declaration?.qualifiedName?.asString()

      val screenName =
        when (screen) {
          is KSClassDeclaration -> screen.simpleName.asString()
          is KSFunctionDeclaration -> screen.simpleName.asString()
          else -> "Unknown"
        }

      val screenPackage =
        when (screen) {
          is KSClassDeclaration -> screen.packageName.asString()
          is KSFunctionDeclaration -> screen.packageName.asString()
          else -> ""
        }

      val candidates = mutableListOf<KSClassDeclaration>()
      if (explicitVmName != null && explicitVmName != "kotlin.Any") {
        val found = viewModels.find { it.qualifiedName?.asString() == explicitVmName }
        if (found != null) {
          candidates += found
        } else {
          val message =
            "Explicitly provided ViewModel '$explicitVmName' for @Screen '$screenName' is not a local @KatanaViewModel."
          logger.error(message, screen)
          throw KatanaProcessorException(message)
        }
      } else {
        val byName = viewModels.find { it.simpleName.asString() == "${screenName}ViewModel" }
        if (byName != null) {
          candidates += byName
        } else {
          candidates += viewModels.filter { it.packageName.asString() == screenPackage }
        }
      }

      val unique = candidates.distinct()
      when {
        unique.size > 1 -> {
          val message =
            "ViewModel ambiguity for @Screen '$screenName' in package '$screenPackage': ${unique.map { it.simpleName.asString() }.joinToString(", ")}. Use @Screen(viewModel = ...)."
          logger.error(message, screen)
          throw KatanaProcessorException(message)
        }

        unique.isEmpty() -> {
          val message =
            "No @KatanaViewModel found for @Screen '$screenName' in package '$screenPackage'."
          logger.error(message, screen)
          throw KatanaProcessorException(message)
        }

        else -> {
          val vm = unique.first()
          infos +=
            ScreenInfo(
              name = screenName,
              packageName = screenPackage,
              navKeyQualifiedName = navKeyQualifiedName,
              navKeySimpleName = navKeySimpleName,
              viewModelQualifiedName = vm.qualifiedName?.asString() ?: "",
              viewModelSimpleName = vm.simpleName.asString(),
              isFunction = screen is KSFunctionDeclaration,
            )
        }
      }
    }
    return infos
  }
}
