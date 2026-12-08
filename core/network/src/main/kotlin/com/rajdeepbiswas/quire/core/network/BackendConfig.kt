package com.rajdeepbiswas.quire.core.network

/** Supabase coordinates from local.properties via BuildConfig. Publishable key is public by design. */
object BackendConfig {
    private const val PLACEHOLDER_URL = "https://not-configured.invalid"

    val url: String = BuildConfig.SUPABASE_URL.takeIf { it.startsWith("https://") && "PASTE" !in it } ?: PLACEHOLDER_URL
    val key: String = BuildConfig.SUPABASE_ANON_KEY.ifBlank { "not-configured" }

    val isConfigured: Boolean get() = url != PLACEHOLDER_URL && key != "not-configured"
}
