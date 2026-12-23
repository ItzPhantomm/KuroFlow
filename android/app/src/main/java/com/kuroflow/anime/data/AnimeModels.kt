package com.kuroflow.anime.data

import androidx.compose.runtime.Immutable

enum class AudioMode(val key: String, val label: String) {
    SUB("sub", "Sub"),
    DUB("dub", "English Dub"),
    HINDI("hindi", "Hindi Dub"),
}

@Immutable
data class AnimeItem(
    val id: Long,
    val malId: Long?,
    val title: String,
    val titleNative: String?,
    val description: String,
    val coverUrl: String?,
    val bannerUrl: String?,
    val seedColorArgb: Long,
    val episodesTotal: Int?,
    val nextAiringEpisode: Int?,
    val status: String,
    val format: String,
    val score: Int?,
    val seasonYear: Int?,
    val genres: List<String>,
) {
    val displayEpisodeCount: Int
        get() = episodesTotal ?: (nextAiringEpisode?.minus(1)?.coerceAtLeast(1)) ?: 12

    val statusLabel: String
        get() = when (status) {
            "RELEASING" -> "Airing"
            "FINISHED" -> "Finished"
            "NOT_YET_RELEASED" -> "Upcoming"
            else -> status.lowercase().replaceFirstChar { it.uppercase() }
        }
}

@Immutable
data class EpisodeInfo(
    val number: Int,
    val title: String,
    val thumbnailUrl: String?,
    val overview: String,
    val airDate: String?,
    val isFiller: Boolean = false,
)

@Immutable
data class CaptionTrack(
    val label: String,
    val url: String,
    val language: String = "en",
    val mimeType: String = "text/vtt",
    val isDefault: Boolean = false,
)

@Immutable
data class SkipInterval(
    val kind: String,
    val startSec: Double,
    val endSec: Double,
) {
    fun contains(positionSec: Double): Boolean = positionSec >= startSec && positionSec < endSec

    val pillLabel: String
        get() = when (kind) {
            "Opening" -> "Skip Opening"
            "Ending" -> "Skip Ending"
            else -> "Skip Recap"
        }
}

@Immutable
data class WatchRecord(
    val animeId: Long,
    val title: String,
    val coverUrl: String?,
    val episodeNumber: Int,
    val positionMs: Long,
    val durationMs: Long,
    val watchedAt: Long,
    val seedColorArgb: Long,
) {
    val progress: Float
        get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

@Immutable
data class DownloadItem(
    val animeId: Long,
    val animeTitle: String,
    val episodeNumber: Int,
    val episodeTitle: String,
    val progress: Float,
    val state: String, // "Resolving" | "Downloading" | "Completed" | "Failed"
    val localPath: String? = null,
    val errorMessage: String? = null,
)

@Immutable
data class CustomEndpoint(
    val id: String,
    val name: String,
    val baseUrl: String,
    val type: String = "jinx", // "jinx" | "hianime" | "consumet"
    val enabled: Boolean = true,
)

@Immutable
data class PlaybackRequest(
    val anime: AnimeItem,
    val episodeNumber: Int,
    val episodeTitle: String,
    val streamUrl: String,
    val audioMode: AudioMode = AudioMode.SUB,
    val captions: List<CaptionTrack> = emptyList(),
    val skipIntervals: List<SkipInterval> = emptyList(),
    val startPositionMs: Long = 0L,
    val sourceName: String = "Direct Stream",
    val referer: String? = null,
)
