package dev.rururu.formatters

import kotlin.test.Test
import kotlin.test.assertEquals

class BuildGradleDependenciesSorterTest {
  private val sorter = BuildGradleDependenciesSorter()

  @Test
  fun `sorts dependencies with projects first and grouped libs`() {
    val input =
      """
      dependencies {
          implementation(libs.compose.ui)
          implementation(libs.compose.foundation)
          implementation(projects.data.api)
          implementation(libs.material)
          implementation(libs.compose.runtime)
      }
      """
        .trimIndent()

    // libs.compose has 3 items -> special cased to be considered as a group
    // libs.material has 1 item -> others
    val expected =
      """
      dependencies {
        implementation(projects.data.api)

        implementation(libs.compose.foundation)
        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)

        implementation(libs.material)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `sorts dependencies with projects, grouped libs, BOMs, and other dependencies`() {
    val input =
      """
      dependencies {
          implementation(libs.compose.ui)
          implementation(libs.compose.foundation)
          implementation(projects.data.api)
          implementation(libs.material)
          implementation(libs.compose.runtime)
          implementation(libs.androidx.lifecycle.runtimeCompose)
          implementation(libs.androidx.lifecycle.viewModelCompose)
          implementation(libs.androidx.navigation3.runtime)
          implementation(libs.androidx.navigation3.ui)
          implementation(libs.firebase.analytics)
          implementation(platform(libs.firebase.bom))
          implementation(platform(libs.koin.bom))
          implementation(libs.koin.core)
          implementation(libs.koin.android)
          implementation(libs.koin.annotations)
      }
      """
        .trimIndent()

    // libs.compose special cased to be considered as a group
    // platform(BOM) considered as a group
    val expected =
      """
      dependencies {
        implementation(projects.data.api)

        implementation(libs.compose.foundation)
        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)

        implementation(platform(libs.firebase.bom))
        implementation(libs.firebase.analytics)

        implementation(platform(libs.koin.bom))
        implementation(libs.koin.android)
        implementation(libs.koin.annotations)
        implementation(libs.koin.core)

        implementation(libs.androidx.lifecycle.runtimeCompose)
        implementation(libs.androidx.lifecycle.viewModelCompose)
        implementation(libs.androidx.navigation3.runtime)
        implementation(libs.androidx.navigation3.ui)
        implementation(libs.material)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `sorts dependencies based on dependency type`() {
    val input =
      """
      dependencies {
          implementation(libs.compose.ui)
          api(libs.ktor.client.core)
          api(libs.ktor.client.cio.jvm)
          api(libs.ktor.jsonSerialization)
          api(libs.compose.runtime)
          implementation(libs.compose.foundation)
          implementation(projects.data.api)
          implementation(libs.material)
          ksp(libs.koin.compiler)
          implementation(platform(libs.koin.bom))
          implementation(libs.koin.core)
          implementation(libs.koin.android)
          implementation(libs.koin.annotations)
          implementation(libs.androidx.lifecycle.runtimeCompose)
          implementation(libs.androidx.lifecycle.viewModelCompose)
          implementation(libs.androidx.navigation3.runtime)
          implementation(libs.androidx.navigation3.ui)
          testImplementation(libs.junit)
          testImplementation(libs.mockito.core)
          androidTestImplementation(libs.androidx.junit)
          androidTestImplementation(libs.espresso)
      }
      """
        .trimIndent()

    // libs.compose special cased to be considered as a group
    // platform(BOM) considered as a group
    val expected =
      """
      dependencies {
        implementation(projects.data.api)

        api(libs.compose.runtime)
        implementation(libs.compose.foundation)
        implementation(libs.compose.ui)

        implementation(platform(libs.koin.bom))
        implementation(libs.koin.android)
        implementation(libs.koin.annotations)
        implementation(libs.koin.core)

        api(libs.ktor.client.cio.jvm)
        api(libs.ktor.client.core)
        api(libs.ktor.jsonSerialization)
        implementation(libs.androidx.lifecycle.runtimeCompose)
        implementation(libs.androidx.lifecycle.viewModelCompose)
        implementation(libs.androidx.navigation3.runtime)
        implementation(libs.androidx.navigation3.ui)
        implementation(libs.material)

        ksp(libs.koin.compiler)

        testImplementation(libs.junit)
        testImplementation(libs.mockito.core)

        androidTestImplementation(libs.androidx.junit)
        androidTestImplementation(libs.espresso)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `handles platform calls and BOM groups`() {
    val input =
      """
      dependencies {
          implementation(libs.firebase.analytics)
          implementation(platform(libs.firebase.bom))
          implementation(libs.firebase.messaging)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        implementation(platform(libs.firebase.bom))
        implementation(libs.firebase.analytics)
        implementation(libs.firebase.messaging)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `groups nested compose items together`() {
    val input =
      """
      dependencies {
          implementation(libs.compose.ui)
          implementation(libs.compose.components.resources)
          implementation(libs.compose.foundation)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        implementation(libs.compose.components.resources)
        implementation(libs.compose.foundation)
        implementation(libs.compose.ui)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `deduplicates dependencies`() {
    val input =
      """
      dependencies {
          implementation(libs.compose.ui)
          implementation(libs.compose.ui)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        implementation(libs.compose.ui)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `handles multiple dependency blocks`() {
    val input =
      """
      commonMain.dependencies {
          implementation(libs.compose.ui)
          implementation(projects.data.impl)
      }

      androidMain.dependencies {
          implementation(libs.androidx.activity)
      }
      """
        .trimIndent()

    val expected =
      """
      commonMain.dependencies {
        implementation(projects.data.impl)

        implementation(libs.compose.ui)
      }

      androidMain.dependencies {
        implementation(libs.androidx.activity)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `sorts plugins block alphabetically`() {
    val input =
      """
      plugins {
          id("com.android.application")
          id("org.jetbrains.kotlin.android")
          alias(libs.plugins.compose.compiler)
          kotlin("jvm")
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        id("com.android.application")
        alias(libs.plugins.compose.compiler)
        kotlin("jvm")
        id("org.jetbrains.kotlin.android")
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `deduplicates plugins and handles mixed blocks`() {
    val input =
      """
      plugins {
          id("com.android.library")
          id("com.android.library")
      }

      dependencies {
          implementation(libs.compose.ui)
          implementation(projects.data.api)
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        id("com.android.library")
      }

      dependencies {
        implementation(projects.data.api)

        implementation(libs.compose.ui)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `handles complex plugin identifiers`() {
    val input =
      """
      plugins {
          id(libs.plugins.androidApplication.get().pluginId)
          id(libs.plugins.androidLibrary.get().pluginId)
          alias(libs.plugins.compose.compiler)
          kotlin("jvm")
          `kotlin-dsl`
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        `kotlin-dsl`
        alias(libs.plugins.compose.compiler)
        id(libs.plugins.androidApplication.get().pluginId)
        id(libs.plugins.androidLibrary.get().pluginId)
        kotlin("jvm")
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `only sorts top-level plugins block and ignores nested ones`() {
    val input =
      """
      plugins {
          kotlin("jvm")
          id("com.android.application")
      }

      protobuf {
        plugins {
          id("protoc-gen-grpc-java")
          id("protoc")
        }
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        id("com.android.application")
        kotlin("jvm")
      }

      protobuf {
        plugins {
          id("protoc-gen-grpc-java")
          id("protoc")
        }
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `ignores plugins block nested in buildscript`() {
    val input =
      """
      buildscript {
        plugins {
          id("z-plugin")
          id("a-plugin")
        }
      }

      plugins {
          kotlin("jvm")
          id("com.android.library")
      }
      """
        .trimIndent()

    val expected =
      """
      buildscript {
        plugins {
          id("z-plugin")
          id("a-plugin")
        }
      }

      plugins {
        id("com.android.library")
        kotlin("jvm")
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `handles multiple nested blocks with plugins`() {
    val input =
      """
      plugins {
          kotlin("multiplatform")
          id("com.android.library")
      }

      android {
        buildTypes {
          plugins {
            id("custom-plugin-z")
            id("custom-plugin-a")
          }
        }
      }

      protobuf {
        plugins {
          id("grpc")
          id("protobuf")
        }
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        id("com.android.library")
        kotlin("multiplatform")
      }

      android {
        buildTypes {
          plugins {
            id("custom-plugin-z")
            id("custom-plugin-a")
          }
        }
      }

      protobuf {
        plugins {
          id("grpc")
          id("protobuf")
        }
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `sorts top-level plugins but keeps nested plugins and dependencies intact`() {
    val input =
      """
      plugins {
          kotlin("jvm")
          id("com.android.application")
      }

      protobuf {
        plugins {
          id("grpc")
          id("protobuf")
        }
      }

      dependencies {
          implementation(libs.compose.ui)
          implementation(projects.data.api)
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        id("com.android.application")
        kotlin("jvm")
      }

      protobuf {
        plugins {
          id("grpc")
          id("protobuf")
        }
      }

      dependencies {
        implementation(projects.data.api)

        implementation(libs.compose.ui)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `preserves single comment before dependency`() {
    val input =
      """
      dependencies {
          // gRPC server dependencies
          implementation(libs.grpc.netty)
          implementation(libs.grpc.protobuf)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        // gRPC server dependencies
        implementation(libs.grpc.netty)
        implementation(libs.grpc.protobuf)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `preserves multiple consecutive comments before dependency`() {
    val input =
      """
      dependencies {
          // Ktor client for external API calls
          // Supports Mapbox, CitiBike, Google Maps
          implementation(libs.ktor.client.core)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        // Ktor client for external API calls
        // Supports Mapbox, CitiBike, Google Maps
        implementation(libs.ktor.client.core)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `keeps comments with their respective dependency groups when sorted`() {
    val input =
      """
      dependencies {
          // Test dependencies
          testImplementation(libs.junit)
          // gRPC server dependencies
          implementation(libs.grpc.netty)
          implementation(libs.grpc.protobuf)
          // More gRPC
          implementation(libs.grpc.stub)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        // gRPC server dependencies
        implementation(libs.grpc.netty)
        implementation(libs.grpc.protobuf)
        // More gRPC
        implementation(libs.grpc.stub)

        // Test dependencies
        testImplementation(libs.junit)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `sorts dependencies while preserving comments in correct groups`() {
    val input =
      """
      dependencies {
          // Ktor client
          implementation(libs.ktor.client.core)
          // gRPC server
          implementation(libs.grpc.netty)
          implementation(projects.common.models)
          // Test deps
          testImplementation(libs.junit)
          implementation(libs.ktor.client.cio)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        implementation(projects.common.models)

        // gRPC server
        implementation(libs.grpc.netty)
        implementation(libs.ktor.client.cio)
        // Ktor client
        implementation(libs.ktor.client.core)

        // Test deps
        testImplementation(libs.junit)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `preserves comment at end of block with no following dependency`() {
    val input =
      """
      dependencies {
          implementation(libs.grpc.netty)
          // TODO: add more dependencies
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        implementation(libs.grpc.netty)

        // TODO: add more dependencies
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `preserves comments before BOMs and with platform dependencies`() {
    val input =
      """
      dependencies {
          // Firebase BOM
          implementation(platform(libs.firebase.bom))
          implementation(libs.firebase.analytics)
          implementation(libs.firebase.messaging)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        // Firebase BOM
        implementation(platform(libs.firebase.bom))
        implementation(libs.firebase.analytics)
        implementation(libs.firebase.messaging)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `deduplicates dependencies but preserves unique comments`() {
    val input =
      """
      dependencies {
          // First comment
          implementation(libs.grpc.netty)
          // Second comment - duplicate dep
          implementation(libs.grpc.netty)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        // First comment
        // Second comment - duplicate dep
        implementation(libs.grpc.netty)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `complex comment ordering with multiple groups`() {
    val input =
      """
      dependencies {
          // UI Components
          implementation(libs.compose.foundation)
          implementation(libs.compose.ui)
          // Database
          implementation(libs.room.runtime)
          // Testing
          testImplementation(libs.junit)
          implementation(projects.feature.ui)
          implementation(libs.koin.android)
          // DI
          implementation(libs.koin.core)
      }
      """
        .trimIndent()

    val expected =
      """
      dependencies {
        implementation(projects.feature.ui)

        // UI Components
        implementation(libs.compose.foundation)
        implementation(libs.compose.ui)

        implementation(libs.koin.android)
        // DI
        implementation(libs.koin.core)
        // Database
        implementation(libs.room.runtime)

        // Testing
        testImplementation(libs.junit)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `preserves single comment before plugin`() {
    val input =
      """
      plugins {
          // Compose compiler for Kotlin Multiplatform
          alias(libs.plugins.compose.compiler)
          id("com.android.application")
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        id("com.android.application")
        // Compose compiler for Kotlin Multiplatform
        alias(libs.plugins.compose.compiler)
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `preserves multiple consecutive comments before plugin`() {
    val input =
      """
      plugins {
          // Required by Ktor client
          // Kotlin serialization for JSON handling
          kotlin("serialization")
          id("com.android.library")
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        id("com.android.library")
        // Required by Ktor client
        // Kotlin serialization for JSON handling
        kotlin("serialization")
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `keeps comments with their respective plugins when sorted`() {
    val input =
      """
      plugins {
          // Application plugin for Android
          id("com.android.application")
          // Kotlin JVM for server
          kotlin("jvm")
          // Compose compiler for UI
          alias(libs.plugins.compose.compiler)
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        // Application plugin for Android
        id("com.android.application")
        // Compose compiler for UI
        alias(libs.plugins.compose.compiler)
        // Kotlin JVM for server
        kotlin("jvm")
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `deduplicates plugins but preserves unique comments`() {
    val input =
      """
      plugins {
          // First occurrence
          id("com.android.library")
          // Second occurrence - duplicate
          id("com.android.library")
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        // First occurrence
        // Second occurrence - duplicate
        id("com.android.library")
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `preserves comment at end of plugins block`() {
    val input =
      """
      plugins {
          id("com.android.application")
          // TODO: add Kotlin Multiplatform plugin
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        id("com.android.application")

        // TODO: add Kotlin Multiplatform plugin
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }

  @Test
  fun `preserves comments with mixed plugin types when sorted`() {
    val input =
      """
      plugins {
          // Android app
          id("com.android.application")
          // Kotlin Multiplatform
          kotlin("multiplatform")
          // Version catalog alias
          alias(libs.plugins.kotlin.serialization)
          id("org.jetbrains.kotlin.android")
      }
      """
        .trimIndent()

    val expected =
      """
      plugins {
        // Android app
        id("com.android.application")
        // Kotlin Multiplatform
        kotlin("multiplatform")
        // Version catalog alias
        alias(libs.plugins.kotlin.serialization)
        id("org.jetbrains.kotlin.android")
      }
      """
        .trimIndent()

    assertEquals(expected, sorter.apply(input))
  }
}
