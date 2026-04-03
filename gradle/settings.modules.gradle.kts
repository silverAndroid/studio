import java.io.File

val activeApps =
  (settings.extensions.extraProperties["activeApps"] as? List<*>)?.filterIsInstance<String>()
    ?: listOf("cops")

fun includeIfExists(modulePath: String) {
  val relativePath = modulePath.removePrefix(":").replace(":", "/")
  val moduleDir = File(settings.rootDir, relativePath)
  if (moduleDir.exists()) include(modulePath)
}

fun includeAppModules(app: String) {
  includeIfExists(":apps:$app:androidApp")
  includeIfExists(":apps:$app:composeApp")
  includeIfExists(":apps:$app:server")
  includeIfExists(":apps:$app:shared")
  includeIfExists(":apps:$app:webApp")

  if (app == "cops") {
    includeIfExists(":apps:$app:feature:auth:api")
    includeIfExists(":apps:$app:feature:auth:impl")
    includeIfExists(":apps:$app:feature:auth:ui")
  }
}

activeApps.forEach(::includeAppModules)

includeIfExists(":core")

includeIfExists(":core:components:button:ui")

includeIfExists(":core:components:ui")

includeIfExists(":core:katana:compiler")

includeIfExists(":core:katana:core")

includeIfExists(":core:navigation:api")

includeIfExists(":core:navigation:impl")

includeIfExists(":icons:apple")

includeIfExists(":icons:google")

includeIfExists(":icons:import-contacts")
