package dev.rururu.gemmai.shared.ai

import android.content.Context
import io.kinference.core.KIEngine
import io.kinference.core.data.tensor.KITensor
import io.kinference.core.data.tensor.asTensor
import io.kinference.core.model.KIModel
import io.kinference.ndarray.arrays.StringNDArray
import kotlinx.coroutines.runBlocking

class ClassifierServiceImpl(private val context: Context) : ClassifierService {
  private var model: KIModel? = null

  private fun getOrInitializeModel(): KIModel {
    val existing = model
    if (existing != null) return existing

    val bytes = context.assets.open("classifier.onnx").use { it.readBytes() }
    val newModel = KIEngine.load(bytes)
    model = newModel
    return newModel
  }

  override fun shouldSkipOnDevice(prompt: String): Boolean =
    try {
      val loadedModel = getOrInitializeModel()

      // Create a 2D string tensor of shape [1, 1] containing the prompt
      val array = StringNDArray(shape = intArrayOf(1, 1)) { prompt }
      val inputTensor = array.asTensor("input")

      val outputs = runBlocking { loadedModel.predict(listOf(inputTensor)) }

      // Scikit-learn classifier pipeline outputs the predicted label as "label" or "output_label"
      val labelTensor = outputs["label"] ?: outputs["output_label"] ?: outputs.values.first()
      val labelArray = (labelTensor as KITensor).data

      // Check if predicted label is 1 (meaning skip on-device)
      labelArray.toString().contains("1")
    } catch (e: Exception) {
      e.printStackTrace()
      false
    }
}
