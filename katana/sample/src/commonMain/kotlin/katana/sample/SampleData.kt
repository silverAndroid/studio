package katana.sample

import katana.Inject
import katana.InstallIn
import katana.Module
import katana.Provides

@Module
@InstallIn(Any::class)
class SampleModule {
  @Provides fun provideString(): String = "Hello Katana"

  @Provides fun provideRepository(): SampleRepository = SampleRepository()
}

@Inject
class SampleRepository @Inject constructor() {
  fun getData(): String = "Data from Repository"
}
