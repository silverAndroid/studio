extra["entryActiveApps"] = "sequence"

apply(from = "gradle/settings.modules.gradle.kts")

val includeCommonAppModules =
  settings.extensions.extraProperties["includeCommonAppModules"] as (String) -> Unit
val includeSharedModules = settings.extensions.extraProperties["includeSharedModules"] as () -> Unit

includeCommonAppModules("sequence")

includeSharedModules()
