package dev.rururu.cops.feature.auth.ui

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import katana.Module
import katana.Provides

@Module
object SupabaseModule {
  @Provides
  fun provideSupabaseClient(): SupabaseClient =
    createSupabaseClient(
      supabaseUrl = "https://ttdehjpsvzfwbrgktfsi.supabase.co",
      supabaseKey = "sb_publishable_qTLS30GcYssgd9zjOIhrmA_iS-SdDwc",
    ) {
      install(Auth) { host = "cops://" }
    }
}
