package katana.sample

import kotlin.test.Test
import kotlin.test.assertEquals

class IntegrationTest {
  @Test
  fun testRepositoryProvidesData() {
    val repository = SampleRepository()
    assertEquals("Data from Repository", repository.getData())
  }

  @Test
  fun testSampleModuleProvidesString() {
    val module = SampleModule()
    assertEquals("Hello Katana", module.provideString())
  }
}
