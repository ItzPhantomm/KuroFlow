package com.kuroflow.anime

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kuroflow.anime.data.AnimeItem
import com.kuroflow.anime.data.AnimeRepository
import com.kuroflow.anime.data.AudioMode
import com.kuroflow.anime.data.CaptionTrack
import com.kuroflow.anime.data.CustomEndpoint
import com.kuroflow.anime.data.DownloadItem
import com.kuroflow.anime.data.EpisodeDownloader
import com.kuroflow.anime.data.EpisodeInfo
import com.kuroflow.anime.data.KuroDatabase
import com.kuroflow.anime.data.KuroPrefs
import com.kuroflow.anime.data.PlaybackRequest
import com.kuroflow.anime.data.RecommendationEngine
import com.kuroflow.anime.data.SkipInterval
import com.kuroflow.anime.data.WatchRecord
import com.kuroflow.anime.ui.components.AppreciationDialog
import com.kuroflow.anime.ui.components.BootOverlay
import com.kuroflow.anime.ui.components.LoadingArrowIndicator
import com.kuroflow.anime.ui.components.UpdateDialog
import com.kuroflow.anime.ui.components.springClickable
import com.kuroflow.anime.ui.screens.DetailScreen
import com.kuroflow.anime.ui.screens.HomeScreen
import com.kuroflow.anime.ui.screens.LibraryScreen
import com.kuroflow.anime.ui.screens.PlayerScreen
import com.kuroflow.anime.ui.screens.RecommendedScreen
import com.kuroflow.anime.ui.screens.SearchScreen
import com.kuroflow.anime.ui.screens.SettingsScreen
import com.kuroflow.anime.ui.theme.KuroFlowTheme
import com.kuroflow.anime.ui.theme.rememberAnimatedThemeBrush
import com.kuroflow.anime.update.AppUpdater
import com.kuroflow.anime.update.ReleaseInfo
import com.kuroflow.anime.update.UpdateDownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Destination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    SEARCH("Search", Icons.Rounded.Search),
    LIBRARY("Library", Icons.Rounded.Bookmark),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            KuroFlowApp()
        }
    }
}

