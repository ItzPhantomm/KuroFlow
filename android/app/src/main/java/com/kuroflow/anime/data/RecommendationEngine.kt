package com.kuroflow.anime.data

import androidx.compose.runtime.Immutable

@Immutable
data class RecommendedAnime(
    val anime: AnimeItem,
    val matchScore: Int, // 0..99 display score
    val reason: String,
)

/**
 * On-device personalized recommendation engine for KuroFlow.
 * Ranks candidate anime from watch history, saved bookmarks, genre affinity,
 * format/year preference, and AniList popularity/score — while filtering out
 * already completed titles and providing strong cold-start diversity.
 */
object RecommendationEngine {

    fun isCompleted(anime: AnimeItem, historyMap: Map<Long, WatchRecord>): Boolean {
        val rec = historyMap[anime.id] ?: return false
        val total = anime.episodesTotal ?: return false
        return rec.episodeNumber >= total && rec.progress >= 0.85f
    }

    fun resolveHeroAction(
        anime: AnimeItem,
        historyRecord: WatchRecord?,
    ): HeroWatchState {
        if (historyRecord == null) {
            return HeroWatchState(
                episodeNumber = 1,
                startPositionMs = 0L,
                ctaLabel = "Watch Ep 1",
                progressFraction = null,
                statusNote = null,
            )
        }
        val pct = (historyRecord.progress * 100f).toInt().coerceIn(0, 100)
        val total = anime.episodesTotal
        return when {
            historyRecord.progress in 0.03f..0.87f -> HeroWatchState(
                episodeNumber = historyRecord.episodeNumber,
                startPositionMs = historyRecord.positionMs,
                ctaLabel = "Resume Ep ${historyRecord.episodeNumber}",
                progressFraction = historyRecord.progress.coerceIn(0f, 1f),
                statusNote = "$pct% watched",
            )
            historyRecord.progress > 0.87f && (total == null || historyRecord.episodeNumber < total) -> {
                val nextEp = historyRecord.episodeNumber + 1
                HeroWatchState(
                    episodeNumber = nextEp,
                    startPositionMs = 0L,
                    ctaLabel = "Watch Ep $nextEp",
                    progressFraction = null,
                    statusNote = "Ep ${historyRecord.episodeNumber} done",
                )
            }
            else -> HeroWatchState(
                episodeNumber = 1,
                startPositionMs = 0L,
                ctaLabel = "Rewatch Ep 1",
                progressFraction = null,
                statusNote = "Completed",
            )
        }
    }

