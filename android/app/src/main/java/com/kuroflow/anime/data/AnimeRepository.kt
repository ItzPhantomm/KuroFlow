package com.kuroflow.anime.data

import com.kuroflow.anime.core.NativeCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ProviderPing(
    val ok: Boolean,
    val label: String,
    val latencyMs: Long,
)

/**
 * Unified KuroFlow multi-provider data layer:
 * - AniList GraphQL catalogue & search (parsed in Rust `libcore_ffi.so`, Kotlin fallback)
 * - Ani.Zip cross-DB episode metadata (real titles, thumbnails, overviews, air dates)
 * - Built-in Levenshtein fuzzy matcher (JustalK/ANIME-API pattern) picking the exact season/title
 * - Primary built-in stream engine: KuroFlow Jinx API (`kuroflow-api.vercel.app`) -> verified 1080p HLS + captions + inline skip times
 * - Secondary built-in adapter: `ryanwtf7/hianime-api` (`/api/v2/hianime/...`)
 */
class AnimeRepository(
    private val db: KuroDatabase,
    private val prefs: KuroPrefs,
) {

    suspend fun fetchTrending(pageSize: Int = 24): List<AnimeItem> = withContext(Dispatchers.IO) {
        val query = """
            query (${"$"}perPage: Int) {
              Page(page: 1, perPage: ${"$"}perPage) {
                media(type: ANIME, sort: [TRENDING_DESC, POPULARITY_DESC]) {
                  id idMal
                  title { romaji english native }
                  description(asHtml: false)
                  coverImage { extraLarge large color }
                  bannerImage
                  episodes
                  nextAiringEpisode { episode }
                  status format averageScore seasonYear genres
                }
              }
            }
        """.trimIndent()
        val body = JSONObject()
            .put("query", query)
            .put("variables", JSONObject().put("perPage", pageSize))
            .toString()

        val parsed = runCatching {
            val raw = postJson(ANILIST_URL, body)
            val rustJson = NativeCore.parseAniListPageJson(raw)
            if (rustJson != null && rustJson != "[]") parseItemsArray(rustJson)
            else parseAniListPageFallback(raw)
        }.getOrDefault(emptyList())

        if (parsed.isNotEmpty()) {
            db.cacheAnime(parsed)
            parsed
        } else {
            db.getCachedAnime(pageSize)
        }
    }

    suspend fun searchAnime(queryText: String, format: String? = null): List<AnimeItem> =
        withContext(Dispatchers.IO) {
            val trimmed = queryText.trim()
            if (trimmed.isEmpty()) return@withContext db.getCachedAnime(24)

            val query = """
                query (${"$"}search: String, ${"$"}format: MediaFormat) {
                  Page(page: 1, perPage: 24) {
                    media(type: ANIME, search: ${"$"}search, format: ${"$"}format, sort: POPULARITY_DESC) {
                      id idMal
                      title { romaji english native }
                      description(asHtml: false)
                      coverImage { extraLarge large color }
                      bannerImage
                      episodes
                      nextAiringEpisode { episode }
                      status format averageScore seasonYear genres
                    }
                  }
                }
            """.trimIndent()
            val vars = JSONObject().put("search", trimmed)
            if (format != null && format != "ALL") vars.put("format", format)
            val body = JSONObject().put("query", query).put("variables", vars).toString()

            val remote = runCatching {
                val raw = postJson(ANILIST_URL, body)
                val rustJson = NativeCore.parseAniListPageJson(raw)
                if (rustJson != null) parseItemsArray(rustJson) else parseAniListPageFallback(raw)
            }.getOrDefault(emptyList())

            if (remote.isNotEmpty()) {
                db.cacheAnime(remote)
                remote
            } else {
                db.searchLocal(trimmed)
            }
        }

    suspend fun fetchEpisodes(anime: AnimeItem): List<EpisodeInfo> = withContext(Dispatchers.IO) {
        val fallbackCount = anime.displayEpisodeCount.coerceIn(1, 100)
        val fallback = (1..fallbackCount).map { ep ->
            EpisodeInfo(
                number = ep,
                title = "Episode $ep",
                thumbnailUrl = anime.bannerUrl ?: anime.coverUrl,
                overview = "",
                airDate = null,
            )
        }
        runCatching {
            val raw = getString("https://api.ani.zip/mappings?anilist_id=${anime.id}")
            val root = JSONObject(raw)
            val epsObj = root.optJSONObject("episodes") ?: return@runCatching fallback
            val list = mutableListOf<EpisodeInfo>()
            val keys = epsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val num = k.toIntOrNull() ?: continue
                val o = epsObj.optJSONObject(k) ?: continue
                val titleObj = o.optJSONObject("title")
                val title = titleObj?.optString("en")?.takeIf { it.isNotBlank() }
                    ?: titleObj?.optString("x-jat")?.takeIf { it.isNotBlank() }
                    ?: "Episode $num"
                list += EpisodeInfo(
                    number = num,
                    title = title,
                    thumbnailUrl = o.optString("image").takeIf { it.isNotBlank() }
                        ?: o.optString("thumbnail").takeIf { it.isNotBlank() }
                        ?: anime.bannerUrl
                        ?: anime.coverUrl,
                    overview = o.optString("overview", ""),
                    airDate = o.optString("airDateUtc").take(10).takeIf { it.isNotBlank() },
                )
            }
            if (list.isEmpty()) fallback else list.sortedBy { it.number }
        }.getOrDefault(fallback)
    }

    suspend fun fetchAniSkip(malId: Long?, episodeNumber: Int): List<SkipInterval> =
        withContext(Dispatchers.IO) {
            if (malId == null) return@withContext emptyList()
            val url =
                "https://api.aniskip.com/v2/skip-times/$malId/$episodeNumber?types[]=op&types[]=ed&types[]=recap&episodeLength=0"
            runCatching {
                val raw = getString(url)
                val rustJson = NativeCore.parseAniSkipJson(raw)
                if (rustJson != null) {
                    val arr = JSONArray(rustJson)
                    List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        SkipInterval(
                            kind = o.optString("kind", "Opening"),
                            startSec = o.optDouble("start_sec", 0.0),
                            endSec = o.optDouble("end_sec", 0.0),
                        )
                    }
                } else {
                    parseAniSkipFallback(raw)
                }
            }.getOrDefault(emptyList())
        }

    suspend fun pingProvider(): ProviderPing = withContext(Dispatchers.IO) {
        val base = prefs.sourceApiBaseUrl.ifBlank { KuroPrefs.DEFAULT_API_URL }
        val start = System.currentTimeMillis()
        runCatching {
            val raw = getString("$base/api/health")
            val ok = JSONObject(raw).optBoolean("ok", false)
            ProviderPing(ok = ok, label = base.removePrefix("https://"), latencyMs = System.currentTimeMillis() - start)
        }.getOrElse {
            ProviderPing(ok = false, label = base.removePrefix("https://"), latencyMs = System.currentTimeMillis() - start)
        }
    }

    /**
     * Multi-provider built-in stream resolution:
     * Respects `preferredProvider` ("auto" | "jinx" | "hianime") and falls back seamlessly.
     */
    suspend fun resolveStreamMultiProvider(
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long = 0L,
    ): PlaybackRequest? = withContext(Dispatchers.IO) {
        val mode = prefs.preferredProvider
        val order = when (mode) {
            "hianime" -> listOf("hianime", "jinx")
            "jinx" -> listOf("jinx", "hianime")
            else -> listOf("jinx", "hianime")
        }
        for (provider in order) {
            val result = when (provider) {
                "jinx" -> resolveViaJinx(anime, episode, audioMode, startPosMs)
                "hianime" -> resolveViaHiAnime(anime, episode, audioMode, startPosMs)
                else -> null
            }
            if (result != null) return@withContext result
        }
        null
    }

    private fun resolveViaJinx(
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long,
    ): PlaybackRequest? = runCatching {
        val base = prefs.sourceApiBaseUrl.ifBlank { KuroPrefs.DEFAULT_API_URL }
        val q = URLEncoder.encode(anime.title, "UTF-8")
        val searchRoot = JSONObject(getString("$base/api/search?q=$q"))
        if (!searchRoot.optBoolean("ok", false)) return@runCatching null
        val results = searchRoot.optJSONObject("data")?.optJSONArray("results") ?: return@runCatching null
        if (results.length() == 0) return@runCatching null

        // Levenshtein fuzzy matching (JustalK/ANIME-API pattern)
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        val targetNorm = normalizeTitle(anime.title)
        for (i in 0 until results.length()) {
            val candTitle = results.getJSONObject(i).optString("title")
            val dist = levenshtein(targetNorm, normalizeTitle(candTitle))
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        val slug = results.getJSONObject(bestIdx).optString("slug")
        if (slug.isBlank()) return@runCatching null

        val streamUrlApi = "$base/api/stream?slug=${URLEncoder.encode(slug, "UTF-8")}&episode=${episode.number}&type=${audioMode.key}"
        val streamRoot = JSONObject(getString(streamUrlApi))
        val data = streamRoot.optJSONObject("data") ?: return@runCatching null
        if (!streamRoot.optBoolean("ok", false)) return@runCatching null

        val hlsUrl = data.optJSONObject("master")?.optString("proxy")?.takeIf { it.isNotBlank() }
            ?: data.optJSONArray("sources")?.optJSONObject(0)?.optString("proxy")
            ?: data.optJSONObject("master")?.optString("file")
            ?: ""
        if (hlsUrl.isBlank()) return@runCatching null

        val captions = mutableListOf<CaptionTrack>()
        data.optJSONArray("subtitles")?.let { subs ->
            for (i in 0 until subs.length()) {
                val s = subs.getJSONObject(i)
                val kind = s.optString("kind")
                val url = s.optString("proxy").ifBlank { s.optString("file") }
                if (url.isNotBlank() && !kind.equals("thumbnails", true)) {
                    captions += CaptionTrack(
                        label = s.optString("label", "English"),
                        url = url,
                        language = s.optString("label", "en").take(2).lowercase(),
                        mimeType = if (url.contains(".srt", true)) "application/x-subrip" else "text/vtt",
                    )
                }
            }
        }

        // Inline intro/outro skip markers directly from stream response
        val skips = mutableListOf<SkipInterval>()
        data.optJSONObject("skip")?.let { skipObj ->
            skipObj.optJSONObject("intro")?.let { intro ->
                val s = intro.optDouble("start", -1.0)
                val e = intro.optDouble("end", -1.0)
                if (s >= 0 && e > s) skips += SkipInterval("Opening", s, e)
            }
            skipObj.optJSONObject("outro")?.let { outro ->
                val s = outro.optDouble("start", -1.0)
                val e = outro.optDouble("end", -1.0)
                if (s >= 0 && e > s) skips += SkipInterval("Ending", s, e)
            }
        }

        val serverName = data.optJSONObject("server")?.optString("name")?.takeIf { it.isNotBlank() } ?: "KuroFlow Built-in"
        PlaybackRequest(
            anime = anime,
            episodeNumber = episode.number,
            episodeTitle = episode.title,
            streamUrl = hlsUrl,
            audioMode = audioMode,
            captions = captions,
            skipIntervals = skips,
            startPositionMs = startPosMs,
            sourceName = "${audioMode.label} · $serverName",
        )
    }.getOrNull()

    /**
     * Built-in adapter for `ryanwtf7/hianime-api` (`/api/v2/hianime/...`).
     */
    private fun resolveViaHiAnime(
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long,
    ): PlaybackRequest? = runCatching {
        val base = prefs.hianimeApiBaseUrl
        if (base.isBlank()) return@runCatching null

        val q = URLEncoder.encode(anime.title, "UTF-8")
        val searchJson = JSONObject(getString("$base/api/v2/hianime/search?q=$q"))
        val animes = searchJson.optJSONObject("data")?.optJSONArray("animes") ?: return@runCatching null
        if (animes.length() == 0) return@runCatching null

        var bestId = animes.getJSONObject(0).optString("id")
        var bestDist = Int.MAX_VALUE
        val targetNorm = normalizeTitle(anime.title)
        for (i in 0 until animes.length()) {
            val a = animes.getJSONObject(i)
            val dist = levenshtein(targetNorm, normalizeTitle(a.optString("name")))
            if (dist < bestDist) {
                bestDist = dist
                bestId = a.optString("id")
            }
        }
        if (bestId.isBlank()) return@runCatching null

        val epsJson = JSONObject(getString("$base/api/v2/hianime/anime/$bestId/episodes"))
        val epsArr = epsJson.optJSONObject("data")?.optJSONArray("episodes") ?: return@runCatching null
        var epId = ""
        for (i in 0 until epsArr.length()) {
            val e = epsArr.getJSONObject(i)
            if (e.optInt("number", -1) == episode.number) {
                epId = e.optString("episodeId")
                break
            }
        }
        if (epId.isBlank()) return@runCatching null

        val srcJson = JSONObject(
            getString("$base/api/v2/hianime/episode/sources?animeEpisodeId=${URLEncoder.encode(epId, "UTF-8")}&server=hd-1&category=${audioMode.key}")
        )
        val data = srcJson.optJSONObject("data") ?: return@runCatching null
        val sources = data.optJSONArray("sources") ?: return@runCatching null
        if (sources.length() == 0) return@runCatching null
        val hlsUrl = sources.getJSONObject(0).optString("url")
        if (hlsUrl.isBlank()) return@runCatching null

        val captions = mutableListOf<CaptionTrack>()
        data.optJSONArray("tracks")?.let { tracks ->
            for (i in 0 until tracks.length()) {
                val t = tracks.getJSONObject(i)
                val url = t.optString("file")
                if (url.isNotBlank() && !t.optString("kind").equals("thumbnails", true)) {
                    captions += CaptionTrack(
                        label = t.optString("label", "English"),
                        url = url,
                        language = t.optString("label", "en").take(2).lowercase(),
                    )
                }
            }
        }

        val skips = mutableListOf<SkipInterval>()
        data.optJSONObject("intro")?.let { i ->
            val s = i.optDouble("start", -1.0); val e = i.optDouble("end", -1.0)
            if (s >= 0 && e > s) skips += SkipInterval("Opening", s, e)
        }
        data.optJSONObject("outro")?.let { o ->
            val s = o.optDouble("start", -1.0); val e = o.optDouble("end", -1.0)
            if (s >= 0 && e > s) skips += SkipInterval("Ending", s, e)
        }

        PlaybackRequest(
            anime = anime,
            episodeNumber = episode.number,
            episodeTitle = episode.title,
            streamUrl = hlsUrl,
            audioMode = audioMode,
            captions = captions,
            skipIntervals = skips,
            startPositionMs = startPosMs,
            sourceName = "${audioMode.label} · HiAnime HD-1",
            referer = data.optJSONObject("headers")?.optString("Referer")?.takeIf { it.isNotBlank() },
        )
    }.getOrNull()

    fun getCachedAnime(): List<AnimeItem> = db.getCachedAnime()
    fun searchLocal(query: String): List<AnimeItem> = db.searchLocal(query)
    fun getWatchHistory(): List<WatchRecord> = db.getWatchHistory()
    fun saveWatchProgress(anime: AnimeItem, episode: Int, posMs: Long, durMs: Long) =
        db.saveWatchProgress(anime, episode, posMs, durMs)
    fun isSaved(animeId: Long): Boolean = db.isSaved(animeId)
    fun toggleSaved(anime: AnimeItem): Boolean = db.toggleSaved(anime)
    fun getSavedAnime(): List<AnimeItem> = db.getSavedAnime()
    fun clearCache() = db.clearCache()

    private fun normalizeTitle(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]"), "")

    /** Classic Levenshtein distance for best-match title selection across providers. */
    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, b.length + 1)
        }
        return prev[b.length]
    }

    private fun parseAniListPageFallback(raw: String): List<AnimeItem> {
        val media = JSONObject(raw)
            .optJSONObject("data")
            ?.optJSONObject("Page")
            ?.optJSONArray("media") ?: return emptyList()
        val out = mutableListOf<AnimeItem>()
        for (i in 0 until media.length()) {
            val e = media.optJSONObject(i) ?: continue
            val id = e.optLong("id", -1L)
            if (id <= 0L) continue
            val titleObj = e.optJSONObject("title")
            val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                ?: titleObj?.optString("romaji")?.takeIf { it.isNotBlank() }
                ?: "Untitled"
            val coverObj = e.optJSONObject("coverImage")
            val colorHex = coverObj?.optString("color")?.removePrefix("#")?.trim().orEmpty()
            val seed = if (colorHex.length == 6) {
                (colorHex.toLongOrNull(16)?.or(0xFF000000L)) ?: 0xFF5B4CE6L
            } else 0xFF5B4CE6L
            val genresArr = e.optJSONArray("genres") ?: JSONArray()
            val desc = e.optString("description", "")
                .replace(Regex("<[^>]*>"), "")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#039;", "'")
                .trim()
            out += AnimeItem(
                id = id,
                malId = if (e.isNull("idMal")) null else e.optLong("idMal"),
                title = title,
                titleNative = titleObj?.optString("native")?.takeIf { it.isNotBlank() && it != "null" },
                description = desc,
                coverUrl = coverObj?.optString("extraLarge")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: coverObj?.optString("large")?.takeIf { it.isNotBlank() && it != "null" },
                bannerUrl = e.optString("bannerImage").takeIf { it.isNotBlank() && it != "null" },
                seedColorArgb = seed,
                episodesTotal = if (e.isNull("episodes")) null else e.optInt("episodes"),
                nextAiringEpisode = e.optJSONObject("nextAiringEpisode")?.optInt("episode"),
                status = e.optString("status", "UNKNOWN"),
                format = e.optString("format", "TV"),
                score = if (e.isNull("averageScore")) null else e.optInt("averageScore"),
                seasonYear = if (e.isNull("seasonYear")) null else e.optInt("seasonYear"),
                genres = List(genresArr.length()) { genresArr.optString(it) },
            )
        }
        return out
    }

    private fun parseAniSkipFallback(raw: String): List<SkipInterval> {
        val results = JSONObject(raw).optJSONArray("results") ?: return emptyList()
        val out = mutableListOf<SkipInterval>()
        for (i in 0 until results.length()) {
            val o = results.optJSONObject(i) ?: continue
            val kind = when (o.optString("skipType")) {
                "op", "mixed-op" -> "Opening"
                "ed", "mixed-ed" -> "Ending"
                "recap" -> "Recap"
                else -> continue
            }
            val iv = o.optJSONObject("interval") ?: continue
            val s = iv.optDouble("startTime", 0.0)
            val e = iv.optDouble("endTime", 0.0)
            if (e > s) out += SkipInterval(kind, s, e)
        }
        return out
    }

    private fun parseItemsArray(jsonArrayStr: String): List<AnimeItem> {
        val arr = JSONArray(jsonArrayStr)
        return List(arr.length()) { idx ->
            val o = arr.getJSONObject(idx)
            val genresArr = o.optJSONArray("genres") ?: JSONArray()
            AnimeItem(
                id = o.getLong("id"),
                malId = if (o.isNull("malId")) null else o.optLong("malId"),
                title = o.optString("title", "Untitled"),
                titleNative = if (o.isNull("titleNative")) null else o.optString("titleNative"),
                description = o.optString("description", ""),
                coverUrl = if (o.isNull("coverUrl")) null else o.optString("coverUrl"),
                bannerUrl = if (o.isNull("bannerUrl")) null else o.optString("bannerUrl"),
                seedColorArgb = o.optLong("seedColorArgb", 0xFF5B4CE6L),
                episodesTotal = if (o.isNull("episodesTotal")) null else o.optInt("episodesTotal"),
                nextAiringEpisode = if (o.isNull("nextAiringEpisode")) null else o.optInt("nextAiringEpisode"),
                status = o.optString("status", "UNKNOWN"),
                format = o.optString("format", "TV"),
                score = if (o.isNull("score")) null else o.optInt("score"),
                seasonYear = if (o.isNull("seasonYear")) null else o.optInt("seasonYear"),
                genres = List(genresArr.length()) { genresArr.optString(it) },
            )
        }
    }

    private fun postJson(urlStr: String, body: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 9000
            readTimeout = 12000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KuroFlow/0.5 (Android; Complexity Ecosystem)")
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun getString(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KuroFlow/0.5 (Android; Complexity Ecosystem)")
        }
        try {
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val ANILIST_URL = "https://graphql.anilist.co"
    }
}
