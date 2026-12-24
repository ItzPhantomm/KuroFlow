package com.kuroflow.anime.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kuroflow.anime.data.AudioMode
import com.kuroflow.anime.data.EpisodeInfo
import com.kuroflow.anime.data.PlaybackRequest
import com.kuroflow.anime.data.SkipInterval
import com.kuroflow.anime.ui.components.LoadingArrowIndicator
import com.kuroflow.anime.ui.components.springClickable
import com.kuroflow.anime.ui.components.springPress
import kotlinx.coroutines.delay
import java.io.File

private val SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val RESIZE_MODES = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Fill",
)
private val CAPTION_SIZES = listOf(
    0.85f to "Small",
    1.0f to "Normal",
    1.25f to "Large",
)
private val CAPTION_STYLES = listOf(
    "outline" to "Crisp Outline",
    "box" to "Translucent Box",
    "shadow" to "Soft Shadow",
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
    episodes: List<EpisodeInfo>,
    skipIntervals: List<SkipInterval>,
    autoSkip: Boolean,
    autoNext: Boolean,
    captionSizeScale: Float,
    captionStyle: String,
    hasPrevEpisode: Boolean,
    hasNextEpisode: Boolean,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onSelectEpisode: (EpisodeInfo) -> Unit,
    onSwitchAudioMode: (AudioMode) -> Unit,
    onToggleAutoSkip: (Boolean) -> Unit,
    onToggleAutoNext: (Boolean) -> Unit,
    onChangeCaptionSize: (Float) -> Unit,
    onChangeCaptionStyle: (String) -> Unit,
    onMinimize: (positionMs: Long, durationMs: Long) -> Unit,
    onProgressSave: (positionMs: Long, durationMs: Long) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val config = LocalConfiguration.current
    val isInPip = activity?.isInPictureInPictureMode == true || config.screenWidthDp < 360

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    // Enter immersive edge-to-edge landscape (including cutout area) and restore on exit
    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val originalCutout = activity?.window?.attributes?.layoutInDisplayCutoutMode
            ?: WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            win.attributes = lp
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.layoutInDisplayCutoutMode = originalCutout
                win.attributes = lp
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            activity?.requestedOrientation = originalOrientation
        }
    }

    var retryToken by remember { mutableIntStateOf(0) }

    val playerPair = remember(request.streamUrl, request.captions, retryToken) {
        val localTrackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                .setMaxVideoBitrate(Int.MAX_VALUE)
                .setForceHighestSupportedBitrate(true)
                .build()
        }
        val httpFactory = DefaultHttpDataSource.Factory().apply {
            setAllowCrossProtocolRedirects(true)
            setConnectTimeoutMs(15_000)
            setReadTimeoutMs(20_000)
            setUserAgent("KuroFlow/1.1 (Android; Complexity Ecosystem)")
            request.referer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) }
        }
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        // Only mark the true default / English track as SELECTION_FLAG_DEFAULT
        val defaultIdx = request.captions.indexOfFirst { it.isDefault }
            .takeIf { it >= 0 }
            ?: request.captions.indexOfFirst { it.language.startsWith("en", true) }
        val subtitleConfigs = request.captions.mapIndexed { idx, cap ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(cap.url))
                .setMimeType(cap.mimeType)
                .setLanguage(cap.language)
                .setLabel(cap.label)
                .setSelectionFlags(if (idx == defaultIdx) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }

        val isLocalFile = request.streamUrl.startsWith("/")
        val mediaUri = if (isLocalFile) Uri.fromFile(File(request.streamUrl)) else Uri.parse(request.streamUrl)
        val isHls = request.streamUrl.contains(".m3u8", ignoreCase = true) ||
            request.streamUrl.contains("/api/proxy", ignoreCase = true) ||
            request.streamUrl.contains("mpegurl", ignoreCase = true)

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(mediaUri)
            .setSubtitleConfigurations(subtitleConfigs)
        if (isHls) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        val mediaItem = mediaItemBuilder.build()

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val player = ExoPlayer.Builder(context)
            .setTrackSelector(localTrackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                setMediaItem(mediaItem)
                if (request.startPositionMs > 0L) seekTo(request.startPositionMs)
                playWhenReady = true
                prepare()
            }
        player to localTrackSelector
    }
    val exoPlayer = playerPair.first
    val trackSelector = playerPair.second

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember(request.streamUrl, retryToken) { mutableStateOf(true) }
    var playerError by remember(request.streamUrl, retryToken) { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showSettingsPanel by remember { mutableStateOf(false) }
    var settingsPage by remember { mutableStateOf("main") }
    var showEpisodesPanel by remember { mutableStateOf(false) }

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var speedIndex by remember { mutableIntStateOf(2) } // 1.0x
    var resizeIndex by remember { mutableIntStateOf(1) } // Zoom (edge-to-edge fill without stretching/quality loss)
    var seekSide by remember { mutableStateOf<String?>(null) } // "back" | "fwd"
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudKind by remember { mutableStateOf("vol") }
    var gestureVolume by remember { mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var gestureBrightness by remember { mutableFloatStateOf(0.5f) }
    var sliderDragging by remember { mutableStateOf(false) }
    var sliderFraction by remember { mutableFloatStateOf(0f) }

    var videoTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var captionTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var selectedQuality by remember { mutableStateOf("Auto") }
    var selectedCaption by remember(request.streamUrl) {
        mutableStateOf(
            request.captions.firstOrNull { it.isDefault }?.label
                ?: request.captions.firstOrNull { it.language.startsWith("en", true) }?.label
                ?: if (request.captions.isEmpty()) "Off" else "Auto"
        )
    }

    val activeSkip = remember(positionMs, skipIntervals) {
        val sec = positionMs / 1000.0
        skipIntervals.firstOrNull { it.contains(sec) }
    }

    // Skip pill shows ONLY when controls & menus are hidden, animates in smoothly, and auto-dismisses after 5s
    var skipPillVisible by remember { mutableStateOf(false) }
    LaunchedEffect(activeSkip?.startSec, autoSkip, controlsVisible, showSettingsPanel, showEpisodesPanel) {
        if (activeSkip != null && !autoSkip && !controlsVisible && !showSettingsPanel && !showEpisodesPanel) {
            skipPillVisible = true
            delay(5000)
            skipPillVisible = false
        } else {
            skipPillVisible = false
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE
                if (playbackState == Player.STATE_READY) {
                    isBuffering = false
                    playerError = null
                }
                if (playbackState == Player.STATE_ENDED && autoNext && hasNextEpisode) {
                    onNextEpisode()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val root = error.cause
                val frame = root?.stackTrace?.firstOrNull()?.let {
                    " @ ${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}"
                }.orEmpty()
                val detail = when {
                    root != null -> "${error.errorCodeName}: ${root.javaClass.simpleName}${frame}\n${root.message?.take(120).orEmpty()}"
                    else -> "${error.errorCodeName}: ${error.localizedMessage?.take(120).orEmpty()}"
                }
                android.util.Log.e("KuroPlayer", "Playback error url=${request.streamUrl}", error)
                playerError = detail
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
                if (selectedQuality == "Auto" && videoTracks.isNotEmpty()) {
                    // Display highest active stream resolution (e.g., Auto (1080p))
                    selectedQuality = "Auto (${videoTracks.first().label})"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onProgressSave(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // 4 Hz position poll + AniSkip + 5s periodic progress checkpoint
    LaunchedEffect(exoPlayer) {
        var ticks = 0
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (!sliderDragging && durationMs > 0L) {
                sliderFraction = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            }
            if (autoSkip && activeSkip != null) {
                exoPlayer.seekTo((activeSkip.endSec * 1000.0).toLong())
            }
            ticks++
            if (ticks % 20 == 0 && durationMs > 0L) {
                onProgressSave(positionMs, durationMs)
            }
            delay(250)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, showSettingsPanel, showEpisodesPanel) {
        if (controlsVisible && isPlaying && !showSettingsPanel && !showEpisodesPanel) {
            delay(3600)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekSide) {
        if (seekSide != null) {
            delay(650)
            seekSide = null
        }
    }

    LaunchedEffect(hudLabel) {
        if (hudLabel != null) {
            delay(850)
            hudLabel = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked, isInPip) {
                if (isInPip) return@pointerInput
                detectTapGestures(
                    onTap = {
                        when {
                            showSettingsPanel -> {
                                showSettingsPanel = false
                                settingsPage = "main"
                            }
                            showEpisodesPanel -> showEpisodesPanel = false
                            else -> controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (isLocked) return@detectTapGestures
                        if (offset.x < size.width / 2f) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            seekSide = "back"
                        } else {
                            exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                            seekSide = "fwd"
                        }
                    },
                )
            }
            .pointerInput(isLocked, isInPip) {
                if (isLocked || isInPip) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        if (startOffset.x < size.width / 2f) {
                            val current = activity?.window?.attributes?.screenBrightness ?: -1f
                            gestureBrightness = if (current < 0f) 0.5f else current
                        } else {
                            gestureVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        val delta = -dragAmount / (size.height.coerceAtLeast(1) * 0.72f)
                        if (change.position.x < size.width / 2f) {
                            val lp = activity?.window?.attributes
                            if (lp != null) {
                                gestureBrightness = (gestureBrightness + delta).coerceIn(0.05f, 1f)
                                lp.screenBrightness = gestureBrightness
                                activity.window.attributes = lp
                                hudKind = "bright"
                                hudLabel = "${kotlin.math.round(gestureBrightness * 100f).toInt()}%"
                            }
                        } else {
                            val prevInt = kotlin.math.round(gestureVolume).toInt()
                            gestureVolume = (gestureVolume + delta * maxVolume).coerceIn(0f, maxVolume.toFloat())
                            val nextInt = kotlin.math.round(gestureVolume).toInt()
                            if (nextInt != prevInt) {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextInt, 0)
                            }
                            hudKind = "vol"
                            hudLabel = "${kotlin.math.round((gestureVolume / maxVolume) * 100f).toInt()}%"
                        }
                    },
                )
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    resizeMode = RESIZE_MODES[resizeIndex].first
                    applySubtitleStyling(this, captionSizeScale, captionStyle, controlsVisible)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = RESIZE_MODES[resizeIndex].first
                applySubtitleStyling(view, captionSizeScale, captionStyle, controlsVisible)
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Buffering animated rotating arrow loader
        AnimatedVisibility(
            visible = isBuffering && playerError == null && !isInPip,
            enter = fadeIn() + scaleIn(initialScale = 0.82f),
            exit = fadeOut() + scaleOut(targetScale = 0.82f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            LoadingArrowIndicator(sizeDp = 54.dp, color = Color.White)
        }

        // Clean in-player error recovery overlay
        AnimatedVisibility(
            visible = playerError != null && !isInPip,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xEC181820),
                modifier = Modifier.padding(horizontal = 32.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF8A80),
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = "Couldn't play stream",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = playerError.orEmpty(),
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val retryInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = {
                                playerError = null
                                isBuffering = true
                                retryToken++
                            },
                            interactionSource = retryInteraction,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF111111)),
                            modifier = Modifier.springPress(retryInteraction, 0.94f),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        val otherMode = if (request.audioMode == AudioMode.SUB) AudioMode.DUB else AudioMode.SUB
                        val switchInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = { onSwitchAudioMode(otherMode) },
                            interactionSource = switchInteraction,
                            modifier = Modifier.springPress(switchInteraction, 0.94f),
                        ) {
                            Text("Try ${otherMode.label}", color = Color.White)
                        }
                    }
                }
            }
        }

        if (!isInPip) {
            // Directional double-tap seek indicator
            val seekScale by animateFloatAsState(
                targetValue = if (seekSide != null) 1f else 0.78f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "seekScale",
            )
            AnimatedVisibility(
                visible = seekSide == "back",
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 56.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier.graphicsLayer { scaleX = seekScale; scaleY = seekScale },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.FastRewind, null, tint = Color.White)
                        Text("-10s", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            AnimatedVisibility(
                visible = seekSide == "fwd",
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 56.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier.graphicsLayer { scaleX = seekScale; scaleY = seekScale },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("+10s", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Rounded.FastForward, null, tint = Color.White)
                    }
                }
            }

            // Gesture brightness / volume HUD
            AnimatedVisibility(
                visible = hudLabel != null,
                enter = fadeIn() + scaleIn(initialScale = 0.88f),
                exit = fadeOut() + scaleOut(targetScale = 0.88f),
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

            // Clean Google TV controls overlay with micro-animations on every button
            AnimatedVisibility(
                visible = controlsVisible && !showSettingsPanel && !showEpisodesPanel && playerError == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (isLocked) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val lockSrc = remember { MutableInteractionSource() }
                        FilledIconButton(
                            onClick = { isLocked = false },
                            interactionSource = lockSrc,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.65f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 24.dp)
                                .springPress(lockSrc),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Unlock")
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.74f),
                                    0.3f to Color.Black.copy(alpha = 0.08f),
                                    0.72f to Color.Black.copy(alpha = 0.08f),
                                    1f to Color.Black.copy(alpha = 0.84f),
                                )
                            ),
                    ) {
                        // Top Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                                .align(Alignment.TopCenter),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SpringIconButton(onClick = onBack) {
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
                                    color = Color.White.copy(alpha = 0.76f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            SpringIconButton(onClick = { onMinimize(positionMs, durationMs) }) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Mini-player", tint = Color.White)
                            }
                            SpringIconButton(
                                onClick = {
                                    val params = PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .build()
                                    activity?.enterPictureInPictureMode(params)
                                },
                            ) {
                                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                            }
                            SpringIconButton(onClick = {
                                settingsPage = "main"
                                showSettingsPanel = true
                            }) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Player settings", tint = Color.White)
                            }
                        }

                        // Center transport
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SpringIconButton(onClick = onPrevEpisode, enabled = hasPrevEpisode) {
                                Icon(
                                    Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = if (hasPrevEpisode) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            SpringIconButton(onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                seekSide = "back"
                            }) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "Back 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            if (!isBuffering) {
                                val playSrc = remember { MutableInteractionSource() }
                                FilledIconButton(
                                    onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                    interactionSource = playSrc,
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color(0xFF111111)),
                                    modifier = Modifier
                                        .size(68.dp)
                                        .springPress(playSrc, 0.9f),
                                ) {
                                    AnimatedContent(
                                        targetState = isPlaying,
                                        transitionSpec = {
                                            (scaleIn(initialScale = 0.7f) + fadeIn())
                                                .togetherWith(scaleOut(targetScale = 0.7f) + fadeOut())
                                        },
                                        label = "play-pause-morph",
                                    ) { playing ->
                                        Icon(
                                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (playing) "Pause" else "Play",
                                            modifier = Modifier.size(38.dp),
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.size(68.dp))
                            }
                            SpringIconButton(onClick = {
                                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                                seekSide = "fwd"
                            }) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            SpringIconButton(onClick = onNextEpisode, enabled = hasNextEpisode) {
                                Icon(
                                    Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = if (hasNextEpisode) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }

                        // Minimal Bottom Bar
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val epBtnSrc = remember { MutableInteractionSource() }
                                    TextButton(
                                        onClick = { showEpisodesPanel = true },
                                        interactionSource = epBtnSrc,
                                        modifier = Modifier.springPress(epBtnSrc, 0.93f),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Episodes", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                    }
                                    SpringIconButton(onClick = { isLocked = true }) {
                                        Icon(Icons.Rounded.LockOpen, contentDescription = "Lock", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Skip pill — hides immediately when controls/menus appear, arrives with crisp spring slide+scale, auto-dismisses after 5s
            AnimatedVisibility(
                visible = skipPillVisible && activeSkip != null && !autoSkip && !isLocked && !controlsVisible && !showSettingsPanel && !showEpisodesPanel && playerError == null,
                enter = slideInHorizontally(spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)) { it } +
                    scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.65f)) +
                    fadeIn(),
                exit = slideOutHorizontally { it / 2 } + scaleOut(targetScale = 0.9f) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 52.dp),
            ) {
                activeSkip?.let { skip ->
                    val skipSrc = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            skipPillVisible = false
                            exoPlayer.seekTo((skip.endSec * 1000.0).toLong())
                        },
                        interactionSource = skipSrc,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF111111)),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                        modifier = Modifier.springPress(skipSrc, 0.92f),
                    ) {
                        Text(skip.pillLabel, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.SkipNext, contentDescription = null)
                    }
                }
            }

            // Rich, icon-driven Settings Side Panel with animated sub-pages
            AnimatedVisibility(
                visible = showSettingsPanel,
                enter = slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(),
                exit = slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it } + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                    color = Color(0xF215151B),
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight(),
                ) {
                    AnimatedContent(
                        targetState = settingsPage,
                        transitionSpec = {
                            val forward = targetState != "main"
                            (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn())
                                .togetherWith(slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
                        },
                        label = "player-settings-subpage",
                    ) { page ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (page != "main") {
                                        SpringIconButton(onClick = { settingsPage = "main" }) {
                                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                                        }
                                    }
                                    Text(
                                        text = when (page) {
                                            "quality" -> "Video Quality"
                                            "audio" -> "Audio Track"
                                            "captions" -> "Captions"
                                            "caption_size" -> "Caption Size"
                                            "caption_style" -> "Caption Style"
                                            "speed" -> "Playback Speed"
                                            "aspect" -> "Aspect Ratio"
                                            else -> "Playback Settings"
                                        },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                SpringIconButton(onClick = {
                                    showSettingsPanel = false
                                    settingsPage = "main"
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }

                            when (page) {
                                "main" -> {
                                    SettingsMenuRow(Icons.Rounded.HighQuality, "Quality", selectedQuality) { settingsPage = "quality" }
                                    SettingsMenuRow(Icons.Rounded.GraphicEq, "Audio", request.audioMode.label) { settingsPage = "audio" }
                                    SettingsMenuRow(Icons.Rounded.ClosedCaption, "Captions", selectedCaption) { settingsPage = "captions" }
                                    SettingsMenuRow(
                                        Icons.Rounded.Subtitles,
                                        "Caption size",
                                        CAPTION_SIZES.firstOrNull { kotlin.math.abs(it.first - captionSizeScale) < 0.05f }?.second ?: "Normal",
                                    ) { settingsPage = "caption_size" }
                                    SettingsMenuRow(
                                        Icons.Rounded.Style,
                                        "Caption style",
                                        CAPTION_STYLES.firstOrNull { it.first == captionStyle }?.second ?: "Crisp Outline",
                                    ) { settingsPage = "caption_style" }
                                    SettingsMenuRow(Icons.Rounded.Speed, "Playback speed", "${SPEEDS[speedIndex]}x") { settingsPage = "speed" }
                                    SettingsMenuRow(Icons.Rounded.AspectRatio, "Aspect ratio", RESIZE_MODES[resizeIndex].second) { settingsPage = "aspect" }

                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        color = Color.White.copy(alpha = 0.1f),
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Auto-Skip OP/ED", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = autoSkip, onCheckedChange = onToggleAutoSkip)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Auto-Next Episode", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = autoNext, onCheckedChange = onToggleAutoNext)
                                    }
                                }

                                "quality" -> {
                                    SettingsOptionRow("Auto", selectedQuality.startsWith("Auto")) {
                                        selectedQuality = if (videoTracks.isNotEmpty()) "Auto (${videoTracks.first().label})" else "Auto"
                                        trackSelector.parameters = trackSelector.buildUponParameters()
                                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                            .setForceHighestSupportedBitrate(true)
                                            .build()
                                        settingsPage = "main"
                                    }
                                    videoTracks.forEach { opt ->
                                        SettingsOptionRow(opt.label, selectedQuality == opt.label) {
                                            selectedQuality = opt.label
                                            opt.group?.let { g ->
                                                trackSelector.parameters = trackSelector.buildUponParameters()
                                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, opt.trackIndex))
                                                    .build()
                                            }
                                            settingsPage = "main"
                                        }
                                    }
                                    if (videoTracks.isEmpty()) {
                                        Text(
                                            "Adaptive quality tracks will appear once the stream loads.",
                                            color = Color.White.copy(alpha = 0.55f),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }

                                "audio" -> {
                                    AudioMode.entries.forEach { mode ->
                                        SettingsOptionRow(
                                            label = when (mode) {
                                                AudioMode.SUB -> "Japanese (Sub)"
                                                AudioMode.DUB -> "English (Dub)"
                                                AudioMode.HINDI -> "Hindi (Dub)"
                                            },
                                            selected = request.audioMode == mode,
                                        ) {
                                            showSettingsPanel = false
                                            settingsPage = "main"
                                            if (mode != request.audioMode) onSwitchAudioMode(mode)
                                        }
                                    }
                                }

                                "captions" -> {
                                    SettingsOptionRow("Off", selectedCaption == "Off") {
                                        selectedCaption = "Off"
                                        trackSelector.parameters = trackSelector.buildUponParameters()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                                        settingsPage = "main"
                                    }
                                    captionTracks.forEach { opt ->
                                        SettingsOptionRow(opt.label, selectedCaption == opt.label) {
                                            selectedCaption = opt.label
                                            opt.group?.let { g ->
                                                trackSelector.parameters = trackSelector.buildUponParameters()
                                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, opt.trackIndex))
                                                    .build()
                                            }
                                            settingsPage = "main"
                                        }
                                    }
                                }

                                "caption_size" -> {
                                    CaptionPreviewCard(captionSizeScale, captionStyle)
                                    Spacer(Modifier.height(6.dp))
                                    CAPTION_SIZES.forEach { (scale, label) ->
                                        SettingsOptionRow(label, kotlin.math.abs(captionSizeScale - scale) < 0.05f) {
                                            onChangeCaptionSize(scale)
                                            settingsPage = "main"
                                        }
                                    }
                                }

                                "caption_style" -> {
                                    CaptionPreviewCard(captionSizeScale, captionStyle)
                                    Spacer(Modifier.height(6.dp))
                                    CAPTION_STYLES.forEach { (key, label) ->
                                        SettingsOptionRow(label, captionStyle == key) {
                                            onChangeCaptionStyle(key)
                                            settingsPage = "main"
                                        }
                                    }
                                }

                                "speed" -> {
                                    SPEEDS.forEachIndexed { idx, spd ->
                                        SettingsOptionRow(if (spd == 1.0f) "Normal (1.0x)" else "${spd}x", speedIndex == idx) {
                                            speedIndex = idx
                                            exoPlayer.setPlaybackSpeed(spd)
                                            settingsPage = "main"
                                        }
                                    }
                                }

                                "aspect" -> {
                                    RESIZE_MODES.forEachIndexed { idx, (_, label) ->
                                        SettingsOptionRow(label, resizeIndex == idx) {
                                            resizeIndex = idx
                                            settingsPage = "main"
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Up Next / Episodes Drawer with real 16:9 episode thumbnails (no portrait distortion)
            AnimatedVisibility(
                visible = showEpisodesPanel,
                enter = slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(),
                exit = slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it } + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                    color = Color(0xF215151B),
                    modifier = Modifier
                        .width(350.dp)
                        .fillMaxHeight(),
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Up Next", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            SpringIconButton(onClick = { showEpisodesPanel = false }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                            }
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(episodes, key = { it.number }) { ep ->
                                val isCurrent = ep.number == request.episodeNumber
                                val thumbUrl = ep.thumbnailUrl ?: request.anime.bannerUrl
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                    else Color.White.copy(alpha = 0.06f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .springClickable(pressedScale = 0.96f) {
                                            showEpisodesPanel = false
                                            if (!isCurrent) onSelectEpisode(ep)
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(96.dp)
                                                .height(54.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.White.copy(alpha = 0.08f)),
                                        ) {
                                            if (!thumbUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(context)
                                                        .data(thumbUrl)
                                                        .crossfade(true)
                                                        .addHeader("User-Agent", "KuroFlow/1.1 (Android; Complexity Ecosystem)")
                                                        .build(),
                                                    contentDescription = ep.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color.Black.copy(alpha = 0.72f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(4.dp),
                                            ) {
                                                Text(
                                                    text = "EP ${ep.number}",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ep.title,
                                                color = Color.White,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (isCurrent) {
                                                Text(
                                                    text = "Now playing",
                                                    color = MaterialTheme.colorScheme.primary,
                                                    style = MaterialTheme.typography.labelSmall,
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

@OptIn(UnstableApi::class)
private fun applySubtitleStyling(
    view: PlayerView,
    sizeScale: Float,
    styleKey: String,
    controlsVisible: Boolean,
) {
    val subView = view.subtitleView ?: return
    val boldSans = Typeface.create("sans-serif-medium", Typeface.BOLD)
    val style = when (styleKey) {
        "box" -> CaptionStyleCompat(
            AndroidColor.WHITE,
            AndroidColor.argb(192, 10, 10, 16),
            AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_NONE,
            AndroidColor.TRANSPARENT,
            boldSans,
        )
        "shadow" -> CaptionStyleCompat(
            AndroidColor.WHITE,
            AndroidColor.TRANSPARENT,
            AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
            AndroidColor.BLACK,
            boldSans,
        )
        else -> CaptionStyleCompat(
            AndroidColor.WHITE,
            AndroidColor.TRANSPARENT,
            AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
            AndroidColor.BLACK,
            boldSans,
        )
    }
    subView.setApplyEmbeddedStyles(false)
    subView.setApplyEmbeddedFontSizes(false)
    subView.setStyle(style)
    subView.setFractionalTextSize(0.056f * sizeScale)
    subView.setBottomPaddingFraction(if (controlsVisible) 0.19f else 0.08f)
}

@Composable
private fun SpringIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = Modifier.springPress(interactionSource, 0.88f),
        content = content,
    )
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .springClickable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(22.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(value, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SettingsOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .springClickable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.82f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun CaptionPreviewCard(sizeScale: Float, styleKey: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF232330),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            contentAlignment = Alignment.Center,
        ) {
            val baseSize = 14f * sizeScale
            val fontSize = androidx.compose.ui.unit.TextUnit(baseSize, androidx.compose.ui.unit.TextUnitType.Sp)
            val shadow = if (styleKey == "shadow" || styleKey == "outline") {
                androidx.compose.ui.graphics.Shadow(
                    color = Color.Black,
                    offset = androidx.compose.ui.geometry.Offset(if (styleKey == "outline") 0f else 1.5f, if (styleKey == "outline") 0f else 2f),
                    blurRadius = if (styleKey == "outline") 6f else 4f,
                )
            } else null
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (styleKey == "box") Color.Black.copy(alpha = 0.78f) else Color.Transparent)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Sample subtitle line",
                    color = Color.White,
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    style = androidx.compose.ui.text.TextStyle(shadow = shadow),
                )
            }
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
