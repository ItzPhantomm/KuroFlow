package com.kuroflow.anime.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Rational
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.kuroflow.anime.data.AudioMode
import com.kuroflow.anime.data.PlaybackRequest
import com.kuroflow.anime.data.SkipInterval
import kotlinx.coroutines.delay

private val SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val RESIZE_MODES = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Fill",
)

private data class TrackOption(
    val label: String,
    val group: Tracks.Group?,
    val trackIndex: Int,
)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    skipIntervals: List<SkipInterval>,
    autoSkip: Boolean,
    autoNext: Boolean,
    hasPrevEpisode: Boolean,
    hasNextEpisode: Boolean,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onSwitchAudioMode: (AudioMode) -> Unit,
    onProgressSave: (positionMs: Long, durationMs: Long) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    // Automatically enter immersive landscape mode on player launch and restore on exit
    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = originalOrientation
        }
    }

    val trackSelector = remember { DefaultTrackSelector(context) }

    val exoPlayer = remember(request.streamUrl, request.captions) {
        val httpFactory = DefaultHttpDataSource.Factory().apply {
            setAllowCrossProtocolRedirects(true)
            setUserAgent("KuroFlow/0.3 (Android; Complexity Ecosystem)")
            request.referer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) }
        }
        val subtitleConfigs = request.captions.map { cap ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(cap.url))
                .setMimeType(cap.mimeType)
                .setLanguage(cap.language)
                .setLabel(cap.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }
        val mediaItem = MediaItem.Builder()
            .setUri(request.streamUrl)
            .setSubtitleConfigurations(subtitleConfigs)
            .build()

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                setMediaItem(mediaItem)
                if (request.startPositionMs > 0L) seekTo(request.startPositionMs)
                playWhenReady = true
                prepare()
            }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var speedIndex by remember { mutableIntStateOf(2) } // 1.0x
    var resizeIndex by remember { mutableIntStateOf(0) }
    var seekFlash by remember { mutableStateOf<String?>(null) }
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudKind by remember { mutableStateOf("vol") } // "vol" | "bright"
    var sliderDragging by remember { mutableStateOf(false) }
    var sliderFraction by remember { mutableFloatStateOf(0f) }

    var videoTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var captionTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var selectedQuality by remember { mutableStateOf("Auto") }
    var selectedCaption by remember { mutableStateOf("Auto") }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showCaptionDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }

    val activeSkip = remember(positionMs, skipIntervals) {
        val sec = positionMs / 1000.0
        skipIntervals.firstOrNull { it.contains(sec) }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && autoNext && hasNextEpisode) {
                    onNextEpisode()
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val vids = mutableListOf<TrackOption>()
                val subs = mutableListOf<TrackOption>()
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_VIDEO) {
                        for (i in 0 until group.length) {
                            if (!group.isTrackSupported(i)) continue
                            val fmt = group.getTrackFormat(i)
                            val label = if (fmt.height > 0) "${fmt.height}p" else "${fmt.bitrate / 1000} kbps"
                            vids += TrackOption(label, group, i)
                        }
                    } else if (group.type == C.TRACK_TYPE_TEXT) {
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val label = fmt.label ?: fmt.language ?: "Track ${i + 1}"
                            subs += TrackOption(label, group, i)
                        }
                    }
                }
                videoTracks = vids.distinctBy { it.label }.sortedByDescending {
                    it.label.filter(Char::isDigit).toIntOrNull() ?: 0
                }
                captionTracks = subs.distinctBy { it.label }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onProgressSave(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (!sliderDragging && durationMs > 0L) {
                sliderFraction = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            }
            if (autoSkip && activeSkip != null) {
                exoPlayer.seekTo((activeSkip.endSec * 1000.0).toLong())
            }
            delay(250)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, showQualityDialog, showCaptionDialog, showAudioDialog) {
        if (controlsVisible && isPlaying && !showQualityDialog && !showCaptionDialog && !showAudioDialog) {
            delay(3600)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekFlash) {
        if (seekFlash != null) {
            delay(650)
            seekFlash = null
        }
    }

    LaunchedEffect(hudLabel) {
        if (hudLabel != null) {
            delay(900)
            hudLabel = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (isLocked) return@detectTapGestures
                        if (offset.x < size.width / 2f) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            seekFlash = "-10s"
                        } else {
                            exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                            seekFlash = "+10s"
                        }
                    },
                )
            }
            .pointerInput(isLocked) {
                if (isLocked) return@pointerInput
                detectVerticalDragGestures { change, dragAmount ->
                    val delta = -dragAmount / (size.height.coerceAtLeast(1) * 0.85f)
                    if (change.position.x < size.width / 2f) {
                        val lp = activity?.window?.attributes
                        if (lp != null) {
                            val current = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                            val next = (current + delta).coerceIn(0.05f, 1f)
                            lp.screenBrightness = next
                            activity.window.attributes = lp
                            hudKind = "bright"
                            hudLabel = "${(next * 100).toInt()}%"
                        }
                    } else {
                        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                        val next = (current + delta * maxVolume).coerceIn(0f, maxVolume.toFloat())
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next.toInt(), 0)
                        hudKind = "vol"
                        hudLabel = "${((next / maxVolume) * 100).toInt()}%"
                    }
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    resizeMode = RESIZE_MODES[resizeIndex].first
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view ->
                view.resizeMode = RESIZE_MODES[resizeIndex].first
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Gesture brightness / volume HUD
        AnimatedVisibility(
            visible = hudLabel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.72f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (hudKind == "bright") Icons.Rounded.Brightness6 else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                    )
                    Text(hudLabel.orEmpty(), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Double-tap seek flash
        AnimatedVisibility(
            visible = seekFlash != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.72f)) {
                Text(
                    text = seekFlash.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                )
            }
        }

        // Full controls overlay
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (isLocked) {
                Box(modifier = Modifier.fillMaxSize()) {
                    FilledIconButton(
                        onClick = { isLocked = false },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.65f),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 24.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Unlock controls")
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.74f),
                                0.3f to Color.Black.copy(alpha = 0.14f),
                                0.7f to Color.Black.copy(alpha = 0.14f),
                                1f to Color.Black.copy(alpha = 0.84f),
                            )
                        ),
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = request.anime.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Ep ${request.episodeNumber} · ${request.episodeTitle} · ${request.audioMode.label}",
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                            onClick = { showAudioDialog = true },
                        ) {
                            Text(
                                text = request.audioMode.label.uppercase(),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        IconButton(onClick = { showCaptionDialog = true }) {
                            Icon(Icons.Rounded.ClosedCaption, contentDescription = "Captions", tint = Color.White)
                        }
                        IconButton(onClick = { showQualityDialog = true }) {
                            Icon(Icons.Rounded.HighQuality, contentDescription = "Quality", tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                val params = PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .build()
                                activity?.enterPictureInPictureMode(params)
                            },
                        ) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                        }
                    }

                    // Center transport
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onPrevEpisode, enabled = hasPrevEpisode) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous episode",
                                tint = if (hasPrevEpisode) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        IconButton(onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) }) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        FilledIconButton(
                            onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color(0xFF111111)),
                            modifier = Modifier.size(68.dp),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        IconButton(onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) }) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        IconButton(onClick = onNextEpisode, enabled = hasNextEpisode) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Next episode",
                                tint = if (hasNextEpisode) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }

                    // Bottom bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Slider(
                            value = sliderFraction,
                            onValueChange = {
                                sliderDragging = true
                                sliderFraction = it
                            },
                            onValueChangeFinished = {
                                sliderDragging = false
                                if (durationMs > 0L) exoPlayer.seekTo((sliderFraction * durationMs).toLong())
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${formatMs(positionMs)} / ${formatMs(durationMs)}",
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TextButton(onClick = {
                                    speedIndex = (speedIndex + 1) % SPEEDS.size
                                    exoPlayer.setPlaybackSpeed(SPEEDS[speedIndex])
                                }) {
                                    Icon(Icons.Rounded.Speed, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${SPEEDS[speedIndex]}x", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(onClick = { resizeIndex = (resizeIndex + 1) % RESIZE_MODES.size }) {
                                    Icon(Icons.Rounded.AspectRatio, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(RESIZE_MODES[resizeIndex].second, color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { isLocked = true }) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = "Lock controls", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // AniSkip floating pill
        AnimatedVisibility(
            visible = activeSkip != null && !autoSkip && !isLocked,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = 84.dp),
        ) {
            activeSkip?.let { skip ->
                Button(
                    onClick = { exoPlayer.seekTo((skip.endSec * 1000.0).toLong()) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF111111)),
                ) {
                    Text(skip.pillLabel, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.SkipNext, contentDescription = null)
                }
            }
        }
    }

    // Quality picker
    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = { Text("Video quality") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OptionRow("Auto (adaptive)", selectedQuality == "Auto") {
                        selectedQuality = "Auto"
                        trackSelector.parameters = trackSelector.buildUponParameters()
                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                            .build()
                        showQualityDialog = false
                    }
                    videoTracks.forEach { opt ->
                        OptionRow(opt.label, selectedQuality == opt.label) {
                            selectedQuality = opt.label
                            opt.group?.let { g ->
                                trackSelector.parameters = trackSelector.buildUponParameters()
                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, opt.trackIndex))
                                    .build()
                            }
                            showQualityDialog = false
                        }
                    }
                    if (videoTracks.isEmpty()) {
                        Text(
                            "No separate HLS qualities reported yet by this stream.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQualityDialog = false }) { Text("Close") } },
        )
    }

    // Captions picker
    if (showCaptionDialog) {
        AlertDialog(
            onDismissRequest = { showCaptionDialog = false },
            title = { Text("Captions / Subtitles") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OptionRow("Off", selectedCaption == "Off") {
                        selectedCaption = "Off"
                        trackSelector.parameters = trackSelector.buildUponParameters()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                        showCaptionDialog = false
                    }
                    captionTracks.forEach { opt ->
                        OptionRow(opt.label, selectedCaption == opt.label) {
                            selectedCaption = opt.label
                            opt.group?.let { g ->
                                trackSelector.parameters = trackSelector.buildUponParameters()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, opt.trackIndex))
                                    .build()
                            }
                            showCaptionDialog = false
                        }
                    }
                    if (captionTracks.isEmpty()) {
                        Text(
                            "No caption tracks attached to this stream.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCaptionDialog = false }) { Text("Close") } },
        )
    }

    // Sub / Dub audio mode switcher
    if (showAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            title = { Text("Audio mode (Sub / Dub)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AudioMode.entries.forEach { mode ->
                        OptionRow(mode.label, request.audioMode == mode) {
                            showAudioDialog = false
                            if (mode != request.audioMode) onSwitchAudioMode(mode)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAudioDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}
