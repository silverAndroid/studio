package katana.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import katana.Inject
import katana.KatanaViewModel
import katana.Screen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@KatanaViewModel
class ValidViewModel
@Inject
constructor(private val repository: SampleRepository, private val libraryMessage: String) :
  ViewModel() {
  private val _state = MutableStateFlow("")
  val state: StateFlow<String> = _state

  fun getMessage(): String = repository.getData()

  fun getLibraryMessage(): String = libraryMessage

  fun loadData() {
    viewModelScope.launch { _state.value = repository.getData() }
  }
}

@KatanaViewModel
class HomeViewModel @Inject constructor(private val libraryMessage: String) : ViewModel() {
  fun getLibraryMessage() = libraryMessage
}

@KatanaViewModel
class DetailsViewModel @Inject constructor(val details: SampleNavKey.Details) : ViewModel() {
  fun getDetailsMessage() = "Details for ID: ${details.id}"
}

// Home Screen
@Screen(navKey = SampleNavKey.Home::class)
@Composable
fun Home(viewModel: HomeViewModel, modifier: Modifier = Modifier) {
  val libraryMessage = katana.katanaInject<String>()
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(text = "Home Screen - $libraryMessage")
  }
}

// Details Screen with NavKey injection into ViewModel
@Screen(navKey = SampleNavKey.Details::class, viewModel = DetailsViewModel::class)
@Composable
fun DetailsScreen(viewModel: DetailsViewModel, modifier: Modifier = Modifier) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(text = viewModel.getDetailsMessage())
  }
}
