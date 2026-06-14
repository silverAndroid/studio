package katana.sample

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface SampleNavKey : NavKey {
  @Serializable data object Home : SampleNavKey

  @Serializable data class Details(val id: String) : SampleNavKey
}
