package com.kuroflow.anime.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Respects Android's system reduced-motion setting (`ANIMATOR_DURATION_SCALE == 0`).
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Pure visual spring press-scale micro-interaction that works cleanly
 * alongside IconButton, Button, Chip, or clickable modifiers.
 */
fun Modifier.springPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f,
): Modifier = composed {
    val reduced = rememberReducedMotion()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) pressedScale else 1f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "spring-press",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Subtle tactile press feedback respecting reduced-motion preferences.
 */
fun Modifier.springClickable(
    pressedScale: Float = 0.97f,
    onClick: () -> Unit,
): Modifier = composed {
    val reduced = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) pressedScale else 1f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "spring-press-scale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
}

/**
 * Minimal staggered entrance with gentle fade + vertical settle,
 * respecting Android's reduced-motion setting.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = rememberReducedMotion()
    var visible by remember { mutableStateOf(reduced) }
    LaunchedEffect(reduced) {
        if (reduced) {
            visible = true
        } else {
            delay((index.coerceAtMost(6) * 35L))
            visible = true
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduced) 0 else 280, easing = FastOutSlowInEasing),
        label = "stagger-alpha",
    )
    val translationY by animateFloatAsState(
        targetValue = if (visible || reduced) 0f else 18f,
        animationSpec = tween(durationMillis = if (reduced) 0 else 300, easing = FastOutSlowInEasing),
        label = "stagger-y",
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            this.translationY = translationY
        },
    ) {
        content()
    }
}

/**
 * Subtle tonal shimmer skeleton for zero-jank loading states.
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
) {
    val reduced = rememberReducedMotion()
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    if (reduced) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(base),
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer-shift",
    )
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(shift, 0f),
                    end = Offset(shift + 300f, 180f),
                )
            ),
    )
}

/**
 * Aesthetic rotating arrow-arc loading indicator used during stream resolution
 * and Media3 buffering states.
 */
@Composable
fun LoadingArrowIndicator(
    modifier: Modifier = Modifier,
    sizeDp: Dp = 36.dp,
    color: Color = Color.White,
) {
    val inf = rememberInfiniteTransition(label = "arrowLoader")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "arrowSpin",
    )
    Canvas(modifier = modifier.size(sizeDp)) {
        val stroke = size.minDimension * 0.11f
        val inset = stroke * 1.4f
        val r = (size.minDimension - inset * 2f) / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        rotate(degrees = angle, pivot = Offset(cx, cy)) {
            drawArc(
                color = color.copy(alpha = 0.22f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -60f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // Crisp leading arrowhead at end of arc (150 degrees)
            val rad = Math.toRadians(150.0)
            val tipX = cx + (r * cos(rad)).toFloat()
            val tipY = cy + (r * sin(rad)).toFloat()
            val arrowLen = stroke * 2.1f
            val path = Path().apply {
                moveTo(tipX, tipY)
                lineTo(tipX - arrowLen * 0.9f, tipY - arrowLen * 0.35f)
                lineTo(tipX + arrowLen * 0.25f, tipY - arrowLen * 0.95f)
                close()
            }
            drawPath(path = path, color = color)
        }
    }
}
