package com.kuroflow.anime.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kuroflow.anime.core.NativeCore
import com.kuroflow.anime.data.AnimeItem
import com.kuroflow.anime.data.CustomEndpoint
import com.kuroflow.anime.data.DownloadItem
import com.kuroflow.anime.data.WatchRecord
import com.kuroflow.anime.ui.components.StaggeredEntrance
import com.kuroflow.anime.ui.components.ThemeMakerPanel
import com.kuroflow.anime.ui.components.springClickable
import java.util.UUID

@Composable
fun LibraryScreen(
    saved: List<AnimeItem>,
    history: List<WatchRecord>,
    downloads: List<DownloadItem>,
    historyArtworkById: Map<Long, String?> = emptyMap(),
    onSelectAnime: (AnimeItem) -> Unit,
    onResumeHistory: (WatchRecord) -> Unit,
    onPlayDownload: (DownloadItem) -> Unit,
    onRemoveDownload: (DownloadItem) -> Unit,
) {
    var filter by remember { mutableStateOf("history") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 12.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Library", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "history" to "History (${history.size})",
                    "saved" to "Saved (${saved.size})",
                    "downloads" to "Downloads (${downloads.size})",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = { Text(label) },
                        shape = RoundedCornerShape(99.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        AnimatedContent(
            targetState = filter,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "library-tab",
            modifier = Modifier.fillMaxSize(),
        ) { activeTab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 136.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeTab) {
                    "downloads" -> {
                        if (downloads.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Tap the download icon next to any episode to save it for offline viewing.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp),
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(downloads, key = { _, d -> "dl-${d.animeId}-${d.episodeNumber}" }) { idx, dl ->
                                val isCompleted = dl.state == "Completed" && !dl.localPath.isNullOrBlank()
                                val isFailed = dl.state == "Failed"
                                StaggeredEntrance(index = idx) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (isCompleted) Modifier.springClickable(pressedScale = 0.97f) { onPlayDownload(dl) } else Modifier),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            dl.animeTitle,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                        Surface(
                                                            shape = RoundedCornerShape(99.dp),
                                                            color = when {
                                                                isCompleted -> MaterialTheme.colorScheme.primaryContainer
                                                                isFailed -> MaterialTheme.colorScheme.errorContainer
                                                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                                            },
                                                        ) {
                                                            Text(
                                                                text = when {
                                                                    isCompleted -> "READY"
                                                                    isFailed -> "FAILED"
                                                                    dl.state == "Downloading" -> "${(dl.progress * 100).toInt()}%"
                                                                    else -> dl.state.uppercase()
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = when {
                                                                    isCompleted -> MaterialTheme.colorScheme.onPrimaryContainer
                                                                    isFailed -> MaterialTheme.colorScheme.onErrorContainer
                                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                                },
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = when {
                                                            isCompleted -> "Ep ${dl.episodeNumber} · ${dl.episodeTitle}"
                                                            isFailed -> "Ep ${dl.episodeNumber}${dl.errorMessage?.let { " · $it" } ?: ""}"
                                                            else -> "Ep ${dl.episodeNumber} · ${dl.episodeTitle}"
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (isCompleted) {
                                                        IconButton(onClick = { onPlayDownload(dl) }) {
                                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play offline", tint = MaterialTheme.colorScheme.primary)
                                                        }
                                                    }
                                                    IconButton(onClick = { onRemoveDownload(dl) }) {
                                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove download")
                                                    }
                                                }
                                            }
                                            if (!isCompleted && !isFailed) {
                                                if (dl.state == "Resolving") {
                                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                                } else {
                                                    LinearProgressIndicator(progress = { dl.progress }, modifier = Modifier.fillMaxWidth())
                                                }
                                            } else if (isCompleted) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Icon(Icons.Rounded.OfflinePin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                                    Text("Tap to play offline", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "saved" -> {
                        if (saved.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Bookmark any anime from its Detail screen to keep it here offline.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp),
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(saved, key = { _, a -> "saved-${a.id}" }) { idx, anime ->
                                StaggeredEntrance(index = idx) {
                                    AnimeListRow(anime = anime, onClick = { onSelectAnime(anime) })
                                }
                            }
                        }
                    }

                    else -> {
                        if (history.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Episodes you play appear here automatically with thumbnails and progress.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp),
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(history, key = { _, r -> "hist-${r.animeId}" }) { idx, r ->
                                val pct = (r.progress * 100f).toInt().coerceIn(0, 100)
                                val remainingMin = if (r.durationMs > r.positionMs && r.durationMs > 0L) {
                                    ((r.durationMs - r.positionMs) / 60_000L).toInt().coerceAtLeast(1)
                                } else null
                                val art = historyArtworkById[r.animeId] ?: r.coverUrl
                                StaggeredEntrance(index = idx) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .springClickable(pressedScale = 0.97f) { onResumeHistory(r) },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(112.dp)
                                                    .height(64.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                            ) {
                                                AsyncImage(
                                                    model = art,
                                                    contentDescription = r.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                0.3f to Color.Transparent,
                                                                1f to Color.Black.copy(alpha = 0.72f),
                                                            )
                                                        ),
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Color.Black.copy(alpha = 0.74f),
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(5.dp),
                                                ) {
                                                    Text(
                                                        text = "EP ${r.episodeNumber}",
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    r.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = when {
                                                        pct >= 90 -> "Episode finished"
                                                        remainingMin != null -> "$pct% watched · $remainingMin min left"
                                                        else -> "$pct% watched"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                LinearProgressIndicator(
                                                    progress = { r.progress.coerceIn(0f, 1f) },
                                                    color = MaterialTheme.colorScheme.primary,
                                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.5.dp)
                                                        .clip(RoundedCornerShape(99.dp)),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    themeMode: String,
    customPrimary: Long,
    customSecondary: Long,
    customAccent: Long,
    gradientEnabled: Boolean,
    gradientStops: List<Long>,
    gradientAngle: Float,
    autoSkip: Boolean,
    autoNext: Boolean,
    preferredProvider: String,
    customEndpoints: List<CustomEndpoint>,
    providerStatusText: String,
    updateStatusText: String,
    onChangeThemeMode: (String) -> Unit,
    onChangeCustomPrimary: (Long) -> Unit,
    onChangeCustomSecondary: (Long) -> Unit,
    onChangeCustomAccent: (Long) -> Unit,
    onChangeGradientEnabled: (Boolean) -> Unit,
    onChangeGradientStops: (List<Long>) -> Unit,
    onChangeGradientAngle: (Float) -> Unit,
    onToggleAutoSkip: (Boolean) -> Unit,
    onToggleAutoNext: (Boolean) -> Unit,
    onChangePreferredProvider: (String) -> Unit,
    onAddEndpoint: (CustomEndpoint) -> Unit,
    onUpdateEndpoint: (CustomEndpoint) -> Unit,
    onDeleteEndpoint: (String) -> Unit,
    onPingProvider: () -> Unit,
    onCheckUpdate: () -> Unit,
    onClearCache: () -> Unit,
) {
    val ctx = LocalContext.current
    val status = remember { NativeCore.engineStatusJson() }

    var editingEndpoint by remember { mutableStateOf<CustomEndpoint?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }

        // Developer Card harmonized with KuroFlow's indigo/violet identity
        item {
            val shift = rememberInfiniteTransition(label = "starCardShift")
            val violetA by shift.animateColor(
                initialValue = Color(0xFF4F46E5),
                targetValue = Color(0xFF6D28D9),
                animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "violetA",
            )
            val violetB by shift.animateColor(
                initialValue = Color(0xFF3730A3),
                targetValue = Color(0xFF7C3AED),
                animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "violetB",
            )
            val accentA by shift.animateColor(
                initialValue = Color(0xFF7C3AED),
                targetValue = Color(0xFF9333EA),
                animationSpec = infiniteRepeatable(tween(3900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "accentA",
            )
            val accentB by shift.animateColor(
                initialValue = Color(0xFF6366F1),
                targetValue = Color(0xFF4F46E5),
                animationSpec = infiniteRepeatable(tween(3900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "accentB",
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(violetA, violetB)))
                        .clickable {
                            runCatching {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ItzPhantomm/KuroFlow"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "About the developer · Complexity",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open GitHub",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = "KuroFlow by ItzPhantomm",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = "Free, open source, and built for expressive, fast Android anime streaming.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                        Spacer(Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color.White.copy(alpha = 0.18f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Star, null, tint = Color(0xFFFDE047), modifier = Modifier.size(16.dp))
                                Text("Star the repo", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                }

                val shareShape = RoundedCornerShape(topStart = 24.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 24.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shareShape)
                        .background(Brush.horizontalGradient(listOf(accentA, accentB)))
                        .clickable {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Check out KuroFlow — free, open-source Material 3 Expressive anime streaming app powered by Rust!\nhttps://github.com/ItzPhantomm/KuroFlow/releases/latest",
                                )
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { ctx.startActivity(Intent.createChooser(send, "Share KuroFlow")) }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.Share, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = "Share KuroFlow!",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Full Theme Maker (Sanzo Wada curated palettes + HSV picker + animated gradients)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance & Theme Maker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("dynamic" to "Monet", "dark" to "Dark", "light" to "Light", "custom" to "Custom").forEach { (key, label) ->
                            FilterChip(
                                selected = themeMode == key,
                                onClick = { onChangeThemeMode(key) },
                                label = { Text(label) },
                            )
                        }
                    }
                    if (themeMode == "custom") {
                        ThemeMakerPanel(
                            primaryArgb = customPrimary,
                            secondaryArgb = customSecondary,
                            accentArgb = customAccent,
                            gradientEnabled = gradientEnabled,
                            onGradientEnabledChange = onChangeGradientEnabled,
                            gradientStops = gradientStops,
                            gradientAngle = gradientAngle,
                            onPrimaryChange = onChangeCustomPrimary,
                            onSecondaryChange = onChangeCustomSecondary,
                            onAccentChange = onChangeCustomAccent,
                            onGradientStopsChange = onChangeGradientStops,
                            onGradientAngleChange = onChangeGradientAngle,
                        )
                    }
                }
            }
        }

        // Clean Source Engine selector (never exposes built-in API URLs)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Streaming Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Built-in multi-source fallback enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = onPingProvider) { Text("Test ping") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("auto" to "Auto", "builtin" to "Built-in", "allanime" to "AllAnime", "custom" to "Custom").forEach { (key, label) ->
                            FilterChip(
                                selected = preferredProvider == key,
                                onClick = { onChangePreferredProvider(key) },
                                label = { Text(label) },
                            )
                        }
                    }
                    if (providerStatusText.isNotBlank()) {
                        Text(
                            text = providerStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Clean Custom Endpoints Shortlist (tap to edit/delete, + Add endpoint)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Custom Endpoints", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (customEndpoints.isEmpty()) "Add your own API servers (optional)"
                                else "${customEndpoints.count { it.enabled }} active · Tap an item to edit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showAddDialog = true }) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }

                    if (customEndpoints.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        customEndpoints.forEach { ep ->
                            val hostLabel = remember(ep.baseUrl) {
                                runCatching { Uri.parse(ep.baseUrl).host ?: ep.baseUrl }.getOrDefault(ep.baseUrl)
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { editingEndpoint = ep },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                ep.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(99.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Text(
                                                    ep.type.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            hostLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Edit",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Switch(
                                        checked = ep.enabled,
                                        onCheckedChange = { onUpdateEndpoint(ep.copy(enabled = it)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Updates
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Updates", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            updateStatusText.ifBlank { "v1.5.1 · GitHub Releases" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onCheckUpdate) { Text("Check") }
                }
            }
        }

        // Playback toggles
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AniSkip Auto-Skip", style = MaterialTheme.typography.titleSmall)
                            Text("Automatically skip detected OP/ED/Recap", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = autoSkip, onCheckedChange = onToggleAutoSkip)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Next Episode", style = MaterialTheme.typography.titleSmall)
                            Text("Start next episode automatically when finished", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = autoNext, onCheckedChange = onToggleAutoNext)
                    }
                }
            }
        }

        // Rust core status + cache
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Rust Core Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Native loaded: ${NativeCore.isLoaded} · Runtime: ${status.optString("runtime")} · Sandbox: ${status.optString("sandbox")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Offline metadata & history cache", style = MaterialTheme.typography.bodySmall)
                        TextButton(
                            onClick = onClearCache,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("Clear") }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        EndpointEditorDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { ep ->
                onAddEndpoint(ep)
                showAddDialog = false
            },
            onDelete = null,
        )
    }

    editingEndpoint?.let { current ->
        EndpointEditorDialog(
            initial = current,
            onDismiss = { editingEndpoint = null },
            onSave = { updated ->
                onUpdateEndpoint(updated)
                editingEndpoint = null
            },
            onDelete = {
                onDeleteEndpoint(current.id)
                editingEndpoint = null
            },
        )
    }
}

@Composable
private fun EndpointEditorDialog(
    initial: CustomEndpoint?,
    onDismiss: () -> Unit,
    onSave: (CustomEndpoint) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var type by remember(initial) { mutableStateOf(initial?.type ?: "jinx") }

    val canSave = name.isNotBlank() && url.trim().startsWith("http")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add custom endpoint" else "Edit endpoint") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Label") },
                    placeholder = { Text("My Backup Server") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Base URL") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Protocol", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("jinx" to "Jinx", "hianime" to "HiAnime", "consumet" to "Consumet").forEach { (key, label) ->
                        FilterChip(
                            selected = type == key,
                            onClick = { type = key },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val saved = CustomEndpoint(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        name = name.trim(),
                        baseUrl = url.trim().trimEnd('/'),
                        type = type,
                        enabled = initial?.enabled ?: true,
                    )
                    onSave(saved)
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("Delete") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
