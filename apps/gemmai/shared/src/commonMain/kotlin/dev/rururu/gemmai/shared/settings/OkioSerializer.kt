package dev.rururu.gemmai.shared.settings

import okio.BufferedSink
import okio.BufferedSource

interface OkioSerializer<T> {
  val defaultValue: T

  suspend fun readFrom(source: BufferedSource): T

  suspend fun writeTo(t: T, sink: BufferedSink)
}
