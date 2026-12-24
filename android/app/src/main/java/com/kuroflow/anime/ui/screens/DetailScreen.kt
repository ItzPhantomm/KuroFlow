package com.kuroflow.anime.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kuroflow.anime.data.AnimeItem
import com.kuroflow.anime.data.AudioMode
import com.kuroflow.anime.data.CaptionTrack
import com.kuroflow.anime.data.EpisodeInfo
import com.kuroflow.anime.ui.components.StaggeredEntrance
import com.kuroflow.anime.ui.components.springClickable
import com.kuroflow.anime.ui.components.springPress

@Composable
fun DetailScreen(
    anime: AnimeItem,
    episodes: List<EpisodeInfo>,
    audioMode: AudioMode,
    isSaved: Boolean,
    lastEpisode: Int?,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onChangeAudioMode: (AudioMode) -> Unit,
    onPlayEpisode: (EpisodeInfo) -> Unit,
    onPlayDirectUrl: (EpisodeInfo, String, List<CaptionTrack>) -> Unit,
    onQueueDownload: (EpisodeInfo) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var directDialogEpisode by remember { mutableStateOf<EpisodeInfo?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        contentPadding = PaddingValues(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp),
            ) {
                AsyncImage(
                    model = anime.bannerUrl ?: anime.coverUrl,
                    contentDescription = anime.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.45f),
                                0.55f to Color.Black.copy(alpha = 0.2f),
                                1f to MaterialTheme.colorScheme.surfaceContainerLowest,
                            )
                        ),
                )
                FilledTonalIconButton(
                    onClick = onBack,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.45f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .padding(16.dp)
                        .align(Alignment.TopStart),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    AsyncImage(
                        model = anime.coverUrl,
                        contentDescription = anime.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(106.dp)
                            .height(152.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                    Column(
                        modifier = Modifier.padding(bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = anime.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        anime.titleNative?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = listOfNotNull(
                                    anime.statusLabel,
                                    anime.format,
                                    anime.seasonYear?.toString(),
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            anime.score?.let {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Star, null, tint = Color(0xFFFFD166), modifier = Modifier.size(14.dp))
                                    Text(" $it%", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Actions + Sub/Dub switcher
        item(key = "actions") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val targetEp = episodes.firstOrNull { it.number == lastEpisode }
                        ?: episodes.firstOrNull()
                        ?: EpisodeInfo(1, "Episode 1", anime.bannerUrl, "", null)
                    val watchSrc = remember { MutableInteractionSource() }
                    Button(
                        onClick = { onPlayEpisode(targetEp) },
                        interactionSource = watchSrc,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .springPress(watchSrc, 0.95f),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (lastEpisode != null) "Resume Ep ${targetEp.number}" else "Watch Ep ${targetEp.number}",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    val saveSrc = remember { MutableInteractionSource() }
                    FilledTonalIconButton(
                        onClick = onToggleSave,
                        interactionSource = saveSrc,
                        modifier = Modifier
                            .size(52.dp)
                            .springPress(saveSrc, 0.9f),
                    ) {
                        AnimatedContent(
                            targetState = isSaved,
                            transitionSpec = {
                                (scaleIn(initialScale = 0.7f) + fadeIn())
                                    .togetherWith(scaleOut(targetScale = 0.7f) + fadeOut())
                            },
                            label = "bookmark-morph",
                        ) { savedState ->
                            Icon(
                                imageVector = if (savedState) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (savedState) "Remove from library" else "Save",
                                tint = if (savedState) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioMode.entries.forEach { mode ->
                        FilterChip(
                            selected = audioMode == mode,
                            onClick = { onChangeAudioMode(mode) },
                            label = { Text("${mode.label} audio") },
                            shape = CircleShape,
                        )
                    }
                }
            }
        }

        if (anime.genres.isNotEmpty()) {
            item(key = "genres") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(anime.genres) { genre ->
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        if (anime.description.isNotBlank()) {
            item(key = "synopsis") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                        .springClickable(pressedScale = 0.99f) { expanded = !expanded },
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = anime.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (expanded) "Show less" else "Read more",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        item(key = "ep-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Episodes (${episodes.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = {
                    directDialogEpisode = episodes.firstOrNull()
                        ?: EpisodeInfo(1, "Episode 1", anime.bannerUrl, "", null)
                }) {
                    Text("Custom URL")
                }
            }
        }

        items(episodes, key = { "ep-${it.number}" }) { ep ->
            StaggeredEntrance(index = ep.number % 6) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .springClickable { onPlayEpisode(ep) },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val thumbUrl = ep.thumbnailUrl ?: anime.bannerUrl
                        Box(
                            modifier = Modifier
                                .width(108.dp)
                                .height(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        ) {
                            if (!thumbUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                                        .data(thumbUrl)
                                        .crossfade(true)
                                        .addHeader("User-Agent", "KuroFlow/1.1 (Android; Complexity Ecosystem)")
                                        .build(),
                                    contentDescription = ep.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Ep ${ep.number} · ${ep.title}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = ep.overview.ifBlank {
                                    if (ep.number == lastEpisode) "Last watched" else ep.airDate ?: "Tap to stream"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ep.number == lastEpisode) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onQueueDownload(ep) }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Queue download", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    directDialogEpisode?.let { ep ->
        var streamUrl by remember { mutableStateOf("") }
        var captionUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { directDialogEpisode = null },
            title = { Text("Play stream URL · Ep ${ep.number}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        label = { Text("HLS (.m3u8) or MP4 URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = captionUrl,
                        onValueChange = { captionUrl = it },
                        label = { Text("Optional .vtt / .srt caption URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = streamUrl.isNotBlank(),
                    onClick = {
                        val caps = if (captionUrl.isNotBlank()) {
                            listOf(
                                CaptionTrack(
                                    label = "English",
                                    url = captionUrl.trim(),
                                    language = "en",
                                    mimeType = if (captionUrl.endsWith(".srt", true)) "application/x-subrip" else "text/vtt",
                                )
                            )
                        } else emptyList()
                        directDialogEpisode = null
                        onPlayDirectUrl(ep, streamUrl.trim(), caps)
                    },
                ) { Text("Play") }
            },
            dismissButton = { TextButton(onClick = { directDialogEpisode = null }) { Text("Cancel") } },
        )
    }
}
