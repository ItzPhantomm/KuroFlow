package com.kuroflow.anime.data

import com.kuroflow.anime.core.NativeCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Unified KuroFlow data layer:
 * - AniList GraphQL catalogue & search (parsed in Rust `core-ffi`)
 * - Ani.Zip cross-DB episode metadata (real titles, thumbnails, overviews, air dates — same as AniDash)
 * - AniSkip v2 OP/ED/Recap timings (parsed in Rust `core-ffi`)
 * - Pluggable AniDash/Consumet-compatible source API resolver (no fake/hardcoded preview streams)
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

    /**
     * Fetches real episode metadata (titles, thumbnails, overviews, air dates) from Ani.Zip,
     * the same cross-database bridge used by AniDash.
     */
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

    /**
     * Resolves an episode stream via KuroFlow's Jinx API (`kuroflow-api.vercel.app`):
     * 1. `GET /api/search?q={title}` -> pick best matching slug
     * 2. `GET /api/stream?slug={slug}&episode={ep}&type={sub|dub}` -> signed HLS proxy, subtitles, skip times
     */
    suspend fun resolveFromConfiguredApi(
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long = 0L,
    ): PlaybackRequest? = withContext(Dispatchers.IO) {
        val base = prefs.sourceApiBaseUrl.ifBlank { KuroPrefs.DEFAULT_API_URL }
        runCatching {
            val encodedTitle = java.net.URLEncoder.encode(anime.title, "UTF-8")
            val searchRaw = getString("$base/api/search?q=$encodedTitle")
            val searchRoot = JSONObject(searchRaw)
            if (searchRoot.optBoolean("ok", false)) {
                val results = searchRoot.optJSONObject("data")?.optJSONArray("results")
                if (results != null && results.length() > 0) {
                    var slug = results.getJSONObject(0).optString("slug")
                    val wanted = anime.title.lowercase().replace(Regex("[^a-z0-9]"), "")
                    for (i in 0 until results.length()) {
                        val candidate = results.getJSONObject(i)
                        val cTitle = candidate.optString("title").lowercase().replace(Regex("[^a-z0-9]"), "")
                        if (cTitle == wanted) {
                            slug = candidate.optString("slug")
                            break
                        }
                    }
                    if (slug.isNotBlank()) {
                        val streamRaw = getString("$base/api/stream?slug=${java.net.URLEncoder.encode(slug, "UTF-8")}&episode=${episode.number}&type=${audioMode.key}")
                        val streamRoot = JSONObject(streamRaw)
                        val data = streamRoot.optJSONObject("data")
                        if (streamRoot.optBoolean("ok", false) && data != null) {
                            val streamUrl = data.optJSONObject("master")?.optString("proxy")?.takeIf { it.isNotBlank() }
                                ?: data.optJSONArray("sources")?.optJSONObject(0)?.optString("proxy")
                                ?: ""
                            if (streamUrl.isNotBlank()) {
                                val captions = mutableListOf<CaptionTrack>()
                                val subs = data.optJSONArray("subtitles")
                                if (subs != null) {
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
                                return@runCatching PlaybackRequest(
                                    anime = anime,
                                    episodeNumber = episode.number,
                                    episodeTitle = episode.title,
                                    streamUrl = streamUrl,
                                    audioMode = audioMode,
                                    captions = captions,
                                    startPositionMs = startPosMs,
                                    sourceName = "${audioMode.label} · KuroFlow API",
                                )
                            }
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    fun getCachedAnime(): List<AnimeItem> = db.getCachedAnime()
    fun searchLocal(query: String): List<AnimeItem> = db.searchLocal(query)
    fun getWatchHistory(): List<WatchRecord> = db.getWatchHistory()
    fun saveWatchProgress(anime: AnimeItem, episode: Int, posMs: Long, durMs: Long) =
        db.saveWatchProgress(anime, episode, posMs, durMs)
    fun isSaved(animeId: Long): Boolean = db.isSaved(animeId)
    fun toggleSaved(anime: AnimeItem): Boolean = db.toggleSaved(anime)
    fun getSavedAnime(): List<AnimeItem> = db.getSavedAnime()
    fun clearCache() = db.clearCache()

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
            setRequestProperty("User-Agent", "KuroFlow/0.3 (Android; Complexity Ecosystem)")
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
            connectTimeout = 8000
            readTimeout = 12000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KuroFlow/0.3 (Android; Complexity Ecosystem)")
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
