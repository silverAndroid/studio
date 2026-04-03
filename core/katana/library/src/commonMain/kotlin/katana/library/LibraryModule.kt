package katana.library

import katana.InstallIn
import katana.Module
import katana.Provides
import katana.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
class LibraryModule {
  @Provides fun provideLibraryMessage(): String = "Hello from Library Module!"
}