    fun recommend(
        catalog: List<AnimeItem>,
        history: List<WatchRecord>,
        saved: List<AnimeItem>,
        limit: Int = 20,
    ): List<RecommendedAnime> {
        if (catalog.isEmpty()) return emptyList()

        val catalogById = catalog.associateBy { it.id }
        val savedIds = saved.map { it.id }.toSet()
        val historyMap = history.associateBy { it.animeId }
        val hasPersonalSignals = history.isNotEmpty() || saved.isNotEmpty()

        // Build genre, format, and year affinity maps from history + saved library
        val genreWeight = mutableMapOf<String, Float>()
        val formatWeight = mutableMapOf<String, Float>()
        val genreSourceTitle = mutableMapOf<String, String>()
        var yearWeightedSum = 0f
        var yearWeightTotal = 0f

        history.forEachIndexed { idx, rec ->
            val anime = catalogById[rec.animeId] ?: saved.firstOrNull { it.id == rec.animeId } ?: return@forEachIndexed
            val recencyFactor = 1f / (1f + idx * 0.2f)
            val engagement = 0.6f + rec.progress.coerceIn(0f, 1f) * 0.8f
            val w = recencyFactor * engagement
            anime.genres.forEach { g ->
                genreWeight[g] = (genreWeight[g] ?: 0f) + w
                if (g !in genreSourceTitle) genreSourceTitle[g] = anime.title
            }
            formatWeight[anime.format] = (formatWeight[anime.format] ?: 0f) + w * 0.5f
            anime.seasonYear?.let { y ->
                yearWeightedSum += y * w
                yearWeightTotal += w
            }
        }

        saved.forEach { anime ->
            val w = 1.15f
            anime.genres.forEach { g ->
                genreWeight[g] = (genreWeight[g] ?: 0f) + w
                if (g !in genreSourceTitle) genreSourceTitle[g] = anime.title
            }
            formatWeight[anime.format] = (formatWeight[anime.format] ?: 0f) + 0.4f
            anime.seasonYear?.let { y ->
                yearWeightedSum += y * w
                yearWeightTotal += w
            }
        }

        val maxGenreW = genreWeight.values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val avgPreferredYear = if (yearWeightTotal > 0f) yearWeightedSum / yearWeightTotal else null

        val candidates = catalog.filterNot { isCompleted(it, historyMap) }
        val pool = if (candidates.size >= 4) candidates else catalog

        val scored = pool.mapIndexed { trendingIndex, anime ->
            val qualityScore = ((anime.score ?: 72).coerceIn(40, 99)) / 100f
            val popularityScore = (1f - (trendingIndex.toFloat() / pool.size.coerceAtLeast(1))).coerceIn(0f, 1f)

            if (!hasPersonalSignals) {
                val base = (qualityScore * 0.65f + popularityScore * 0.35f)
                val displayPct = (74 + (base * 24f).toInt()).coerceIn(70, 98)
                val reason = when {
                    trendingIndex == 0 -> "Top trending"
                    (anime.score ?: 0) >= 85 -> "Critically acclaimed"
                    anime.status == "RELEASING" -> "Airing now"
                    else -> "Popular pick"
                }
                Triple(anime, base, RecommendedAnime(anime, displayPct, reason))
            } else {
                val matchedGenres = anime.genres
                    .mapNotNull { g -> genreWeight[g]?.let { g to it } }
                    .sortedByDescending { it.second }
                val genreAff = if (anime.genres.isEmpty()) 0f
                else matchedGenres.take(3).sumOf { it.second.toDouble() }.toFloat() / (maxGenreW * 2.2f)

                val fmtAff = ((formatWeight[anime.format] ?: 0f) / 3f).coerceIn(0f, 0.25f)
                val yearAff = if (avgPreferredYear != null && anime.seasonYear != null) {
                    val diff = kotlin.math.abs(anime.seasonYear - avgPreferredYear)
                    (1f - (diff / 12f)).coerceIn(0f, 1f) * 0.12f
                } else 0f

                val savedBoost = if (anime.id in savedIds) 0.18f else 0f
                val inProgressBoost = if (historyMap[anime.id] != null && !isCompleted(anime, historyMap)) 0.1f else 0f
                val completedPenalty = if (isCompleted(anime, historyMap)) -0.45f else 0f

                val total = (genreAff * 0.50f + qualityScore * 0.28f + popularityScore * 0.12f + fmtAff + yearAff + savedBoost + inProgressBoost + completedPenalty)
                val displayPct = (68 + (total.coerceIn(0f, 1f) * 30f).toInt()).coerceIn(65, 99)

                val topGenre = matchedGenres.firstOrNull()?.first
                val sourceTitle = topGenre?.let { genreSourceTitle[it] }
                val reason = when {
                    isCompleted(anime, historyMap) -> "Rewatch favorite"
                    historyMap[anime.id] != null -> "Continue your journey"
                    anime.id in savedIds -> "In your saved list"
                    topGenre != null && sourceTitle != null && sourceTitle != anime.title ->
                        "Matches $topGenre · ${sourceTitle.take(18)}"
                    topGenre != null -> "Matches $topGenre"
                    (anime.score ?: 0) >= 85 -> "Highly rated"
                    else -> "Recommended pick"
                }
                Triple(anime, total, RecommendedAnime(anime, displayPct, reason))
            }
        }.sortedByDescending { it.second }

        // Ensure hero diversity for cold-start users (avoid repeating identical primary genre back-to-back)
        if (!hasPersonalSignals && scored.size > 3) {
            val diversified = mutableListOf<RecommendedAnime>()
            val remaining = scored.map { it.third }.toMutableList()
            val seenPrimaryGenres = mutableSetOf<String>()
            while (diversified.size < minOf(5, remaining.size) && remaining.isNotEmpty()) {
                val pickIdx = remaining.indexOfFirst { r ->
                    val g = r.anime.genres.firstOrNull() ?: ""
                    g !in seenPrimaryGenres
                }.takeIf { it >= 0 } ?: 0
                val picked = remaining.removeAt(pickIdx)
                picked.anime.genres.firstOrNull()?.let { seenPrimaryGenres += it }
                diversified += picked
            }
            diversified.addAll(remaining)
            return diversified.take(limit)
        }

        return scored.map { it.third }.take(limit)
    }

    fun topGenres(recommendations: List<RecommendedAnime>, limit: Int = 8): List<String> {
        val counts = mutableMapOf<String, Int>()
        recommendations.forEach { r ->
            r.anime.genres.forEach { g -> counts[g] = (counts[g] ?: 0) + 1 }
        }
        return counts.entries.sortedByDescending { it.value }.take(limit).map { it.key }
    }
}

@Immutable
data class HeroWatchState(
    val episodeNumber: Int,
    val startPositionMs: Long,
    val ctaLabel: String,
    val progressFraction: Float?,
    val statusNote: String?,
)
