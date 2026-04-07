package dev.rururu.cops.feature.auth.impl

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.annotations.SupabaseInternal
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.compose.auth.ComposeAuth
import io.github.jan.supabase.compose.auth.googleNativeLogin
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import katana.InstallIn
import katana.Module
import katana.Provides
import katana.SingletonComponent

@OptIn(SupabaseInternal::class)
@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {
  @Provides
  fun provideSupabaseClient(): SupabaseClient =
    createSupabaseClient(
      supabaseUrl = "https://ttdehjpsvzfwbrgktfsi.supabase.co",
      supabaseKey = "sb_publishable_qTLS30GcYssgd9zjOIhrmA_iS-SdDwc",
    ) {
      ComposeAuth.logger.setLevel(LogLevel.DEBUG)
      install(Auth) { host = "cops://" }
      install(ComposeAuth) {
        googleNativeLogin(
          serverClientId =
            "940881396419-fhia03h0mq3rs8m7g5qpj8ge2ap4rl8v.apps.googleusercontent.com"
        )
      }
    }
}
