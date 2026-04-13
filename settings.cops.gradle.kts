extra["entryActiveApps"] = "cops"

apply(from = "gradle/settings.modules.gradle.kts")

val includeCommonAppModules =
  settings.extensions.extraProperties["includeCommonAppModules"] as (String) -> Unit
val includeSharedModules = settings.extensions.extraProperties["includeSharedModules"] as () -> Unit

includeCommonAppModules("cops")

include(":apps:cops:feature:auth:api")

include(":apps:cops:feature:auth:impl")

include(":apps:cops:feature:auth:ui")

include(":apps:cops:shared:components:button:ui")

include(":apps:cops:shared:ui")

include(":apps:cops:feature:home:api")

include(":apps:cops:feature:home:impl")

include(":apps:cops:feature:home:ui")

include(":apps:cops:shared:components:card:ui")

includeSharedModules()
