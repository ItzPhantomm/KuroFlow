package com.kuroflow.anime.data

import android.content.Context

/**
 * Persists KuroFlow Theme Maker settings, playback preferences,
 * AniDash-compatible extension API endpoint, and first-launch popup state.
 */
class KuroPrefs(context: Context) {
    private val sp = context.getSharedPreferences("kuroflow_prefs", Context.MODE_PRIVATE)

    var themeMode: String
        get() = sp.getString("theme_mode", "dynamic") ?: "dynamic"
        set(v) = sp.edit().putString("theme_mode", v).apply()

    var customPrimary: Long
        get() = sp.getLong("custom_primary", 0xFF5B4CE6L)
        set(v) = sp.edit().putLong("custom_primary", v).apply()

    var customSecondary: Long
        get() = sp.getLong("custom_secondary", 0xFF6DD5FAL)
        set(v) = sp.edit().putLong("custom_secondary", v).apply()

    var customAccent: Long
        get() = sp.getLong("custom_accent", 0xFFC084FCL)
        set(v) = sp.edit().putLong("custom_accent", v).apply()

    var gradientEnabled: Boolean
        get() = sp.getBoolean("gradient_enabled", false)
        set(v) = sp.edit().putBoolean("gradient_enabled", v).apply()

    var gradientStops: List<Long>
        get() {
            val raw = sp.getString("gradient_stops", null) ?: return listOf(customPrimary, customSecondary, customAccent)
            val list = raw.split(",").mapNotNull { it.toLongOrNull() }
            return if (list.size >= 2) list else listOf(customPrimary, customSecondary, customAccent)
        }
        set(v) = sp.edit().putString("gradient_stops", v.joinToString(",")).apply()

    var gradientAngle: Float
        get() = sp.getFloat("gradient_angle", 135f)
        set(v) = sp.edit().putFloat("gradient_angle", v).apply()

    var autoSkip: Boolean
        get() = sp.getBoolean("auto_skip", false)
        set(v) = sp.edit().putBoolean("auto_skip", v).apply()

    var autoNext: Boolean
        get() = sp.getBoolean("auto_next", true)
        set(v) = sp.edit().putBoolean("auto_next", v).apply()

    var preferredAudio: AudioMode
        get() = if (sp.getString("preferred_audio", "sub") == "dub") AudioMode.DUB else AudioMode.SUB
        set(v) = sp.edit().putString("preferred_audio", v.key).apply()

    /** Jinx / KuroFlow built-in API base URL (deployed on Vercel). */
    var sourceApiBaseUrl: String
        get() = sp.getString("source_api_base_url", DEFAULT_API_URL)?.ifBlank { DEFAULT_API_URL } ?: DEFAULT_API_URL
        set(v) = sp.edit().putString("source_api_base_url", v.trim().trimEnd('/')).apply()

    /** Optional secondary ryanwtf7/hianime-api instance base URL for automatic fallback. */
    var hianimeApiBaseUrl: String
        get() = sp.getString("hianime_api_base_url", "") ?: ""
        set(v) = sp.edit().putString("hianime_api_base_url", v.trim().trimEnd('/')).apply()

    /** Provider preference: "auto" | "jinx" | "hianime". */
    var preferredProvider: String
        get() = sp.getString("preferred_provider", "auto") ?: "auto"
        set(v) = sp.edit().putString("preferred_provider", v).apply()

    companion object {
        const val DEFAULT_API_URL = "https://kuroflow-api.vercel.app"
    }

    var hasSeenAppreciation: Boolean
        get() = sp.getBoolean("seen_appreciation", false)
        set(v) = sp.edit().putBoolean("seen_appreciation", v).apply()
}
