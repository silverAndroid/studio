package dev.rururu.cops.shared.di.runtime

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

interface AssistedFactory<T, A> {
  fun create(args: A): T
}

interface StringArgsDecoder<A> {
  fun decode(raw: String): A
}

class JsonStringArgsDecoder<A>(
  private val serializer: KSerializer<A>,
  private val json: Json = Json,
) : StringArgsDecoder<A> {
  override fun decode(raw: String): A = json.decodeFromString(serializer, raw)
}
