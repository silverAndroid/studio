package katana

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertNotNull

class KatanaViewModelTestViewModel : ViewModel()

class KatanaViewModelTest {

  private class KatanaViewModelTestFactoryProvider : ViewModelFactoryProvider {
    override fun <T : ViewModel> getFactory(
      modelClass: KClass<T>,
      extras: CreationExtras,
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
          KatanaViewModelTestViewModel() as T
      }
  }

  private class KatanaViewModelTestComponent :
    KatanaComponent, ViewModelFactoryProvider by KatanaViewModelTestFactoryProvider() {
    override fun <T : Any> inject(clazz: KClass<T>): T {
      error("Not used in this test")
    }
  }

  @Test
  fun testKatanaViewModelFactoryProviderRetrieval() {
    val component = KatanaViewModelTestComponent()
    val factory = component.getFactory(KatanaViewModelTestViewModel::class, CreationExtras.Empty)
    val retrievedViewModel =
      factory.create(KatanaViewModelTestViewModel::class, CreationExtras.Empty)

    assertNotNull(retrievedViewModel)
  }
}
