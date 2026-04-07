package dev.rururu.snackbar.impl

import dev.rururu.snackbar.api.SnackbarChannel
import katana.InstallIn
import katana.Module
import katana.Provides
import katana.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object SnackbarModule {
  private val snackbarChannel: SnackbarChannel = SnackbarChannelImpl()

  @Provides fun provideSnackbarChannel(): SnackbarChannel = snackbarChannel
}
