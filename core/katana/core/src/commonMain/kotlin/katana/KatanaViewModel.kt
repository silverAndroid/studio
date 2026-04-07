package katana

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.reflect.KClass

/** Keys for Katana specific [CreationExtras]. */
object KatanaCreationExtras {
  val NAV_KEY = object : CreationExtras.Key<Any> {}
  val COMPONENT = object : CreationExtras.Key<KatanaComponent> {}
  val APPLICATION_CONTEXT = object : CreationExtras.Key<Any> {}
  val ACTIVITY_CONTEXT = object : CreationExtras.Key<Any> {}
  val ACTIVITY = object : CreationExtras.Key<Any> {}
  val ANDROID_ENTRY_INSTANCE = object : CreationExtras.Key<Any> {}
}

/** Interface to be implemented by the generated KatanaComponent to provide ViewModel factories. */
interface ViewModelFactoryProvider {
  fun <T : ViewModel> getFactory(
    modelClass: KClass<T>,
    extras: CreationExtras,
  ): ViewModelProvider.Factory
}

/**
 * Retrieves a ViewModel of type [T] from the [KatanaComponent].
 *
 * @param modelClass The class of the ViewModel to retrieve.
 * @param component The KatanaComponent to use for injection.
 * @param navKey Optional Navigation 3 [NavKey] to provide arguments to the ViewModel.
 */
@Composable
fun <T : ViewModel> katanaViewModel(
  modelClass: KClass<T>,
  component: KatanaComponent,
  navKey: Any? = null,
): T {
  val factoryProvider =
    component as? ViewModelFactoryProvider
      ?: error("KatanaComponent must implement ViewModelFactoryProvider")

  val extras =
    if (navKey != null) {
      MutableCreationExtras().apply { set(KatanaCreationExtras.NAV_KEY, navKey) }
    } else {
      CreationExtras.Empty
    }

  return viewModel(
    modelClass = modelClass,
    extras = extras,
    factory = factoryProvider.getFactory(modelClass, extras),
  )
}

/**
 * Retrieves a ViewModel of type [T] from the [KatanaComponent] provided by [LocalKatanaComponent].
 *
 * @param navKey Optional Navigation 3 [NavKey] to provide arguments to the ViewModel.
 */
@Composable
inline fun <reified T : ViewModel> katanaViewModel(navKey: Any? = null): T =
  katanaViewModel(modelClass = T::class, component = LocalKatanaComponent.current, navKey = navKey)
