package com.saiyanstrong.data.remote

import com.saiyanstrong.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

fun createAppSupabaseClient() = createSupabaseClient(
    supabaseUrl = BuildConfig.SUPABASE_URL,
    supabaseKey = BuildConfig.SUPABASE_ANON_KEY
) {
    // Its log would have the sign-in token in it.
    defaultLogLevel = LogLevel.NONE
    install(Auth)
    install(Storage)
    install(Postgrest)
    install(Functions)
}
