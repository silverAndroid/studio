package katana

import androidx.compose.runtime.Composable
import kotlin.test.Test
import kotlin.test.assertTrue

@KatanaApp @Composable fun TestApp() {}

@Singleton
@Module
@InstallIn(SingletonComponent::class)
class TestModule {
  @Provides fun provideString(): String = "test"
}

@KatanaViewModel class TestViewModel @Inject constructor()

@Screen(navKey = String::class) class TestScreen

@Inject
class InjectedClass @Inject constructor(@Inject val injectedField: String) {
  @Inject lateinit var lateinitField: String

  @Inject fun injectMethod() {}
}

class AnnotationTest {
  @Test
  fun testAnnotationsExist() {
    // These will only compile if the annotations exist and are correctly targeted
    val app = TestApp()
    val module = TestModule()
    val viewModel = TestViewModel()
    val screen = TestScreen()
    val injected = InjectedClass("test")

    assertTrue(true)
  }
}
