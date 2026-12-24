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
import java.util.concurrent.ConcurrentHashMap

data class ProviderPing(
    val ok: Boolean,
    val label: String,
    val latencyMs: Long,
)

private data class TimedEntry<T>(val value: T, val expiresAtMs: Long) {
    fun isFresh(): Boolean = System.currentTimeMillis() < expiresAtMs
}

/**
 * Fast, multi-API KuroFlow engine with in-memory TTL caches & Levenshtein matching:
 * 1. KuroFlow Built-in (Jinx API on Vercel — verified live 1080p HLS + captions + inline skip)
 * 2. AllAnime GraphQL (`api.allanime.day/api` — zero-setup direct HLS/MP4 resolver)
 * 3. HiAnime API (`ryanwtf7/hianime-api` `/api/v2/hianime/...` — optional instance URL)
 * 4. Consumet Meta API (`/meta/anilist/watch/...` — optional instance URL)
 */
class AnimeRepository(
    private val db: KuroDatabase,
    private val prefs: KuroPrefs,
) {
    private val episodeCache = ConcurrentHashMap<Long, TimedEntry<List<EpisodeInfo>>>()
    private val skipCache = ConcurrentHashMap<String, TimedEntry<List<SkipInterval>>>()
    private val streamCache = ConcurrentHashMap<String, TimedEntry<PlaybackRequest>>()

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

    /**
     * Fetches a distinct seasonal/airing popular feed so Home's Discover section
     * and the Recommendation Engine draw from a broader catalog.
     */
    suspend fun fetchPopular(pageSize: Int = 20): List<AnimeItem> = withContext(Dispatchers.IO) {
        val query = """
            query (${"$"}perPage: Int) {
              Page(page: 1, perPage: ${"$"}perPage) {
                media(type: ANIME, status: RELEASING, sort: [SCORE_DESC, POPULARITY_DESC]) {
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
        }
        parsed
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
        episodeCache[anime.id]?.takeIf { it.isFresh() }?.let { return@withContext it.value }

        val fallbackCount = anime.displayEpisodeCount.coerceIn(1, 100)
        val fallback = (1..fallbackCount).map { ep ->
            EpisodeInfo(
                number = ep,
                title = "Episode $ep",
                thumbnailUrl = anime.bannerUrl,
                overview = "",
                airDate = null,
            )
        }
        val fetched = runCatching {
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
                val title = titleObj?.optString("en")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: titleObj?.optString("x-jat")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: "Episode $num"
                val img = o.optString("image").takeIf { it.isNotBlank() && it != "null" && it.startsWith("http") }
                    ?: o.optString("thumbnail").takeIf { it.isNotBlank() && it != "null" && it.startsWith("http") }
                    ?: anime.bannerUrl
                list += EpisodeInfo(
                    number = num,
                    title = title,
                    thumbnailUrl = img,
                    overview = o.optString("overview", "").takeUnless { it == "null" }.orEmpty(),
                    airDate = o.optString("airDateUtc").take(10).takeIf { it.isNotBlank() && it != "null" },
                )
            }
            if (list.isEmpty()) fallback else list.sortedBy { it.number }
        }.getOrDefault(fallback)

        episodeCache[anime.id] = TimedEntry(fetched, System.currentTimeMillis() + 10 * 60_000L)
        fetched
    }

    suspend fun fetchAniSkip(malId: Long?, episodeNumber: Int): List<SkipInterval> =
        withContext(Dispatchers.IO) {
            if (malId == null) return@withContext emptyList()
            val cacheKey = "$malId:$episodeNumber"
            skipCache[cacheKey]?.takeIf { it.isFresh() }?.let { return@withContext it.value }

            val url =
                "https://api.aniskip.com/v2/skip-times/$malId/$episodeNumber?types[]=op&types[]=ed&types[]=recap&episodeLength=0"
            val result = runCatching {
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

            skipCache[cacheKey] = TimedEntry(result, System.currentTimeMillis() + 15 * 60_000L)
            result
        }

    suspend fun pingProvider(): ProviderPing = withContext(Dispatchers.IO) {
        val base = prefs.builtInApiBaseUrl
        val start = System.currentTimeMillis()
        runCatching {
            val raw = getString("$base/api/health")
            val ok = JSONObject(raw).optBoolean("ok", false)
            ProviderPing(ok = ok, label = "Built-in Engine", latencyMs = System.currentTimeMillis() - start)
        }.getOrElse {
            ProviderPing(ok = false, label = "Built-in Engine", latencyMs = System.currentTimeMillis() - start)
        }
    }

    /**
     * Multi-API waterfall with TTL stream cache & automatic fallback.
     * Custom user endpoints are never mixed with exposed built-in URLs.
     */
    suspend fun resolveStreamMultiProvider(
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long = 0L,
        providerOverride: String? = null,
    ): PlaybackRequest? = withContext(Dispatchers.IO) {
        val mode = providerOverride ?: prefs.preferredProvider
        val cacheKey = "${anime.id}:${episode.number}:${audioMode.key}:$mode"
        if (providerOverride == null) {
            streamCache[cacheKey]?.takeIf { it.isFresh() }?.let { cached ->
                return@withContext cached.value.copy(startPositionMs = startPosMs)
            }
        }

        // First try enabled custom endpoints when user prefers "custom"
        val customList = prefs.customEndpoints.filter { it.enabled && it.baseUrl.isNotBlank() }
        if (mode == "custom") {
            for (ep in customList) {
                val res = resolveCustomEndpoint(ep, anime, episode, audioMode, startPosMs)
                if (res != null) {
                    streamCache[cacheKey] = TimedEntry(res, System.currentTimeMillis() + 4 * 60_000L)
                    return@withContext res
                }
            }
        }

        val order = when (mode) {
            "allanime" -> listOf("allanime", "builtin")
            "builtin" -> listOf("builtin", "allanime")
            else -> listOf("builtin", "allanime")
        }

        for (provider in order) {
            val result = when (provider) {
                "builtin" -> when (audioMode) {
                    AudioMode.HINDI -> resolveViaJinxHindi(prefs.builtInApiBaseUrl, "Built-in Hindi", anime, episode, startPosMs)
                    else -> resolveViaJinx(prefs.builtInApiBaseUrl, "Built-in", anime, episode, audioMode, startPosMs)
                }
                "allanime" -> if (audioMode == AudioMode.HINDI) null else resolveViaAllAnime(anime, episode, audioMode, startPosMs)
                else -> null
            }
            if (result != null) {
                streamCache[cacheKey] = TimedEntry(result, System.currentTimeMillis() + 4 * 60_000L)
                return@withContext result
            }
        }

        // Finally fall back to any enabled custom endpoints in auto mode
        if (mode != "custom") {
            for (ep in customList) {
                val res = resolveCustomEndpoint(ep, anime, episode, audioMode, startPosMs)
                if (res != null) {
                    streamCache[cacheKey] = TimedEntry(res, System.currentTimeMillis() + 4 * 60_000L)
                    return@withContext res
                }
            }
        }
        null
    }

    private fun resolveCustomEndpoint(
        ep: CustomEndpoint,
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long,
    ): PlaybackRequest? = when (ep.type) {
        "hianime" -> resolveViaHiAnime(ep.baseUrl, ep.name, anime, episode, audioMode, startPosMs)
        "consumet" -> resolveViaConsumet(ep.baseUrl, ep.name, anime, episode, audioMode, startPosMs)
        else -> if (audioMode == AudioMode.HINDI) {
            resolveViaJinxHindi(ep.baseUrl, ep.name, anime, episode, startPosMs)
        } else {
            resolveViaJinx(ep.baseUrl, ep.name, anime, episode, audioMode, startPosMs)
        }
    }

    /**
     * Searches Jinx-compatible providers for a Hindi-dubbed listing (e.g. "Naruto Hindi").
     */
    private fun resolveViaJinxHindi(
        base: String,
        providerLabel: String,
        anime: AnimeItem,
        episode: EpisodeInfo,
        startPosMs: Long,
    ): PlaybackRequest? = runCatching {
        val queries = listOf("${anime.title} hindi", "${anime.title} hindi dub")
        for (rawQ in queries) {
            val q = URLEncoder.encode(rawQ, "UTF-8")
            val searchRoot = JSONObject(getString("$base/api/search?q=$q"))
            if (!searchRoot.optBoolean("ok", false)) continue
            val results = searchRoot.optJSONObject("data")?.optJSONArray("results") ?: continue
            var matchedSlug = ""
            for (i in 0 until results.length()) {
                val item = results.getJSONObject(i)
                val t = item.optString("title").lowercase()
                if (t.contains("hindi")) {
                    matchedSlug = item.optString("slug")
                    break
                }
            }
            if (matchedSlug.isBlank()) continue
            val streamRoot = JSONObject(getString("$base/api/stream?slug=${URLEncoder.encode(matchedSlug, "UTF-8")}&episode=${episode.number}&type=dub"))
            val data = streamRoot.optJSONObject("data") ?: continue
            if (!streamRoot.optBoolean("ok", false)) continue
            val hlsUrl = data.optJSONObject("master")?.optString("proxy")?.takeIf { it.isNotBlank() }
                ?: data.optJSONArray("sources")?.optJSONObject(0)?.optString("proxy")
                ?: data.optJSONObject("master")?.optString("file")
                ?: ""
            if (hlsUrl.isNotBlank()) {
                return@runCatching PlaybackRequest(
                    anime = anime,
                    episodeNumber = episode.number,
                    episodeTitle = episode.title,
                    streamUrl = hlsUrl,
                    audioMode = AudioMode.HINDI,
                    skipIntervals = parseSkipObject(data.optJSONObject("skip")),
                    startPositionMs = startPosMs,
                    sourceName = "Hindi Dub · $providerLabel",
                )
            }
        }
        null
    }.getOrNull()

    /** Quietly warms the next episode in the cache while watching. */
    suspend fun prefetchNextEpisode(anime: AnimeItem, nextEpisode: EpisodeInfo, audioMode: AudioMode) {
        withContext(Dispatchers.IO) {
            runCatching { resolveStreamMultiProvider(anime, nextEpisode, audioMode, 0L) }
        }
    }

    private fun resolveViaJinx(
        base: String,
        providerLabel: String,
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long,
    ): PlaybackRequest? = runCatching {
        val queries = buildList {
            add(anime.title)
            val stripped = anime.title
                .replace(Regex("\\s*[:\\-]\\s+.*$"), "")
                .replace(Regex("\\s*(Season\\s*\\d+|\\d+(st|nd|rd|th)\\s*Season|Part\\s*\\d+)$", RegexOption.IGNORE_CASE), "")
                .trim()
            if (stripped.length >= 3 && stripped != anime.title) add(stripped)
            anime.titleNative?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.distinct()

        var slug = ""
        for (rawQ in queries) {
            val q = URLEncoder.encode(rawQ, "UTF-8")
            val searchRoot = runCatching { JSONObject(getString("$base/api/search?q=$q")) }.getOrNull() ?: continue
            if (!searchRoot.optBoolean("ok", false)) continue
            val results = searchRoot.optJSONObject("data")?.optJSONArray("results") ?: continue
            if (results.length() == 0) continue

            val bestIdx = pickBestMatch(anime.title, results) { obj ->
                val en = obj.optString("title")
                val jp = obj.optString("titleJp")
                if (jp.isNotBlank() && levenshtein(normalizeTitle(anime.title), normalizeTitle(jp)) <
                    levenshtein(normalizeTitle(anime.title), normalizeTitle(en))
                ) jp else en
            }
            val candidate = results.getJSONObject(bestIdx).optString("slug")
            if (candidate.isNotBlank()) {
                slug = candidate
                break
            }
        }
        if (slug.isBlank()) return@runCatching null

        val streamUrlApi = "$base/api/stream?slug=${URLEncoder.encode(slug, "UTF-8")}&episode=${episode.number}&type=${audioMode.key}"
        val streamRoot = JSONObject(getString(streamUrlApi))
        val data = streamRoot.optJSONObject("data") ?: return@runCatching null
        if (!streamRoot.optBoolean("ok", false)) return@runCatching null

        // Do not silently lie if the server fell back to Japanese when Dub was requested
        val epObj = data.optJSONObject("episode")
        val serverType = data.optJSONObject("server")?.optString("type")?.lowercase().orEmpty()
        if (audioMode == AudioMode.DUB) {
            if (epObj != null && epObj.has("dub") && !epObj.optBoolean("dub", true)) return@runCatching null
            if (serverType.isNotBlank() && serverType != "dub") return@runCatching null
        }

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
                    val label = s.optString("label", "English").ifBlank { "English" }
                    val isDef = s.optBoolean("default", false) || label.startsWith("english", true)
                    captions += CaptionTrack(
                        label = label,
                        url = url,
                        language = label.take(2).lowercase(),
                        mimeType = if (url.contains(".srt", true)) "application/x-subrip" else "text/vtt",
                        isDefault = isDef,
                    )
                }
            }
        }
        val sortedCaptions = captions.sortedByDescending { it.isDefault }

        val skips = parseSkipObject(data.optJSONObject("skip"))
        val serverName = data.optJSONObject("server")?.optString("name")?.takeIf { it.isNotBlank() } ?: providerLabel
        PlaybackRequest(
            anime = anime,
            episodeNumber = episode.number,
            episodeTitle = episode.title,
            streamUrl = hlsUrl,
            audioMode = audioMode,
            captions = sortedCaptions,
            skipIntervals = skips,
            startPositionMs = startPosMs,
            sourceName = "${audioMode.label} · $serverName",
        )
    }.getOrNull()

    /**
     * Built-in AllAnime GraphQL resolver (`https://api.allanime.day/api`).
     */
    private fun resolveViaAllAnime(
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long,
    ): PlaybackRequest? = runCatching {
        val searchQuery = """
            query(${"$"}search: SearchInput) {
              shows(search: ${"$"}search, limit: 8, page: 1, countryOrigin: ALL) {
                edges { _id name englishName }
              }
            }
        """.trimIndent()
        val searchBody = JSONObject()
            .put("query", searchQuery)
            .put("variables", JSONObject().put("search", JSONObject().put("query", anime.title)))
            .toString()

        val searchJson = JSONObject(postJson("https://api.allanime.day/api", searchBody, mapOf("Referer" to "https://allmanga.to/")))
        val edges = searchJson.optJSONObject("data")?.optJSONObject("shows")?.optJSONArray("edges")
            ?: return@runCatching null
        if (edges.length() == 0) return@runCatching null

        val bestIdx = pickBestMatch(anime.title, edges) {
            it.optString("englishName").ifBlank { it.optString("name") }
        }
        val showId = edges.getJSONObject(bestIdx).optString("_id")
        if (showId.isBlank()) return@runCatching null

        val epQuery = """
            query (${"$"}showId: String!, ${"$"}translationType: VaildTranslationTypeEnumType!, ${"$"}episodeString: String!) {
              episode(showId: ${"$"}showId, translationType: ${"$"}translationType, episodeString: ${"$"}episodeString) {
                sourceUrls
              }
            }
        """.trimIndent()
        val epBody = JSONObject()
            .put("query", epQuery)
            .put(
                "variables",
                JSONObject()
                    .put("showId", showId)
                    .put("translationType", audioMode.key)
                    .put("episodeString", episode.number.toString()),
            )
            .toString()

        val epJson = JSONObject(postJson("https://api.allanime.day/api", epBody, mapOf("Referer" to "https://allmanga.to/")))
        val urls = epJson.optJSONObject("data")?.optJSONObject("episode")?.optJSONArray("sourceUrls")
            ?: return@runCatching null

        for (i in 0 until urls.length()) {
            val s = urls.getJSONObject(i)
            val rawUrl = s.optString("sourceUrl")
            if (rawUrl.startsWith("http") && (rawUrl.contains(".m3u8") || rawUrl.contains(".mp4"))) {
                return@runCatching PlaybackRequest(
                    anime = anime,
                    episodeNumber = episode.number,
                    episodeTitle = episode.title,
                    streamUrl = rawUrl,
                    audioMode = audioMode,
                    startPositionMs = startPosMs,
                    sourceName = "${audioMode.label} · AllAnime",
                    referer = "https://allmanga.to/",
                )
            }
        }
        null
    }.getOrNull()

    private fun resolveViaHiAnime(
        base: String,
        providerLabel: String,
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long,
    ): PlaybackRequest? = runCatching {
        if (base.isBlank()) return@runCatching null

        val q = URLEncoder.encode(anime.title, "UTF-8")
        val searchJson = JSONObject(getString("$base/api/v2/hianime/search?q=$q"))
        val animes = searchJson.optJSONObject("data")?.optJSONArray("animes") ?: return@runCatching null
        if (animes.length() == 0) return@runCatching null

        val bestIdx = pickBestMatch(anime.title, animes) { it.optString("name") }
        val bestId = animes.getJSONObject(bestIdx).optString("id")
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
        val hlsUrl = data.optJSONArray("sources")?.optJSONObject(0)?.optString("url") ?: return@runCatching null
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

        PlaybackRequest(
            anime = anime,
            episodeNumber = episode.number,
            episodeTitle = episode.title,
            streamUrl = hlsUrl,
            audioMode = audioMode,
            captions = captions,
            skipIntervals = parseSkipObject(data),
            startPositionMs = startPosMs,
            sourceName = "${audioMode.label} · $providerLabel",
            referer = data.optJSONObject("headers")?.optString("Referer")?.takeIf { it.isNotBlank() },
        )
    }.getOrNull()

    private fun resolveViaConsumet(
        base: String,
        providerLabel: String,
        anime: AnimeItem,
        episode: EpisodeInfo,
        audioMode: AudioMode,
        startPosMs: Long,
    ): PlaybackRequest? = runCatching {
        if (base.isBlank()) return@runCatching null

        val endpoint = "$base/meta/anilist/watch/${anime.id}-${episode.number}?category=${audioMode.key}"
        val root = JSONObject(getString(endpoint))
        val sources = root.optJSONArray("sources") ?: return@runCatching null
        if (sources.length() == 0) return@runCatching null

        var bestUrl = sources.getJSONObject(0).optString("url")
        for (i in 0 until sources.length()) {
            val s = sources.getJSONObject(i)
            val q = s.optString("quality")
            if (q.contains("1080") || q.contains("auto") || q.contains("default")) {
                val u = s.optString("url")
                if (u.isNotBlank()) { bestUrl = u; break }
            }
        }
        if (bestUrl.isBlank()) return@runCatching null

        val captions = mutableListOf<CaptionTrack>()
        root.optJSONArray("subtitles")?.let { subs ->
            for (i in 0 until subs.length()) {
                val s = subs.getJSONObject(i)
                val u = s.optString("url")
                if (u.isNotBlank()) {
                    captions += CaptionTrack(
                        label = s.optString("lang", "English"),
                        url = u,
                        language = s.optString("lang", "en").take(2).lowercase(),
                    )
                }
            }
        }

        PlaybackRequest(
            anime = anime,
            episodeNumber = episode.number,
            episodeTitle = episode.title,
            streamUrl = bestUrl,
            audioMode = audioMode,
            captions = captions,
            startPositionMs = startPosMs,
            sourceName = "${audioMode.label} · $providerLabel",
            referer = root.optJSONObject("headers")?.optString("Referer")?.takeIf { it.isNotBlank() },
        )
    }.getOrNull()

    fun getCachedAnime(): List<AnimeItem> = db.getCachedAnime()
    fun getAnimeById(id: Long): AnimeItem? = db.getAnimeById(id)
    fun searchLocal(query: String): List<AnimeItem> = db.searchLocal(query)
    fun getWatchHistory(): List<WatchRecord> = db.getWatchHistory()
    fun saveWatchProgress(anime: AnimeItem, episode: Int, posMs: Long, durMs: Long) =
        db.saveWatchProgress(anime, episode, posMs, durMs)
    fun isSaved(animeId: Long): Boolean = db.isSaved(animeId)
    fun toggleSaved(anime: AnimeItem): Boolean = db.toggleSaved(anime)
    fun getSavedAnime(): List<AnimeItem> = db.getSavedAnime()
    fun getDownloads(): List<DownloadItem> = db.getDownloads()
    fun saveDownload(item: DownloadItem) = db.upsertDownload(item)
    fun removeDownload(animeId: Long, episodeNumber: Int) = db.deleteDownload(animeId, episodeNumber)
    fun clearCache() {
        episodeCache.clear()
        skipCache.clear()
        streamCache.clear()
        db.clearCache()
    }

    private fun parseSkipObject(skipObj: JSONObject?): List<SkipInterval> {
        if (skipObj == null) return emptyList()
        val skips = mutableListOf<SkipInterval>()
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
        return skips
    }

    private fun pickBestMatch(target: String, arr: JSONArray, titleOf: (JSONObject) -> String): Int {
        val targetNorm = normalizeTitle(target)
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        for (i in 0 until arr.length()) {
            val cand = titleOf(arr.getJSONObject(i))
            val dist = levenshtein(targetNorm, normalizeTitle(cand))
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun normalizeTitle(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]"), "")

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

    private fun postJson(urlStr: String, body: String, extraHeaders: Map<String, String> = emptyMap()): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 9000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KuroFlow/1.1 (Android; Complexity Ecosystem)")
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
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
            connectTimeout = 6000
            readTimeout = 9000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KuroFlow/1.1 (Android; Complexity Ecosystem)")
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
