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

include(":androidApp")

include(":composeApp")

include(":feature:auth:api")

include(":feature:auth:impl")

include(":feature:auth:ui")

include(":icons:apple")

include(":icons:google")

include(":icons:import-contacts")

include(":server")

include(":shared")

include(":shared:components:button:ui")

include(":shared:components:ui")

include(":shared:di:annotations")

include(":shared:di:compiler")

include(":shared:di:runtime")

include(":shared:di:testing")

include(":shared:navigation:api")

include(":shared:navigation:impl")
