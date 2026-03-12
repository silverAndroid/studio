package dev.rururu.cops

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform