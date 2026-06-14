package dev.rururu.gemmai.shared.settings

import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import okio.buffer
import okio.sink
import okio.source

class DataStoreSerializerAdapter<T>(private val okioSerializer: OkioSerializer<T>) : Serializer<T> {
  override val defaultValue: T = okioSerializer.defaultValue

  override suspend fun readFrom(input: InputStream): T {
    val source = input.source().buffer()
    return okioSerializer.readFrom(source)
  }

  override suspend fun writeTo(t: T, output: OutputStream) {
    val sink = output.sink().buffer()
    okioSerializer.writeTo(t, sink)
    sink.flush()
  }
}
