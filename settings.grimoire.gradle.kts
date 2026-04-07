extra["entryActiveApps"] = "grimoire"

apply(from = "gradle/settings.modules.gradle.kts")

val includeCommonAppModules =
  settings.extensions.extraProperties["includeCommonAppModules"] as (String) -> Unit
val includeSharedModules = settings.extensions.extraProperties["includeSharedModules"] as () -> Unit

includeCommonAppModules("grimoire")

include(":apps:grimoire:feature:home:api")

include(":apps:grimoire:feature:home:impl")

include(":apps:grimoire:feature:home:ui")

include(":apps:grimoire:shared:jellyfin:api")

include(":apps:grimoire:shared:jellyfin:impl")

include(":apps:grimoire:feature:auth:api")

include(":apps:grimoire:feature:auth:impl")

include(":apps:grimoire:feature:auth:ui")

includeSharedModules()
