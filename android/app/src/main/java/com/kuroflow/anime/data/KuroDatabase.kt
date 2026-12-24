package com.kuroflow.anime.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.kuroflow.anime.core.NativeCore
import org.json.JSONArray

/**
 * Offline-first SQLite cache (WAL mode) storing anime metadata, watch history,
 * and saved library entries.
 */
class KuroDatabase(context: Context) : SQLiteOpenHelper(context, "kuroflow.db", null, 2) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Also touch Rust canonical schema SQL so NativeCore initializes early.
        NativeCore.schemaSql()
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS anime (
                id INTEGER PRIMARY KEY,
                mal_id INTEGER,
                title TEXT NOT NULL,
                title_native TEXT,
                description TEXT NOT NULL,
                cover_url TEXT,
                banner_url TEXT,
                seed_color_argb INTEGER NOT NULL,
                episodes_total INTEGER,
                next_airing_episode INTEGER,
                status TEXT NOT NULL,
                format TEXT NOT NULL,
                score INTEGER,
                season_year INTEGER,
                genres_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS watch_history (
                anime_id INTEGER PRIMARY KEY,
                episode_number INTEGER NOT NULL,
                position_ms INTEGER NOT NULL,
                duration_ms INTEGER NOT NULL,
                watched_at INTEGER NOT NULL,
                FOREIGN KEY (anime_id) REFERENCES anime(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS saved_library (
                anime_id INTEGER PRIMARY KEY,
                added_at INTEGER NOT NULL,
                FOREIGN KEY (anime_id) REFERENCES anime(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        createDownloadsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createDownloadsTable(db)
        }
    }

    private fun createDownloadsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS downloads (
                anime_id INTEGER NOT NULL,
                episode_number INTEGER NOT NULL,
                anime_title TEXT NOT NULL,
                episode_title TEXT NOT NULL,
                progress REAL NOT NULL,
                state TEXT NOT NULL,
                local_path TEXT,
                error_message TEXT,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (anime_id, episode_number)
            )
            """.trimIndent()
        )
    }

    fun cacheAnime(items: List<AnimeItem>) {
        if (items.isEmpty()) return
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            items.forEach { item ->
                val values = ContentValues().apply {
                    put("id", item.id)
                    if (item.malId != null) put("mal_id", item.malId) else putNull("mal_id")
                    put("title", item.title)
                    put("title_native", item.titleNative)
                    put("description", item.description)
                    put("cover_url", item.coverUrl)
                    put("banner_url", item.bannerUrl)
                    put("seed_color_argb", item.seedColorArgb)
                    if (item.episodesTotal != null) put("episodes_total", item.episodesTotal) else putNull("episodes_total")
                    if (item.nextAiringEpisode != null) put("next_airing_episode", item.nextAiringEpisode) else putNull("next_airing_episode")
                    put("status", item.status)
                    put("format", item.format)
                    if (item.score != null) put("score", item.score) else putNull("score")
                    if (item.seasonYear != null) put("season_year", item.seasonYear) else putNull("season_year")
                    put("genres_json", JSONArray(item.genres).toString())
                    put("updated_at", now)
                }
                db.insertWithOnConflict("anime", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getCachedAnime(limit: Int = 30): List<AnimeItem> {
        val out = mutableListOf<AnimeItem>()
        readableDatabase.rawQuery(
            "SELECT * FROM anime ORDER BY COALESCE(score, 0) DESC, updated_at DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            while (c.moveToNext()) out += c.toAnimeItem()
        }
        return out
    }

    fun getAnimeById(id: Long): AnimeItem? =
        readableDatabase.rawQuery(
            "SELECT * FROM anime WHERE id = ? LIMIT 1",
            arrayOf(id.toString()),
        ).use { c -> if (c.moveToFirst()) c.toAnimeItem() else null }

    fun searchLocal(query: String): List<AnimeItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val out = mutableListOf<AnimeItem>()
        readableDatabase.rawQuery(
            "SELECT * FROM anime WHERE title LIKE ? OR title_native LIKE ? ORDER BY COALESCE(score, 0) DESC LIMIT 25",
            arrayOf("%$trimmed%", "%$trimmed%"),
        ).use { c ->
            while (c.moveToNext()) out += c.toAnimeItem()
        }
        return out
    }

    fun saveWatchProgress(anime: AnimeItem, episodeNumber: Int, positionMs: Long, durationMs: Long) {
        cacheAnime(listOf(anime))
        val values = ContentValues().apply {
            put("anime_id", anime.id)
            put("episode_number", episodeNumber)
            put("position_ms", positionMs.coerceAtLeast(0L))
            put("duration_ms", durationMs.coerceAtLeast(0L))
            put("watched_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("watch_history", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getWatchHistory(): List<WatchRecord> {
        val out = mutableListOf<WatchRecord>()
        readableDatabase.rawQuery(
            """
            SELECT h.anime_id, a.title, a.cover_url, h.episode_number,
                   h.position_ms, h.duration_ms, h.watched_at, a.seed_color_argb
            FROM watch_history h
            JOIN anime a ON a.id = h.anime_id
            ORDER BY h.watched_at DESC
            LIMIT 30
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out += WatchRecord(
                    animeId = c.getLong(0),
                    title = c.getString(1),
                    coverUrl = c.getString(2),
                    episodeNumber = c.getInt(3),
                    positionMs = c.getLong(4),
                    durationMs = c.getLong(5),
                    watchedAt = c.getLong(6),
                    seedColorArgb = c.getLong(7),
                )
            }
        }
        return out
    }

    fun isSaved(animeId: Long): Boolean =
        readableDatabase.rawQuery(
            "SELECT 1 FROM saved_library WHERE anime_id = ? LIMIT 1",
            arrayOf(animeId.toString()),
        ).use { it.moveToFirst() }

    fun toggleSaved(anime: AnimeItem): Boolean {
        cacheAnime(listOf(anime))
        return if (isSaved(anime.id)) {
            writableDatabase.delete("saved_library", "anime_id = ?", arrayOf(anime.id.toString()))
            false
        } else {
            writableDatabase.insertWithOnConflict(
                "saved_library",
                null,
                ContentValues().apply {
                    put("anime_id", anime.id)
                    put("added_at", System.currentTimeMillis())
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            true
        }
    }

    fun getSavedAnime(): List<AnimeItem> {
        val out = mutableListOf<AnimeItem>()
        readableDatabase.rawQuery(
            """
            SELECT a.* FROM saved_library s
            JOIN anime a ON a.id = s.anime_id
            ORDER BY s.added_at DESC
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) out += c.toAnimeItem()
        }
        return out
    }

    fun upsertDownload(item: DownloadItem) {
        val values = ContentValues().apply {
            put("anime_id", item.animeId)
            put("episode_number", item.episodeNumber)
            put("anime_title", item.animeTitle)
            put("episode_title", item.episodeTitle)
            put("progress", item.progress)
            put("state", item.state)
            if (item.localPath != null) put("local_path", item.localPath) else putNull("local_path")
            if (item.errorMessage != null) put("error_message", item.errorMessage) else putNull("error_message")
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("downloads", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getDownloads(): List<DownloadItem> {
        val out = mutableListOf<DownloadItem>()
        readableDatabase.rawQuery(
            """
            SELECT anime_id, anime_title, episode_number, episode_title,
                   progress, state, local_path, error_message
            FROM downloads
            ORDER BY updated_at DESC
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out += DownloadItem(
                    animeId = c.getLong(0),
                    animeTitle = c.getString(1),
                    episodeNumber = c.getInt(2),
                    episodeTitle = c.getString(3),
                    progress = c.getFloat(4),
                    state = c.getString(5),
                    localPath = if (c.isNull(6)) null else c.getString(6),
                    errorMessage = if (c.isNull(7)) null else c.getString(7),
                )
            }
        }
        return out
    }

    fun deleteDownload(animeId: Long, episodeNumber: Int) {
        writableDatabase.delete(
            "downloads",
            "anime_id = ? AND episode_number = ?",
            arrayOf(animeId.toString(), episodeNumber.toString()),
        )
    }

    fun clearCache() {
        writableDatabase.delete("watch_history", null, null)
        writableDatabase.delete("saved_library", null, null)
        writableDatabase.delete("anime", null, null)
    }

    private fun android.database.Cursor.toAnimeItem(): AnimeItem {
        val genresRaw = getString(getColumnIndexOrThrow("genres_json"))
        val genres = runCatching {
            val arr = JSONArray(genresRaw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())

        fun nullableInt(col: String): Int? {
            val idx = getColumnIndexOrThrow(col)
            return if (isNull(idx)) null else getInt(idx)
        }

        fun nullableLong(col: String): Long? {
            val idx = getColumnIndexOrThrow(col)
            return if (isNull(idx)) null else getLong(idx)
        }

        return AnimeItem(
            id = getLong(getColumnIndexOrThrow("id")),
            malId = nullableLong("mal_id"),
            title = getString(getColumnIndexOrThrow("title")),
            titleNative = getString(getColumnIndexOrThrow("title_native")),
            description = getString(getColumnIndexOrThrow("description")),
            coverUrl = getString(getColumnIndexOrThrow("cover_url")),
            bannerUrl = getString(getColumnIndexOrThrow("banner_url")),
            seedColorArgb = getLong(getColumnIndexOrThrow("seed_color_argb")),
            episodesTotal = nullableInt("episodes_total"),
            nextAiringEpisode = nullableInt("next_airing_episode"),
            status = getString(getColumnIndexOrThrow("status")),
            format = getString(getColumnIndexOrThrow("format")),
            score = nullableInt("score"),
            seasonYear = nullableInt("season_year"),
            genres = genres,
        )
    }
}
