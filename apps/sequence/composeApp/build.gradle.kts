plugins {
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.kotlinSerialization)
  alias(libs.plugins.ksp)
}

kotlin {
  jvm("desktop")

  sourceSets {
    val desktopMain by getting {
      dependencies {
        implementation(projects.core.katana.core)

        implementation(libs.compose.material3)

        implementation("org.eclipse.jgit:org.eclipse.jgit:6.8.0.202311291450-r")
        implementation(compose.desktop.currentOs)
        implementation(libs.kotlinx.coroutines.core)
        implementation(libs.kotlinx.serialization.json)
        implementation(libs.ktor.client)
      }
    }
  }
}

dependencies { add("kspDesktop", projects.core.katana.compiler) }

compose.desktop {
  application {
    mainClass = "dev.rururu.sequence.compose.MainKt"
    nativeDistributions {
      targetFormats(
        org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg,
        org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
        org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb,
      )
      packageName = "Sequence"
      packageVersion = "1.0.0"
    }
  }
}
