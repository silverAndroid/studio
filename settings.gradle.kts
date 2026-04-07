rootProject.name = "studio"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
  repositories {
    google {
      mavenContent {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        includeGroupAndSubgroups("com.google")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositories {
    google {
      mavenContent {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        includeGroupAndSubgroups("com.google")
      }
    }
    mavenCentral()
  }
}

includeBuild("build-logic")

val localPropertiesFile = file("local.properties")
val localProperties =
  java.util.Properties().apply {
    if (localPropertiesFile.exists()) {
      localPropertiesFile.inputStream().use(::load)
    }
  }

val localActiveApps = localProperties.getProperty("activeApps")
val entryActiveApps = settings.extensions.extraProperties.properties["entryActiveApps"] as? String
val activeAppsProperty =
  providers.gradleProperty("activeApps").orElse(entryActiveApps ?: localActiveApps ?: "cops").get()
val activeApps =
  activeAppsProperty.split(",").map(String::trim).filter(String::isNotEmpty).distinct()

settings.extensions.extraProperties["activeApps"] = activeApps

apply(from = "gradle/settings.modules.gradle.kts")

val includeCommonAppModules =
  settings.extensions.extraProperties["includeCommonAppModules"] as (String) -> Unit
val includeSharedModules = settings.extensions.extraProperties["includeSharedModules"] as () -> Unit

activeApps.forEach {
  includeCommonAppModules(it)
  apply(from = "settings.$it.gradle.kts")
}

includeSharedModules()
