package dev.rururu.gemmai.shared.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqlDriver
import dev.rururu.gemmai.shared.ai.ClassifierService
import dev.rururu.gemmai.shared.ai.ClassifierServiceImpl
import dev.rururu.gemmai.shared.ai.LlmService
import dev.rururu.gemmai.shared.ai.OnDeviceLlm
import dev.rururu.gemmai.shared.ai.OnDeviceLlmService
import dev.rururu.gemmai.shared.db.GemmaiDatabase
import dev.rururu.gemmai.shared.settings.AppSettings
import dev.rururu.gemmai.shared.settings.AppSettingsSerializer
import dev.rururu.gemmai.shared.settings.DataStoreSerializerAdapter
import java.io.File
import katana.ApplicationContext
import katana.InstallIn
import katana.Module
import katana.Provides
import katana.Singleton
import katana.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AndroidGemmaiModule {

  @Provides
  @Singleton
  fun provideSqlDriver(@ApplicationContext context: Context): SqlDriver =
    AndroidSqlDriver(GemmaiDatabase.Schema, context, "gemmai.db")

  @Provides
  @Singleton
  fun provideGemmaiDatabase(driver: SqlDriver): GemmaiDatabase = GemmaiDatabase(driver)

  @Provides
  @Singleton
  fun provideAppSettingsDataStore(@ApplicationContext context: Context): DataStore<AppSettings> =
    DataStoreFactory.create(
      serializer = DataStoreSerializerAdapter(AppSettingsSerializer),
      produceFile = { File(context.filesDir, "datastore/settings.json") },
    )

  @Provides
  @Singleton
  fun provideClassifierService(@ApplicationContext context: Context): ClassifierService =
    ClassifierServiceImpl(context)

  @Provides
  @Singleton
  @OnDeviceLlm
  fun provideOnDeviceLlmService(dataStore: DataStore<AppSettings>): LlmService =
    OnDeviceLlmService(dataStore)
}
