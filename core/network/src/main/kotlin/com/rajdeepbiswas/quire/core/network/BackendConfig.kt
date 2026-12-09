package com.rajdeepbiswas.quire.core.network

import androidx.core.content.edit
import android.content.Context

/**
 * Supabase coordinates. Build-time values come from local.properties via BuildConfig; the Project URL
 * can also be entered once on the sign-in screen (stored on this device), so a prebuilt APK can be
 * pointed at the owner's project without rebuilding. The publishable key is public by design (RLS).
 */
object BackendConfig {
    private const val PLACEHOLDER_URL = "https://not-configured.invalid"
    private const val PREFS = "quire_backend"
    private const val KEY_URL = "project_url"

    @Volatile private var runtimeUrl: String? = null

    /** Call once from Application.onCreate (after the user is unlocked). */
    fun init(context: Context) {
        runtimeUrl = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_URL, null)
    }

    val url: String
        get() = listOfNotNull(runtimeUrl, BuildConfig.SUPABASE_URL).firstOrNull(::isValidUrl)?.let(::origin) ?: PLACEHOLDER_URL

    val key: String = BuildConfig.SUPABASE_ANON_KEY.ifBlank { "not-configured" }

    val isConfigured: Boolean get() = url != PLACEHOLDER_URL && key != "not-configured"

    val hasKey: Boolean get() = key != "not-configured"

    fun isValidUrl(value: String): Boolean {
        val v = value.trim()
        return v.startsWith("https://") && "PASTE" !in v && ' ' !in v && runCatching { java.net.URI(v).host }.getOrNull()?.contains('.') == true
    }

    /** Keeps scheme + host only, so a pasted ".../rest/v1/" API URL still works. */
    fun origin(value: String): String = java.net.URI(value.trim()).let { "https://${it.host}" }

    /** Saves a Project URL entered in the app. The process must restart to rebuild the client. */
    fun saveUrl(context: Context, value: String): Boolean {
        if (!isValidUrl(value)) return false
        val v = origin(value)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { putString(KEY_URL, v) }
        runtimeUrl = v
        return true
    }
}
