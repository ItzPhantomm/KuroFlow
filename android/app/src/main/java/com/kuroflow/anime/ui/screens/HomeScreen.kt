package com.kuroflow.anime.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kuroflow.anime.R
import com.kuroflow.anime.data.AnimeItem
import com.kuroflow.anime.data.HeroWatchState
import com.kuroflow.anime.data.RecommendationEngine
import com.kuroflow.anime.data.RecommendedAnime
import com.kuroflow.anime.data.WatchRecord
import com.kuroflow.anime.ui.components.ShimmerBox
import com.kuroflow.anime.ui.components.StaggeredEntrance
import com.kuroflow.anime.ui.components.rememberReducedMotion
import com.kuroflow.anime.ui.components.springClickable
import com.kuroflow.anime.ui.components.springPress
import kotlin.math.absoluteValue

@Composable
fun HomeScreen(
    items: List<AnimeItem>,
    discoverItems: List<AnimeItem>,
    recommendations: List<RecommendedAnime>,
    history: List<WatchRecord>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onSelectAnime: (AnimeItem) -> Unit,
    onQuickPlay: (AnimeItem, Int, Long) -> Unit,
    onOpenHistory: (WatchRecord) -> Unit,
    onOpenRecommended: () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val pagerScope = rememberCoroutineScope()
    val recRowState = rememberLazyListState()
    val historyById = remember(history) { history.associateBy { it.animeId } }
    val catalogById = remember(items, discoverItems) { (items + discoverItems).associateBy { it.id } }
    val heroItems = remember(recommendations, items) {
        if (recommendations.isNotEmpty()) recommendations.take(5)
        else items.take(5).map { RecommendedAnime(it, it.score ?: 80, "Featured") }
    }
    val railRecs = remember(recommendations, heroItems) {
        val heroIds = heroItems.map { it.anime.id }.toSet()
        val fresh = recommendations.filterNot { it.anime.id in heroIds }
        (if (fresh.size >= 4) fresh else recommendations).take(10)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 10.dp, bottom = 136.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // Refined Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_kuroflow_mark),
                        contentDescription = "KuroFlow",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = "KuroFlow",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val recSrc = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onOpenRecommended,
                        interactionSource = recSrc,
                        modifier = Modifier
                            .size(48.dp)
                            .springPress(recSrc, 0.9f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Recommended",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    val refreshSrc = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onRefresh,
                        interactionSource = refreshSrc,
                        modifier = Modifier
                            .size(48.dp)
                            .springPress(refreshSrc, 0.9f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // Loading skeletons (immersive post-boot transition with Stream Aperture loader)
        if (isLoading && items.isEmpty()) {
            item(key = "loading-status") {
                StaggeredEntrance(index = 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        com.kuroflow.anime.ui.components.LoadingArrowIndicator(
                            sizeDp = 18.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Curating your anime feed…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item(key = "skeleton-hero") {
                StaggeredEntrance(index = 1) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(292.dp)
                            .padding(horizontal = 20.dp),
                        cornerRadius = 28.dp,
                    )
                }
            }
            item(key = "skeleton-row-title") {
                StaggeredEntrance(index = 2) {
                    ShimmerBox(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .width(156.dp)
                            .height(20.dp),
                        cornerRadius = 8.dp,
                    )
                }
            }
            item(key = "skeleton-row") {
                StaggeredEntrance(index = 3) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(3) {
                            ShimmerBox(
                                modifier = Modifier
                                    .width(142.dp)
                                    .height(206.dp),
                                cornerRadius = 20.dp,
                            )
                        }
                    }
                }
            }
            item(key = "skeleton-list") {
                StaggeredEntrance(index = 4) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(2) {
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp),
                                cornerRadius = 20.dp,
                            )
                        }
                    }
                }
            }
        } else {
            // 1. Compact Hero / Featured Recommendation Carousel
            if (heroItems.isNotEmpty()) {
                item(key = "hero-carousel") {
                    StaggeredEntrance(index = 0) {
                        val pagerState = rememberPagerState(pageCount = { heroItems.size })
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalPager(
                                state = pagerState,
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                pageSpacing = 12.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) { page ->
                                val rec = heroItems[page]
                                val watchState = RecommendationEngine.resolveHeroAction(
                                    anime = rec.anime,
                                    historyRecord = historyById[rec.anime.id],
                                )
                                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                                val scale = if (reducedMotion) 1f else 1f - (pageOffset.coerceIn(0f, 1f) * 0.04f)
                                val alpha = if (reducedMotion) 1f else 1f - (pageOffset.coerceIn(0f, 1f) * 0.14f)
                                HeroCarouselCard(
                                    rec = rec,
                                    watchState = watchState,
                                    onWatch = {
                                        onQuickPlay(rec.anime, watchState.episodeNumber, watchState.startPositionMs)
                                    },
                                    onOpenDetail = { onSelectAnime(rec.anime) },
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        this.alpha = alpha
                                    },
                                )
                            }

                            // Subtle animated page indicators
                            if (heroItems.size > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    repeat(heroItems.size) { index ->
                                        val selected = pagerState.currentPage == index
                                        val width by animateDpAsState(
                                            targetValue = if (selected) 20.dp else 6.dp,
                                            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220, easing = FastOutSlowInEasing),
                                            label = "hero-dot-width",
                                        )
                                        Box(
                                            modifier = Modifier
                                                .height(6.dp)
                                                .width(width)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                                )
                                                .clickable {
                                                    pagerScope.launch { pagerState.animateScrollToPage(index) }
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Continue Watching (landscape 16:9 consistent cards)
            if (history.isNotEmpty()) {
                item(key = "continue-watching") {
                    StaggeredEntrance(index = 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader("Continue watching")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(history, key = { _, r -> r.animeId }) { idx, record ->
                                    val artUrl = catalogById[record.animeId]?.bannerUrl ?: record.coverUrl
                                    StaggeredEntrance(index = idx) {
                                        ContinueCard(
                                            record = record,
                                            artworkUrl = artUrl,
                                            onClick = { onOpenHistory(record) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Personalized Recommended Rail (distinct items when possible)
            if (railRecs.isNotEmpty()) {
                item(key = "recommended-rail") {
                    StaggeredEntrance(index = 2) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = if (history.isNotEmpty()) "Recommended for you" else "Picked for you",
                                actionLabel = "See all",
                                onAction = onOpenRecommended,
                            )
                            LazyRow(
                                state = recRowState,
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                itemsIndexed(railRecs, key = { _, r -> "home-rec-${r.anime.id}" }) { idx, rec ->
                                    // Smooth 3D center-highlight as the user scrolls
                                    val focusFraction by remember(recRowState, idx, reducedMotion) {
                                        derivedStateOf {
                                            if (reducedMotion) 0f
                                            else {
                                                val info = recRowState.layoutInfo
                                                val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == idx }
                                                    ?: return@derivedStateOf 0f
                                                val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                                                val itemCenter = itemInfo.offset + (itemInfo.size / 2f)
                                                val dist = (viewportCenter - itemCenter).absoluteValue
                                                val maxDist = (itemInfo.size * 1.15f).coerceAtLeast(1f)
                                                (1f - (dist / maxDist)).coerceIn(0f, 1f)
                                            }
                                        }
                                    }
                                    StaggeredEntrance(index = idx) {
                                        RecommendedMiniCard(
                                            rec = rec,
                                            focusFraction = focusFraction,
                                            onClick = { onSelectAnime(rec.anime) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Trending Now (standardized poster dimensions + clean rank badges)
            if (items.isNotEmpty()) {
                item(key = "trending-rail") {
                    StaggeredEntrance(index = 3) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader("Trending now")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(items.take(12), key = { _, a -> "trend-${a.id}" }) { idx, anime ->
                                    StaggeredEntrance(index = idx) {
                                        PosterCard(
                                            anime = anime,
                                            rank = idx + 1,
                                            onClick = { onSelectAnime(anime) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Discover This Season (distinct popular/airing feed)
            val trendingIds = items.take(12).map { it.id }.toSet()
            val moreItems = discoverItems.filterNot { it.id in trendingIds }.ifEmpty { items.drop(12).ifEmpty { items.take(6) } }
            if (moreItems.isNotEmpty()) {
                item(key = "popular-header") {
                    StaggeredEntrance(index = 4) {
                        SectionHeader("Discover this season")
                    }
                }
                itemsIndexed(moreItems, key = { _, a -> "pop-${a.id}" }) { idx, anime ->
                    StaggeredEntrance(index = idx) {
                        AnimeListRow(
                            anime = anime,
                            onClick = { onSelectAnime(anime) },
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCarouselCard(
    rec: RecommendedAnime,
    watchState: HeroWatchState,
    onWatch: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val anime = rec.anime
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(292.dp) // Compact cinematic (~19% shorter than 360dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .springClickable(pressedScale = 0.98f, onClick = onOpenDetail),
    ) {
        AsyncImage(
            model = anime.bannerUrl ?: anime.coverUrl,
            contentDescription = anime.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Improved multi-stop scrim for crisp typography readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.22f),
                        0.38f to Color.Black.copy(alpha = 0.14f),
                        0.72f to Color.Black.copy(alpha = 0.68f),
                        1f to Color.Black.copy(alpha = 0.93f),
                    )
                ),
        )

        // Subtle match/status pill top-left
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
            ) {
                Text(
                    text = "${rec.matchScore}% match",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.54f),
            ) {
                Text(
                    text = anime.statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }

        // Bottom content block
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                anime.score?.let { score ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Rounded.Star, null, tint = Color(0xFFFFD166), modifier = Modifier.size(13.dp))
                        Text(
                            text = "$score%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                val meta = listOfNotNull(
                    anime.format,
                    anime.seasonYear?.toString(),
                    anime.genres.take(2).joinToString(" · ").takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Text(
                text = anime.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // Optional thin progress indicator when user is mid-episode
            watchState.progressFraction?.let { progress ->
                LinearProgressIndicator(
                    progress = { progress },
                    strokeCap = StrokeCap.Round,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(3.dp),
                )
            }

            Spacer(Modifier.height(2.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val watchSrc = remember { MutableInteractionSource() }
                Button(
                    onClick = onWatch,
                    interactionSource = watchSrc,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF111111),
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.springPress(watchSrc, 0.94f),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(watchState.ctaLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
                val note = watchState.statusNote ?: rec.reason
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ContinueCard(
    record: WatchRecord,
    artworkUrl: String?,
    onClick: () -> Unit,
) {
    val pct = (record.progress * 100f).toInt().coerceIn(0, 100)
    val remainingMin = if (record.durationMs > record.positionMs && record.durationMs > 0L) {
        ((record.durationMs - record.positionMs) / 60_000L).toInt().coerceAtLeast(1)
    } else null
    val statusText = when {
        pct >= 90 -> "Episode finished"
        remainingMin != null -> "$remainingMin min left · $pct%"
        else -> "$pct% watched"
    }

    Surface(
        modifier = Modifier
            .width(244.dp)
            .springClickable(pressedScale = 0.96f, onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = record.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.16f),
                                0.5f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.80f),
                            )
                        ),
                )
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = "Ep ${record.episodeNumber}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = "Resume",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { record.progress.coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
            )
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun RecommendedMiniCard(
    rec: RecommendedAnime,
    focusFraction: Float = 0f,
    onClick: () -> Unit,
) {
    val anime = rec.anime
    val scale = 1f + (focusFraction * 0.075f)
    val liftY = -(focusFraction * 6f)
    val alpha = 0.84f + (focusFraction * 0.16f)
    Column(
        modifier = Modifier
            .width(148.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftY
                this.alpha = alpha
            }
            .springClickable(pressedScale = 0.96f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = (2f + focusFraction * 10f).dp,
            border = if (focusFraction > 0.45f) {
                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = focusFraction * 0.7f))
            } else null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = anime.coverUrl,
                    contentDescription = anime.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = "${rec.matchScore}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = anime.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (focusFraction > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = rec.reason,
                style = MaterialTheme.typography.labelSmall,
                color = if (focusFraction > 0.5f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PosterCard(
    anime: AnimeItem,
    rank: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(142.dp)
            .springClickable(pressedScale = 0.97f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = anime.coverUrl,
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            rank?.let { r ->
                Surface(
                    shape = RoundedCornerShape(bottomEnd = 12.dp),
                    color = Color.Black.copy(alpha = 0.74f),
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    Text(
                        text = "#$r",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            anime.score?.let { score ->
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.64f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(Icons.Rounded.Star, null, tint = Color(0xFFFFD166), modifier = Modifier.size(10.dp))
                        Text(
                            text = "$score",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }
        Text(
            text = anime.title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AnimeListRow(
    anime: AnimeItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .springClickable(pressedScale = 0.98f, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = anime.coverUrl,
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(64.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = anime.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        anime.format,
                        anime.seasonYear?.toString(),
                        anime.episodesTotal?.let { "$it ep" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = anime.genres.take(3).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
