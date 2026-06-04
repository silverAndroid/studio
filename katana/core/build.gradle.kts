import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.androidLibrary)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.kotlinMultiplatform)

  //    jacoco
}

kotlin {
  jvm { compilerOptions { jvmTarget = JvmTarget.JVM_11 } }
  android {
    namespace = "katana.core"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()
    compilerOptions { jvmTarget = JvmTarget.JVM_11 }
  }
  iosX64()
  iosArm64()
  iosSimulatorArm64()
  js {
    browser()
    binaries.executable()
  }
  @OptIn(ExperimentalWasmDsl::class)
  wasmJs {
    browser()
    binaries.executable()
  }

  sourceSets {
    val commonMain by getting {
      dependencies {
        api(libs.androidx.lifecycle.viewmodelCompose)
        api(libs.navigation3)
      }
    }
    val commonTest by getting {
      dependencies {
        @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
        implementation(compose.uiTest)
        implementation(kotlin("test"))
      }
    }
  }
}

// tasks.register<JacocoReport>("jvmTestCoverage") {
//    dependsOn("jvmTest")
//    group = "Verification"
//    description = "Generate Jacoco coverage reports for the JVM target."
//
//    reports {
//        xml.required.set(true)
//        html.required.set(true)
//    }
//
//    val classDirectories =
// fileTree("${project.layout.buildDirectory.get()}/classes/kotlin/jvm/main")
//    val sourceDirectories = files("src/commonMain/kotlin", "src/jvmMain/kotlin")
//    val executionData = fileTree(project.layout.buildDirectory.get()) {
//        include("jacoco/jvmTest.exec")
//    }
//
//    this.classDirectories.setFrom(classDirectories)
//    this.sourceDirectories.setFrom(sourceDirectories)
//    this.executionData.setFrom(executionData)
// }
