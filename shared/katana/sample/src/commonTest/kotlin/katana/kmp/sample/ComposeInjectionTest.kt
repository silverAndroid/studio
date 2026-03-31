package katana.sample

import kotlin.test.Test
import kotlin.test.assertEquals

class ComposeInjectionTest {

  @Test
  fun testValidViewModelMessageUsesRepository() {
    val viewModel = ValidViewModel(SampleRepository(), "Library")
    assertEquals("Data from Repository", viewModel.getMessage())
  }

  @Test
  fun testHomeViewModelLibraryMessage() {
    val viewModel = HomeViewModel("Library says hi")
    assertEquals("Library says hi", viewModel.getLibraryMessage())
  }
}
