package dev.rururu

interface Platform {
  val name: String
}

expect fun getPlatform(): Platform
