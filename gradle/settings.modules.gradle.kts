import java.io.File

fun includeIfExists(modulePath: String) {
  val relativePath = modulePath.removePrefix(":").replace(":", "/")
  val moduleDir = File(settings.rootDir, relativePath)
  if (moduleDir.exists()) include(modulePath)
}

val includeCommonAppModules: (String) -> Unit = { app ->
  includeIfExists(":apps:$app:androidApp")
  includeIfExists(":apps:$app:composeApp")
  includeIfExists(":apps:$app:server")
  includeIfExists(":apps:$app:shared")
  includeIfExists(":apps:$app:webApp")
}

val includeSharedModules: () -> Unit = {
  includeIfExists(":core")
  includeIfExists(":core:forms")
  includeIfExists(":katana:compiler")
  includeIfExists(":katana:core")
  includeIfExists(":core:navigation:api")
  includeIfExists(":core:navigation:impl")
  includeIfExists(":core:snackbar:api")
  includeIfExists(":core:snackbar:impl")
  includeIfExists(":core:ui-model")
  includeIfExists(":icons:apple")
  includeIfExists(":icons:google")
  includeIfExists(":icons:import-contacts")
  includeIfExists(":icons:close")
  includeIfExists(":icons:add")
  includeIfExists(":icons:remove")
  includeIfExists(":icons:arrow-forward")
}

settings.extensions.extraProperties["includeCommonAppModules"] = includeCommonAppModules

settings.extensions.extraProperties["includeSharedModules"] = includeSharedModules
