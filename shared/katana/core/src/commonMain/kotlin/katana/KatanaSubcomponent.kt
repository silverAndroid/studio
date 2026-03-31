package katana

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.modules.PolymorphicModuleBuilder

/**
 * Generated feature-local subcomponents implement this contract. Root `KatanaComponent` delegates
 * provider/viewmodel/screen/nav-key wiring to these instances.
 */
interface KatanaSubcomponent {
  val sourceModuleId: String

  fun canProvide(typeKey: String): Boolean

  fun provide(typeKey: String, extras: CreationExtras): Any

  fun canCreateViewModel(modelClassName: String): Boolean

  fun getFactory(modelClassName: String, extras: CreationExtras): ViewModelProvider.Factory?

  fun registerEntries(scope: EntryProviderScope<NavKey>, component: KatanaComponent)

  fun registerNavKeySubclasses(builder: PolymorphicModuleBuilder<NavKey>)

  fun injectAndroidEntry(
    entryClassName: String,
    target: Any,
    extras: CreationExtras = CreationExtras.Empty,
  ) {}
}
