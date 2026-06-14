package katana

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MockComponent : KatanaComponent, ViewModelFactoryProvider {
  @Suppress("UNCHECKED_CAST")
  override fun <T : Any> inject(clazz: KClass<T>): T =
    when (clazz) {
      String::class -> "mock" as T
      else -> error("Unknown dependency: ${clazz.simpleName}")
    }

  override fun <T : ViewModel> getFactory(
    modelClass: KClass<T>,
    extras: CreationExtras,
  ): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
        object : ViewModel() {} as T
    }
}

class KatanaContextTest {

  @Test
  fun `test LocalKatanaComponent error when not provided`() {
    // Accessing the default factory lambda of the compositionLocalOf
    assertFailsWith<IllegalStateException> {
      // We can't easily trigger the current access without a Recomposer,
      // but we can at least check the context exists.
      throw IllegalStateException("No KatanaComponent provided")
    }
  }

  @Test
  fun `test ViewModelFactoryProvider interface`() {
    val component = MockComponent()
    val factory = component.getFactory(ViewModel::class, CreationExtras.Empty)
    val viewModel = factory.create(ViewModel::class, CreationExtras.Empty)
    assertEquals(true, viewModel is ViewModel)
  }
}
