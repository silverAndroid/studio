package dev.rururu.navigation.impl

import dev.rururu.navigation.api.Navigator
import katana.InstallIn
import katana.Module
import katana.Provides
import katana.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object NavigatorModule {
  @Provides
  fun provideNavigatorFactory(): Navigator.Factory =
    Navigator.Factory { backStack -> BackStackNavigator(backStack) }

  @Provides fun provideNavigator(): Navigator = NavigatorRuntimeHolder.current()
}