@Composable
private fun KuroFlowApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { KuroPrefs(context.applicationContext) }
    val repository = remember { AnimeRepository(KuroDatabase(context.applicationContext), prefs) }
    val downloader = remember { EpisodeDownloader(context.applicationContext) }

    var showBoot by remember { mutableStateOf(true) }
    var showAppreciation by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(Destination.HOME) }

    // Theme Maker persisted state
    var themeMode by remember { mutableStateOf(prefs.themeMode) }
    var customPrimary by remember { mutableLongStateOf(prefs.customPrimary) }
    var customSecondary by remember { mutableLongStateOf(prefs.customSecondary) }
    var customAccent by remember { mutableLongStateOf(prefs.customAccent) }
    var gradientEnabled by remember { mutableStateOf(prefs.gradientEnabled) }
    var gradientStops by remember { mutableStateOf(prefs.gradientStops) }
    var gradientAngle by remember { mutableFloatStateOf(prefs.gradientAngle) }

    var autoSkip by remember { mutableStateOf(prefs.autoSkip) }
    var autoNext by remember { mutableStateOf(prefs.autoNext) }
    var captionSizeScale by remember { mutableFloatStateOf(prefs.captionSizeScale) }
    var captionStyle by remember { mutableStateOf(prefs.captionStyle) }
    var audioMode by remember { mutableStateOf(prefs.preferredAudio) }
    var preferredProvider by remember { mutableStateOf(prefs.preferredProvider) }
    var customEndpoints by remember { mutableStateOf(prefs.customEndpoints) }
    var providerStatusText by remember { mutableStateOf("") }
    var updateStatusText by remember { mutableStateOf("") }
    var pendingUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }
    var pendingIsNewer by remember { mutableStateOf(false) }
    var updateDownloadState by remember { mutableStateOf(UpdateDownloadState()) }

    var trending by remember { mutableStateOf<List<AnimeItem>>(emptyList()) }
    var discoverItems by remember { mutableStateOf<List<AnimeItem>>(emptyList()) }
    var history by remember { mutableStateOf<List<WatchRecord>>(emptyList()) }
    var saved by remember { mutableStateOf<List<AnimeItem>>(emptyList()) }
    var downloads by remember { mutableStateOf<List<DownloadItem>>(emptyList()) }
    var isHomeLoading by remember { mutableStateOf(true) }

    var searchQuery by remember { mutableStateOf("") }
    var searchFormat by remember { mutableStateOf("ALL") }
    var searchResults by remember { mutableStateOf<List<AnimeItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    var activeDetail by remember { mutableStateOf<AnimeItem?>(null) }
    var showRecommended by remember { mutableStateOf(false) }
    var detailEpisodes by remember { mutableStateOf<List<EpisodeInfo>>(emptyList()) }
    var activePlayback by remember { mutableStateOf<PlaybackRequest?>(null) }
    var miniPlayback by remember { mutableStateOf<PlaybackRequest?>(null) }
    var activeSkips by remember { mutableStateOf<List<SkipInterval>>(emptyList()) }
    var resolvingLabel by remember { mutableStateOf<String?>(null) }
    var resolveFailed by remember { mutableStateOf<Triple<AnimeItem, EpisodeInfo, AudioMode>?>(null) }

    fun reloadLocal() {
        scope.launch(Dispatchers.IO) {
            val h = repository.getWatchHistory()
            val s = repository.getSavedAnime()
            val d = repository.getDownloads()
            withContext(Dispatchers.Main) {
                history = h
                saved = s
                downloads = d
            }
        }
    }

    fun refreshHome() {
        scope.launch {
            isHomeLoading = true
            val cached = withContext(Dispatchers.IO) { repository.getCachedAnime() }
            if (cached.isNotEmpty() && trending.isEmpty()) trending = cached
            val fresh = repository.fetchTrending(24)
            val popular = repository.fetchPopular(20)
            trending = fresh
            discoverItems = popular
            if (searchQuery.isBlank()) searchResults = fresh
            reloadLocal()
            isHomeLoading = false
        }
    }

    fun playDirect(anime: AnimeItem, ep: EpisodeInfo, url: String, captions: List<CaptionTrack>, mode: AudioMode, startMs: Long = 0L) {
        miniPlayback = null
        activeSkips = emptyList()
        activePlayback = PlaybackRequest(
            anime = anime,
            episodeNumber = ep.number,
            episodeTitle = ep.title,
            streamUrl = url,
            audioMode = mode,
            captions = captions,
            startPositionMs = startMs,
            sourceName = "${mode.label} · Direct Stream",
        )
        scope.launch { activeSkips = repository.fetchAniSkip(anime.malId, ep.number) }
    }

    fun resolveAndPlay(anime: AnimeItem, ep: EpisodeInfo, mode: AudioMode = audioMode, startMs: Long = 0L) {
        scope.launch {
            resolvingLabel = "Loading Ep ${ep.number} (${mode.label})"
            val req = repository.resolveStreamMultiProvider(anime, ep, mode, startMs)
            resolvingLabel = null
            if (req != null) {
                miniPlayback = null
                activeSkips = req.skipIntervals
                activePlayback = req
                if (activeSkips.isEmpty()) {
                    activeSkips = repository.fetchAniSkip(anime.malId, ep.number)
                }
                // Warm next episode quietly in the cache
                val nextIdx = detailEpisodes.indexOfFirst { it.number == ep.number } + 1
                if (nextIdx in detailEpisodes.indices) {
                    launch { repository.prefetchNextEpisode(anime, detailEpisodes[nextIdx], mode) }
                }
            } else {
                resolveFailed = Triple(anime, ep, mode)
            }
        }
    }

    val recommendations = remember(trending, discoverItems, history, saved) {
        val combined = (trending + discoverItems).distinctBy { it.id }
        RecommendationEngine.recommend(combined, history, saved, limit = 24)
    }

    fun resumeFromHistory(rec: WatchRecord) {
        scope.launch {
            val match = trending.firstOrNull { it.id == rec.animeId }
                ?: discoverItems.firstOrNull { it.id == rec.animeId }
                ?: saved.firstOrNull { it.id == rec.animeId }
                ?: withContext(Dispatchers.IO) { repository.getAnimeById(rec.animeId) }
            if (match != null) {
                activeDetail = match
                val startPos = if (rec.progress >= 0.9f) 0L else rec.positionMs
                val epNum = if (rec.progress >= 0.9f && (match.episodesTotal == null || rec.episodeNumber < match.episodesTotal)) {
                    rec.episodeNumber + 1
                } else rec.episodeNumber
                resolveAndPlay(
                    match,
                    EpisodeInfo(epNum, "Episode $epNum", match.bannerUrl, "", null),
                    startMs = startPos,
                )
            } else {
                Toast.makeText(context, "Could not load ${rec.title}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshHome()
        AppUpdater.fetchLatestRelease("1.5.1", onlyIfNewer = true).onSuccess { rel ->
            if (rel != null) {
                pendingIsNewer = true
                updateDownloadState = UpdateDownloadState()
                pendingUpdate = rel
            }
        }
    }

    LaunchedEffect(showBoot) {
        if (!showBoot && !prefs.hasSeenAppreciation) {
            delay(450)
            showAppreciation = true
            prefs.hasSeenAppreciation = true
        }
    }

    LaunchedEffect(activeDetail?.id) {
        val target = activeDetail ?: return@LaunchedEffect
        detailEpisodes = emptyList()
        detailEpisodes = repository.fetchEpisodes(target)
    }

    LaunchedEffect(searchQuery, searchFormat) {
        if (searchQuery.isBlank() && searchFormat == "ALL") {
            searchResults = trending
            isSearching = false
            return@LaunchedEffect
        }
        if (searchQuery.isNotBlank()) {
            searchResults = withContext(Dispatchers.IO) { repository.searchLocal(searchQuery) }
        }
        delay(280)
        isSearching = true
        searchResults = repository.searchAnime(searchQuery, searchFormat)
        isSearching = false
    }

    BackHandler(enabled = activePlayback != null || activeDetail != null || showRecommended || showAppreciation) {
        when {
            showAppreciation -> showAppreciation = false
            activePlayback != null -> activePlayback = null
            activeDetail != null -> activeDetail = null
            showRecommended -> showRecommended = false
        }
    }

    val seedOverride = activeDetail?.let { Color(it.seedColorArgb) }

    KuroFlowTheme(
        themeMode = themeMode,
        customPrimary = Color(customPrimary),
        customSecondary = Color(customSecondary),
        customAccent = Color(customAccent),
        gradientEnabled = gradientEnabled,
        gradientStops = gradientStops.map { Color(it) },
        gradientAngle = gradientAngle,
        seedColorOverride = seedOverride,
    ) {
        val animatedNavBrush = rememberAnimatedThemeBrush(widthPx = 320f, heightPx = 100f)

        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    Crossfade(targetState = selectedTab, label = "tab-crossfade", modifier = Modifier.fillMaxSize()) { tab ->
                        when (tab) {
                            Destination.HOME -> HomeScreen(
                                items = trending,
                                discoverItems = discoverItems,
                                recommendations = recommendations,
                                history = history,
                                isLoading = isHomeLoading,
                                onRefresh = ::refreshHome,
                                onSelectAnime = { activeDetail = it },
                                onQuickPlay = { anime, epNum, startMs ->
                                    activeDetail = anime
                                    resolveAndPlay(anime, EpisodeInfo(epNum, "Episode $epNum", anime.bannerUrl, "", null), startMs = startMs)
                                },
                                onOpenHistory = { rec -> resumeFromHistory(rec) },
                                onOpenRecommended = { showRecommended = true },
                            )

                            Destination.SEARCH -> SearchScreen(
                                query = searchQuery,
                                selectedFormat = searchFormat,
                                results = searchResults,
                                isSearching = isSearching,
                                onQueryChange = { searchQuery = it },
                                onFormatChange = { searchFormat = it },
                                onSelectAnime = { activeDetail = it },
                            )

                            Destination.LIBRARY -> LibraryScreen(
                                saved = saved,
                                history = history,
                                downloads = downloads,
                                historyArtworkById = remember(trending, discoverItems, saved) {
                                    (trending + discoverItems + saved).associate { it.id to (it.bannerUrl ?: it.coverUrl) }
                                },
                                onSelectAnime = { activeDetail = it },
                                onResumeHistory = { rec -> resumeFromHistory(rec) },
                                onPlayDownload = { dl ->
                                    val path = dl.localPath ?: return@LibraryScreen
                                    val match = trending.firstOrNull { it.id == dl.animeId }
                                        ?: saved.firstOrNull { it.id == dl.animeId }
                                        ?: AnimeItem(
                                            id = dl.animeId,
                                            malId = null,
                                            title = dl.animeTitle,
                                            titleNative = null,
                                            description = "",
                                            coverUrl = null,
                                            bannerUrl = null,
                                            seedColorArgb = 0xFF284163L,
                                            episodesTotal = null,
                                            nextAiringEpisode = null,
                                            status = "FINISHED",
                                            format = "TV",
                                            score = null,
                                            seasonYear = null,
                                            genres = emptyList(),
                                        )
                                    miniPlayback = null
                                    activeSkips = emptyList()
                                    activePlayback = PlaybackRequest(
                                        anime = match,
                                        episodeNumber = dl.episodeNumber,
                                        episodeTitle = dl.episodeTitle,
                                        streamUrl = path,
                                        audioMode = audioMode,
                                        sourceName = "Offline Download",
                                    )
                                },
                                onRemoveDownload = { dl ->
                                    downloader.deleteLocal(dl.localPath)
                                    scope.launch(Dispatchers.IO) { repository.removeDownload(dl.animeId, dl.episodeNumber) }
                                    downloads = downloads.filterNot { it.animeId == dl.animeId && it.episodeNumber == dl.episodeNumber }
                                },
                            )

                            Destination.SETTINGS -> SettingsScreen(
                                themeMode = themeMode,
                                customPrimary = customPrimary,
                                customSecondary = customSecondary,
                                customAccent = customAccent,
                                gradientEnabled = gradientEnabled,
                                gradientStops = gradientStops,
                                gradientAngle = gradientAngle,
                                autoSkip = autoSkip,
                                autoNext = autoNext,
                                preferredProvider = preferredProvider,
                                customEndpoints = customEndpoints,
                                providerStatusText = providerStatusText,
                                updateStatusText = updateStatusText,
                                onChangeThemeMode = { themeMode = it; prefs.themeMode = it },
                                onChangeCustomPrimary = { customPrimary = it; prefs.customPrimary = it },
                                onChangeCustomSecondary = { customSecondary = it; prefs.customSecondary = it },
                                onChangeCustomAccent = { customAccent = it; prefs.customAccent = it },
                                onChangeGradientEnabled = { gradientEnabled = it; prefs.gradientEnabled = it },
                                onChangeGradientStops = { gradientStops = it; prefs.gradientStops = it },
                                onChangeGradientAngle = { gradientAngle = it; prefs.gradientAngle = it },
                                onToggleAutoSkip = { autoSkip = it; prefs.autoSkip = it },
                                onToggleAutoNext = { autoNext = it; prefs.autoNext = it },
                                onChangePreferredProvider = { preferredProvider = it; prefs.preferredProvider = it },
                                onAddEndpoint = { ep ->
                                    val next = customEndpoints + ep
                                    customEndpoints = next
                                    prefs.customEndpoints = next
                                },
                                onUpdateEndpoint = { updated ->
                                    val next = customEndpoints.map { if (it.id == updated.id) updated else it }
                                    customEndpoints = next
                                    prefs.customEndpoints = next
                                },
                                onDeleteEndpoint = { id ->
                                    val next = customEndpoints.filterNot { it.id == id }
                                    customEndpoints = next
                                    prefs.customEndpoints = next
                                },
                                onPingProvider = {
                                    providerStatusText = "Pinging..."
                                    scope.launch {
                                        val ping = repository.pingProvider()
                                        providerStatusText = if (ping.ok) "Online · ${ping.label} (${ping.latencyMs} ms)"
                                        else "Unreachable · ${ping.label} (${ping.latencyMs} ms)"
                                    }
                                },
                                onCheckUpdate = {
                                    updateStatusText = "Checking GitHub Releases..."
                                    scope.launch {
                                        AppUpdater.fetchLatestRelease("1.5.1", onlyIfNewer = false)
                                            .onSuccess { rel ->
                                                if (rel != null) {
                                                    val newer = AppUpdater.isNewerVersion(rel.versionName, "1.5.1")
                                                    pendingIsNewer = newer
                                                    updateDownloadState = UpdateDownloadState()
                                                    pendingUpdate = rel
                                                    updateStatusText = if (newer) "Update available: ${rel.tagName}" else "Up to date (v1.5.1)"
                                                } else {
                                                    updateStatusText = "Up to date (v1.5.1)"
                                                }
                                            }
                                            .onFailure { err ->
                                                updateStatusText = err.message ?: "Update check failed"
                                            }
                                    }
                                },
                                onClearCache = {
                                    scope.launch(Dispatchers.IO) {
                                        repository.clearCache()
                                        withContext(Dispatchers.Main) {
                                            history = emptyList()
                                            saved = emptyList()
                                        }
                                    }
                                },
                            )
                        }
                    }

                    // Dockable Mini-Player pill (slides above the floating navigation dock)
                    AnimatedVisibility(
                        visible = miniPlayback != null && activePlayback == null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = if (activeDetail == null) 88.dp else 18.dp),
                    ) {
                        miniPlayback?.let { mp ->
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                tonalElevation = 6.dp,
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        activePlayback = mp
                                        miniPlayback = null
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AsyncImage(
                                        model = mp.anime.coverUrl,
                                        contentDescription = mp.anime.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mp.anime.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Ep ${mp.episodeNumber} · Tap to resume",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                        )
                                    }
                                    IconButton(onClick = {
                                        activePlayback = mp
                                        miniPlayback = null
                                    }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume")
                                    }
                                    IconButton(onClick = { miniPlayback = null }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss")
                                    }
                                }
                            }
                        }
                    }

                    // Floating M3 Expressive dock
                    AnimatedVisibility(
                        visible = activeDetail == null && activePlayback == null && !showRecommended,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(32.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 4.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Destination.entries.forEach { dest ->
                                    val active = dest == selectedTab
                                    val pillMod = Modifier
                                        .clip(CircleShape)
                                        .then(
                                            when {
                                                active && animatedNavBrush != null -> Modifier.background(animatedNavBrush)
                                                active -> Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                                                else -> Modifier
                                            }
                                        )
                                        .springClickable(pressedScale = 0.92f) { selectedTab = dest }
                                    Row(
                                        modifier = pillMod.padding(horizontal = if (active) 16.dp else 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        val tint = when {
                                            active && animatedNavBrush != null -> Color.White
                                            active -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Icon(dest.icon, contentDescription = dest.label, tint = tint, modifier = Modifier.size(22.dp))
                                        AnimatedVisibility(visible = active) {
                                            Text(dest.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = tint)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Dedicated Recommended page overlay
                    AnimatedVisibility(
                        visible = showRecommended && activeDetail == null,
                        enter = slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(),
                        exit = slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeOut(),
                    ) {
                        RecommendedScreen(
                            recommendations = recommendations,
                            hasPersonalSignals = history.isNotEmpty() || saved.isNotEmpty(),
                            onSelectAnime = { activeDetail = it },
                            onQuickPlay = { anime ->
                                activeDetail = anime
                                val state = RecommendationEngine.resolveHeroAction(
                                    anime,
                                    history.firstOrNull { it.animeId == anime.id },
                                )
                                resolveAndPlay(
                                    anime,
                                    EpisodeInfo(state.episodeNumber, "Episode ${state.episodeNumber}", anime.bannerUrl, "", null),
                                    startMs = state.startPositionMs,
                                )
                            },
                            onBack = { showRecommended = false },
                        )
                    }

                    // Anime Detail overlay
                    AnimatedContent(
                        targetState = activeDetail,
                        transitionSpec = {
                            (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn())
                                .togetherWith(slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeOut())
                        },
                        label = "detail-overlay",
                    ) { detail ->
                        if (detail != null) {
                            val isSaved = saved.any { it.id == detail.id }
                            val lastEp = history.firstOrNull { it.animeId == detail.id }?.episodeNumber
                            DetailScreen(
                                anime = detail,
                                episodes = detailEpisodes.ifEmpty {
                                    (1..detail.displayEpisodeCount.coerceAtMost(24)).map {
                                        EpisodeInfo(it, "Episode $it", detail.bannerUrl, "", null)
                                    }
                                },
                                audioMode = audioMode,
                                isSaved = isSaved,
                                lastEpisode = lastEp,
                                onBack = { activeDetail = null },
                                onToggleSave = {
                                    scope.launch(Dispatchers.IO) {
                                        repository.toggleSaved(detail)
                                        val s = repository.getSavedAnime()
                                        withContext(Dispatchers.Main) { saved = s }
                                    }
                                },
                                onChangeAudioMode = { mode ->
                                    audioMode = mode
                                    prefs.preferredAudio = mode
                                },
                                onPlayEpisode = { ep -> resolveAndPlay(detail, ep, audioMode) },
                                onPlayDirectUrl = { ep, url, caps -> playDirect(detail, ep, url, caps, audioMode) },
                                onQueueDownload = { ep ->
                                    if (downloads.none { it.animeId == detail.id && it.episodeNumber == ep.number }) {
                                        downloads = downloads + DownloadItem(
                                            animeId = detail.id,
                                            animeTitle = detail.title,
                                            episodeNumber = ep.number,
                                            episodeTitle = ep.title,
                                            progress = 0f,
                                            state = "Resolving",
                                        )
                                        Toast.makeText(context, "Downloading Ep ${ep.number}...", Toast.LENGTH_SHORT).show()
                                        scope.launch {
                                            val req = repository.resolveStreamMultiProvider(detail, ep, audioMode)
                                            if (req == null) {
                                                downloads = downloads.map { d ->
                                                    if (d.animeId == detail.id && d.episodeNumber == ep.number) {
                                                        d.copy(state = "Failed", errorMessage = "No stream found")
                                                    } else d
                                                }
                                                Toast.makeText(context, "Download failed for Ep ${ep.number}", Toast.LENGTH_SHORT).show()
                                                return@launch
                                            }
                                            downloads = downloads.map { d ->
                                                if (d.animeId == detail.id && d.episodeNumber == ep.number) {
                                                    d.copy(state = "Downloading", progress = 0.02f)
                                                } else d
                                            }
                                            var lastReported = 0f
                                            val result = downloader.download(
                                                animeId = detail.id,
                                                episodeNumber = ep.number,
                                                streamUrl = req.streamUrl,
                                                referer = req.referer,
                                                onProgress = { pct ->
                                                    if (pct - lastReported >= 0.03f || pct >= 1f) {
                                                        lastReported = pct
                                                        scope.launch(Dispatchers.Main) {
                                                            downloads = downloads.map { d ->
                                                                if (d.animeId == detail.id && d.episodeNumber == ep.number) {
                                                                    d.copy(state = "Downloading", progress = pct)
                                                                } else d
                                                            }
                                                        }
                                                    }
                                                },
                                            )
                                            result.onSuccess { localPath ->
                                                val done = DownloadItem(
                                                    animeId = detail.id,
                                                    animeTitle = detail.title,
                                                    episodeNumber = ep.number,
                                                    episodeTitle = ep.title,
                                                    progress = 1f,
                                                    state = "Completed",
                                                    localPath = localPath,
                                                )
                                                scope.launch(Dispatchers.IO) { repository.saveDownload(done) }
                                                downloads = downloads.map { d ->
                                                    if (d.animeId == detail.id && d.episodeNumber == ep.number) done else d
                                                }
                                                Toast.makeText(context, "Saved Ep ${ep.number} offline", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                val failed = DownloadItem(
                                                    animeId = detail.id,
                                                    animeTitle = detail.title,
                                                    episodeNumber = ep.number,
                                                    episodeTitle = ep.title,
                                                    progress = 0f,
                                                    state = "Failed",
                                                    errorMessage = err.message?.take(60) ?: "Error",
                                                )
                                                scope.launch(Dispatchers.IO) { repository.saveDownload(failed) }
                                                downloads = downloads.map { d ->
                                                    if (d.animeId == detail.id && d.episodeNumber == ep.number) failed else d
                                                }
                                                Toast.makeText(context, "Download failed: ${err.message?.take(40)}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Resolving stream animated arrow pill
            AnimatedVisibility(
                visible = resolvingLabel != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LoadingArrowIndicator(sizeDp = 24.dp, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(resolvingLabel.orEmpty(), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Full-screen Landscape Media3 Player
            AnimatedVisibility(
                visible = activePlayback != null,
                enter = fadeIn() + slideInVertically { it / 8 },
                exit = fadeOut() + slideOutVertically { it / 8 },
            ) {
                activePlayback?.let { req ->
                    val currentIndex = detailEpisodes.indexOfFirst { it.number == req.episodeNumber }
                    val hasPrev = currentIndex > 0
                    val hasNext = currentIndex >= 0 && currentIndex < detailEpisodes.lastIndex
                    PlayerScreen(
                        request = req,
                        episodes = detailEpisodes,
                        skipIntervals = activeSkips,
                        autoSkip = autoSkip,
                        autoNext = autoNext,
                        captionSizeScale = captionSizeScale,
                        captionStyle = captionStyle,
                        hasPrevEpisode = hasPrev,
                        hasNextEpisode = hasNext,
                        onPrevEpisode = {
                            if (hasPrev) resolveAndPlay(req.anime, detailEpisodes[currentIndex - 1], req.audioMode)
                        },
                        onNextEpisode = {
                            if (hasNext) resolveAndPlay(req.anime, detailEpisodes[currentIndex + 1], req.audioMode)
                        },
                        onSelectEpisode = { ep -> resolveAndPlay(req.anime, ep, req.audioMode) },
                        onSwitchAudioMode = { nextMode ->
                            audioMode = nextMode
                            prefs.preferredAudio = nextMode
                            val ep = detailEpisodes.firstOrNull { it.number == req.episodeNumber }
                                ?: EpisodeInfo(req.episodeNumber, req.episodeTitle, req.anime.bannerUrl, "", null)
                            resolveAndPlay(req.anime, ep, nextMode)
                        },
                        onToggleAutoSkip = { autoSkip = it; prefs.autoSkip = it },
                        onToggleAutoNext = { autoNext = it; prefs.autoNext = it },
                        onChangeCaptionSize = { captionSizeScale = it; prefs.captionSizeScale = it },
                        onChangeCaptionStyle = { captionStyle = it; prefs.captionStyle = it },
                        onMinimize = { posMs, durMs ->
                            scope.launch(Dispatchers.IO) {
                                repository.saveWatchProgress(req.anime, req.episodeNumber, posMs, durMs)
                                val h = repository.getWatchHistory()
                                withContext(Dispatchers.Main) { history = h }
                            }
                            miniPlayback = req.copy(startPositionMs = posMs)
                            activePlayback = null
                        },
                        onProgressSave = { posMs, durMs ->
                            scope.launch(Dispatchers.IO) {
                                repository.saveWatchProgress(req.anime, req.episodeNumber, posMs, durMs)
                                val h = repository.getWatchHistory()
                                withContext(Dispatchers.Main) { history = h }
                            }
                        },
                        onBack = { activePlayback = null },
                    )
                }
            }

            // Resolve failure retry dialog (honest audio availability messaging)
            resolveFailed?.let { (anime, ep, mode) ->
                val otherMode = if (mode == AudioMode.SUB) AudioMode.DUB else AudioMode.SUB
                AlertDialog(
                    onDismissRequest = { resolveFailed = null },
                    title = {
                        Text(
                            when (mode) {
                                AudioMode.DUB -> "English Dub unavailable"
                                AudioMode.HINDI -> "Hindi Dub unavailable"
                                AudioMode.SUB -> "Stream unavailable"
                            }
                        )
                    },
                    text = {
                        Text(
                            when (mode) {
                                AudioMode.DUB -> "English Dub isn't available yet for ${anime.title} Ep ${ep.number}. Switch to Sub (with English captions) or retry."
                                AudioMode.HINDI -> "Hindi Dub isn't available yet for ${anime.title} Ep ${ep.number} on current sources. Switch to Sub or add a Hindi custom endpoint in Settings."
                                AudioMode.SUB -> "Could not resolve ${anime.title} Ep ${ep.number} across configured sources right now. Try ${otherMode.label} or retry."
                            }
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            resolveFailed = null
                            resolveAndPlay(anime, ep, otherMode)
                        }) { Text("Try ${otherMode.label}") }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            resolveFailed = null
                            resolveAndPlay(anime, ep, mode)
                        }) { Text("Retry") }
                    },
                )
            }

            // LazyFlow 1:1 Update & Changelog Viewer Dialog with in-app APK install
            pendingUpdate?.let { rel ->
                UpdateDialog(
                    currentVersion = "1.5.1",
                    release = rel,
                    isUpdateAvailable = pendingIsNewer,
                    downloadState = updateDownloadState,
                    onUpdateNow = {
                        scope.launch {
                            AppUpdater.downloadAndInstallApk(context.applicationContext, rel) { state ->
                                updateDownloadState = state
                            }
                        }
                    },
                    onViewOnGitHub = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(rel.htmlUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onDismiss = {
                        if (!updateDownloadState.downloading) {
                            pendingUpdate = null
                            updateDownloadState = UpdateDownloadState()
                        }
                    },
                )
            }

            // LazyFlow-style Appreciation Popup
            if (showAppreciation) {
                AppreciationDialog(
                    onStarRepo = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ItzPhantomm/KuroFlow"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                        showAppreciation = false
                    },
                    onShare = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Check out KuroFlow — free, open-source Material 3 Expressive anime streaming app powered by Rust!\nhttps://github.com/ItzPhantomm/KuroFlow/releases/latest",
                            )
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share KuroFlow")) }
                        showAppreciation = false
                    },
                    onDismiss = { showAppreciation = false },
                )
            }

            // Stream Aperture startup bootup animation
            if (showBoot) {
                BootOverlay(onFinished = { showBoot = false })
            }
        }
    }
}
