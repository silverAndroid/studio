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

  when (app) {
    "cops" -> {
      include(":apps:cops:feature:auth:api")
      include(":apps:cops:feature:auth:impl")
      include(":apps:cops:feature:auth:ui")
      include(":apps:cops:shared:components:button:ui")
      include(":apps:cops:shared:components:ui")
    }

    "grimoire" -> {
      include(":apps:grimoire:feature:home:api")
      include(":apps:grimoire:feature:home:impl")
      include(":apps:grimoire:feature:home:ui")
      include(":apps:grimoire:shared:jellyfin:api")
      include(":apps:grimoire:shared:jellyfin:impl")
      include(":apps:grimoire:feature:auth:api")
      include(":apps:grimoire:feature:auth:impl")
      include(":apps:grimoire:feature:auth:ui")
    }
  }

  if (app == "cops") {
    include(":apps:cops:shared:components:button:ui")
  }
}

activeApps.forEach(::includeAppModules)

includeIfExists(":core")

includeIfExists(":core:forms")

includeIfExists(":core:katana:compiler")

includeIfExists(":core:katana:core")

includeIfExists(":core:navigation:api")

includeIfExists(":core:navigation:impl")

includeIfExists(":icons:apple")

includeIfExists(":icons:google")

includeIfExists(":icons:import-contacts")
