package com.kuroflow.anime.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Real offline episode downloader for KuroFlow.
 * - For HLS (`.m3u8` / proxy URLs): fetches master -> picks best variant -> downloads segments
 *   into `filesDir/downloads/{animeId}_ep{ep}/` and writes a local playable `offline.m3u8`.
 * - For direct `.mp4` streams: streams directly to `episode.mp4` with live byte progress.
 */
class EpisodeDownloader(private val context: Context) {

    suspend fun download(
        animeId: Long,
        episodeNumber: Int,
        streamUrl: String,
        referer: String? = null,
        onProgress: (Float) -> Unit,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "downloads/${animeId}_ep$episodeNumber").apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }

            val looksLikeHls = streamUrl.contains(".m3u8", true) ||
                streamUrl.contains("/api/proxy", true) ||
                streamUrl.contains("mpegurl", true)

            if (looksLikeHls) {
                downloadHls(streamUrl, referer, dir, onProgress)
            } else {
                downloadDirectFile(streamUrl, referer, File(dir, "episode.mp4"), onProgress)
            }
        }
    }

    fun deleteLocal(localPath: String?) {
        if (localPath.isNullOrBlank()) return
        runCatching {
            val f = File(localPath)
            val parent = if (f.isFile) f.parentFile else f
            parent?.deleteRecursively()
        }
    }

    private fun downloadHls(
        masterUrl: String,
        referer: String?,
        outDir: File,
        onProgress: (Float) -> Unit,
    ): String {
        val masterText = fetchBytes(masterUrl, referer).toString(Charsets.UTF_8)
        val mediaPlaylistUrl = resolveVariantUrl(masterText, masterUrl)
        val playlistText = if (mediaPlaylistUrl == masterUrl) masterText
        else fetchBytes(mediaPlaylistUrl, referer).toString(Charsets.UTF_8)

        val lines = playlistText.lines()
        val segmentUrls = mutableListOf<String>()
        for (line in lines) {
            val t = line.trim()
            if (t.isNotEmpty() && !t.startsWith("#")) {
                segmentUrls += resolveRelative(mediaPlaylistUrl, t)
            }
        }
        if (segmentUrls.isEmpty()) {
            throw IllegalStateException("No playable HLS segments found")
        }

        val maxSegs = segmentUrls.size
        val localPlaylist = StringBuilder()
        var segIndex = 0
        for (line in lines) {
            val t = line.trim()
            if (t.isNotEmpty() && !t.startsWith("#")) {
                val segUrl = resolveRelative(mediaPlaylistUrl, t)
                val segFile = File(outDir, "seg_${"%05d".format(segIndex)}.ts")
                val bytes = fetchBytes(segUrl, referer)
                segFile.writeBytes(bytes)
                localPlaylist.append(segFile.absolutePath).append('\n')
                segIndex++
                onProgress((segIndex.toFloat() / maxSegs.toFloat()).coerceIn(0f, 1f))
            } else if (!t.startsWith("#EXT-X-KEY")) {
                localPlaylist.append(line).append('\n')
            }
        }

        val outManifest = File(outDir, "offline.m3u8")
        outManifest.writeText(localPlaylist.toString(), Charsets.UTF_8)
        onProgress(1f)
        return outManifest.absolutePath
    }

    private fun resolveVariantUrl(manifest: String, baseUrl: String): String {
        val lines = manifest.lines()
        var bestUrl: String? = null
        var bestBw = -1L
        for (i in lines.indices) {
            val t = lines[i].trim()
            if (t.startsWith("#EXT-X-STREAM-INF:")) {
                val bw = Regex("BANDWIDTH=(\\d+)").find(t)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                val next = lines.getOrNull(i + 1)?.trim().orEmpty()
                if (next.isNotEmpty() && !next.startsWith("#") && bw >= bestBw) {
                    bestBw = bw
                    bestUrl = resolveRelative(baseUrl, next)
                }
            }
        }
        return bestUrl ?: baseUrl
    }

    private fun downloadDirectFile(
        urlStr: String,
        referer: String?,
        outFile: File,
        onProgress: (Float) -> Unit,
    ): String {
        val conn = openConn(urlStr, referer)
        try {
            val total = conn.contentLengthLong.coerceAtLeast(1L)
            var downloaded = 0L
            conn.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        downloaded += read
                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            onProgress(1f)
            return outFile.absolutePath
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchBytes(urlStr: String, referer: String?): ByteArray {
        val conn = openConn(urlStr, referer)
        return try {
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openConn(urlStr: String, referer: String?): HttpURLConnection =
        (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "KuroFlow/1.0 (Android; Complexity Ecosystem)")
            referer?.let { setRequestProperty("Referer", it) }
        }

    private fun resolveRelative(baseUrl: String, relative: String): String {
        if (relative.startsWith("http://") || relative.startsWith("https://")) return relative
        return runCatching { URL(URL(baseUrl), relative).toString() }.getOrDefault(relative)
    }
}
