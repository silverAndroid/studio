package dev.rururu.gemmai.shared.util

fun interface TimeProvider {
  fun now(): Long
}

expect fun currentTimeMillis(): Long
