package com.kuroflow.anime.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Immersive cinematic startup animation featuring the Stream Aperture mark.
 * Ambient violet halo breathes in, twin arcs sweep with an aperture ripple,
 * the play wedge locks into focus, and the overlay softly irises out to Home.
 * Respects Android's reduced-motion setting.
 */
@Composable
fun BootOverlay(onFinished: () -> Unit) {
    val reduced = rememberReducedMotion()
    val haloAlpha = remember { Animatable(if (reduced) 0.5f else 0f) }
    val haloScale = remember { Animatable(if (reduced) 1f else 0.65f) }
    val arcProgress = remember { Animatable(if (reduced) 1f else 0f) }
    val wedgeScale = remember { Animatable(if (reduced) 1f else 0f) }
    val rippleProgress = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(if (reduced) 1f else 0f) }
    val wordmarkOffsetY = remember { Animatable(if (reduced) 0f else 18f) }
    val dividerScaleX = remember { Animatable(if (reduced) 1f else 0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    LaunchedEffect(reduced) {
        if (reduced) {
            delay(260)
            exitAlpha.animateTo(0f, tween(200))
            onFinished()
            return@LaunchedEffect
        }

        launch {
            haloAlpha.animateTo(0.85f, tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            haloScale.animateTo(1.12f, tween(900, easing = FastOutSlowInEasing))
        }
        launch {
            arcProgress.animateTo(1f, tween(540, easing = FastOutSlowInEasing))
        }
        delay(200)
        launch {
            wedgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        launch {
            rippleProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
        }
        delay(170)
        launch {
            wordmarkAlpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        }
        launch {
            wordmarkOffsetY.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        }
        delay(110)
        launch {
            dividerScaleX.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        }
        delay(440)
        launch {
            exitScale.animateTo(1.08f, tween(280, easing = FastOutSlowInEasing))
        }
        exitAlpha.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1A1628), Color(0xFF0C0C10)),
                    radius = 1100f,
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Soft ambient violet aura behind the Stream Aperture mark
        Box(
            modifier = Modifier
                .size(260.dp)
                .graphicsLayer {
                    alpha = haloAlpha.value * 0.5f
                    scaleX = haloScale.value
                    scaleY = haloScale.value
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF7C3AED).copy(alpha = 0.55f),
                            Color(0xFF4F46E5).copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                    ),
                    shape = CircleShape,
                ),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Subtle expanding aperture ripple ring
                    val rp = rippleProgress.value
                    if (rp in 0.01f..0.99f) {
                        val rippleRadius = size.minDimension * (0.34f + rp * 0.28f)
                        drawCircle(
                            color = Color(0xFFA78BFA).copy(alpha = (1f - rp) * 0.45f),
                            radius = rippleRadius,
                            style = Stroke(width = 2.5f * (1f - rp * 0.5f)),
                        )
                    }
                }

                Canvas(modifier = Modifier.size(88.dp)) {
                    val strokeWidth = size.minDimension * 0.145f
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    val topLeft = Offset(inset, inset)
                    val sweep = 135f * arcProgress.value
                    val arcBrush = Brush.linearGradient(
                        colors = listOf(Color.White, Color(0xFFDDD6FE)),
                    )

                    // Upper aperture arc
                    drawArc(
                        brush = arcBrush,
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                    // Lower aperture arc
                    drawArc(
                        brush = arcBrush,
                        startAngle = 0f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )

                    // Optically right-shifted rounded play wedge
                    val s = wedgeScale.value
                    if (s > 0.01f) {
                        val cx = size.width * 0.525f
                        val cy = size.height * 0.5f
                        val w = size.minDimension * 0.28f * s
                        val h = size.minDimension * 0.34f * s
                        val path = Path().apply {
                            moveTo(cx - w * 0.45f, cy - h * 0.5f)
                            lineTo(cx + w * 0.58f, cy)
                            lineTo(cx - w * 0.45f, cy + h * 0.5f)
                            close()
                        }
                        drawPath(path = path, color = Color.White)
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkAlpha.value
                    translationY = wordmarkOffsetY.value
                },
            ) {
                Text(
                    text = "KuroFlow",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    ),
                )
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(1.5.dp)
                        .graphicsLayer { scaleX = dividerScaleX.value }
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xFFA78BFA),
                                    Color.Transparent,
                                )
                            )
                        ),
                )
                Text(
                    text = "COMPLEXITY ECOSYSTEM",
                    color = Color.White.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.0.sp,
                        fontSize = 10.sp,
                    ),
                )
            }
        }
    }
}
