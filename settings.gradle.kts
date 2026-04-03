rootProject.name = "cops"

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

val entryActiveApps = settings.extensions.extraProperties.properties["entryActiveApps"] as? String
val activeAppsProperty =
  providers.gradleProperty("activeApps").orElse(entryActiveApps ?: "cops").get()
val activeApps =
  activeAppsProperty.split(",").map(String::trim).filter(String::isNotEmpty).distinct()

settings.extensions.extraProperties["activeApps"] = activeApps

apply(from = "gradle/settings.modules.gradle.kts")
