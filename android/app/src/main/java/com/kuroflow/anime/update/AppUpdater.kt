package com.kuroflow.anime.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val body: String,
    val downloadUrl: String,
    val htmlUrl: String,
)

/**
 * Silent, zero-telemetry GitHub Releases updater mirroring LazyFlow for KuroFlow.
 */
object AppUpdater {
    private const val RELEASES_API = "https://api.github.com/repos/ItzPhantomm/KuroFlow/releases/latest"

    suspend fun fetchLatest(currentVersion: String, onlyIfNewer: Boolean = true): ReleaseInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "KuroFlow/$currentVersion (Android)")
                }
                val raw = try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally {
                    conn.disconnect()
                }
                val json = JSONObject(raw)
                val tag = json.optString("tag_name").trim()
                if (tag.isBlank()) return@runCatching null
                if (onlyIfNewer && !isNewer(tag.removePrefix("v"), currentVersion.removePrefix("v"))) {
                    return@runCatching null
                }
                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk", true)) {
                            apkUrl = a.optString("browser_download_url")
                            break
                        }
                    }
                }
                val htmlUrl = json.optString("html_url", "https://github.com/ItzPhantomm/KuroFlow/releases/latest")
                ReleaseInfo(
                    tagName = tag,
                    title = json.optString("name", "KuroFlow $tag"),
                    body = json.optString("body", ""),
                    downloadUrl = apkUrl.ifBlank { htmlUrl },
                    htmlUrl = htmlUrl,
                )
            }.getOrNull()
        }

    internal fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val l = local.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val len = maxOf(r.size, l.size)
        for (i in 0 until len) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }
}
