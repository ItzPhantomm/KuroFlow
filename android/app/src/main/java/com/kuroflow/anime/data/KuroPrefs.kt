package com.kuroflow.anime.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists KuroFlow Theme Maker settings, playback preferences,
 * user-managed Custom Endpoints (never exposes built-in API URLs),
 * and first-launch popup state.
 */
class KuroPrefs(context: Context) {
    private val sp = context.getSharedPreferences("kuroflow_prefs", Context.MODE_PRIVATE)

    var themeMode: String
        get() = sp.getString("theme_mode", "dynamic") ?: "dynamic"
        set(v) = sp.edit().putString("theme_mode", v).apply()

    var customPrimary: Long
        get() = sp.getLong("custom_primary", 0xFF284163L) // Sanzo Wada Deep Indigo
        set(v) = sp.edit().putLong("custom_primary", v).apply()

    var customSecondary: Long
        get() = sp.getLong("custom_secondary", 0xFFE35D33L) // Sanzo Wada Vermilion
        set(v) = sp.edit().putLong("custom_secondary", v).apply()

    var customAccent: Long
        get() = sp.getLong("custom_accent", 0xFFF2E3C9L) // Sanzo Wada Pale Ivory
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
        get() = when (sp.getString("preferred_audio", "sub")) {
            "dub" -> AudioMode.DUB
            "hindi" -> AudioMode.HINDI
            else -> AudioMode.SUB
        }
        set(v) = sp.edit().putString("preferred_audio", v.key).apply()

    /** Internal built-in engine URL (kept private, never exposed in UI). */
    val builtInApiBaseUrl: String
        get() = DEFAULT_API_URL

    /** Provider preference: "auto" | "builtin" | "allanime" | "custom". */
    var preferredProvider: String
        get() = sp.getString("preferred_provider", "auto") ?: "auto"
        set(v) = sp.edit().putString("preferred_provider", v).apply()

    /** Caption text size scale: 0.85f (Small) | 1.0f (Normal) | 1.25f (Large). */
    var captionSizeScale: Float
        get() = sp.getFloat("caption_size_scale", 1.0f)
        set(v) = sp.edit().putFloat("caption_size_scale", v).apply()

    /** Caption visual style: "outline" | "box" | "shadow". */
    var captionStyle: String
        get() = sp.getString("caption_style", "outline") ?: "outline"
        set(v) = sp.edit().putString("caption_style", v).apply()

    /** User-defined custom endpoints list (editable shortlist). */
    var customEndpoints: List<CustomEndpoint>
        get() {
            val raw = sp.getString("custom_endpoints_json", null) ?: return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    CustomEndpoint(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        baseUrl = o.getString("baseUrl"),
                        type = o.optString("type", "jinx"),
                        enabled = o.optBoolean("enabled", true),
                    )
                }
            }.getOrDefault(emptyList())
        }
        set(list) {
            val arr = JSONArray()
            list.forEach { ep ->
                arr.put(
                    JSONObject()
                        .put("id", ep.id)
                        .put("name", ep.name)
                        .put("baseUrl", ep.baseUrl.trim().trimEnd('/'))
                        .put("type", ep.type)
                        .put("enabled", ep.enabled)
                )
            }
            sp.edit().putString("custom_endpoints_json", arr.toString()).apply()
        }

    var hasSeenAppreciation: Boolean
        get() = sp.getBoolean("seen_appreciation", false)
        set(v) = sp.edit().putBoolean("seen_appreciation", v).apply()

    companion object {
        private const val DEFAULT_API_URL = "https://kuroflow-api.vercel.app"
    }
}
