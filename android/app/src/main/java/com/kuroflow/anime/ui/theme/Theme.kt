package com.kuroflow.anime.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ThemeGradientConfig(
    val enabled: Boolean = false,
    val stops: List<Color> = listOf(Color(0xFF5B4CE6), Color(0xFF06B6D4)),
    val angleDegrees: Float = 135f,
) {
    fun toBrush(widthPx: Float = 900f, heightPx: Float = 360f, shiftPhase: Float = 0f): Brush {
        val safeStops = if (stops.size >= 2) stops else listOf(Color(0xFF5B4CE6), Color(0xFF06B6D4))
        val rad = (angleDegrees + shiftPhase * 28f) * (PI / 180.0)
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        val cx = widthPx / 2f + (shiftPhase - 0.5f) * widthPx * 0.28f
        val cy = heightPx / 2f
        val half = kotlin.math.max(widthPx, heightPx) / 2f
        return Brush.linearGradient(
            colors = safeStops,
            start = Offset(cx - dx * half, cy - dy * half),
            end = Offset(cx + dx * half, cy + dy * half),
        )
    }
}

val LocalThemeGradient = staticCompositionLocalOf { ThemeGradientConfig() }

@Composable
fun rememberAnimatedThemeBrush(widthPx: Float = 900f, heightPx: Float = 260f): Brush? {
    val cfg = LocalThemeGradient.current
    if (!cfg.enabled) return null
    val inf = rememberInfiniteTransition(label = "themeGradShift")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "themeGradPhase",
    )
    return cfg.toBrush(widthPx = widthPx, heightPx = heightPx, shiftPhase = phase)
}

private val KuroDarkScheme = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF1E0B4B),
    primaryContainer = Color(0xFF2D1F5A),
    onPrimaryContainer = Color(0xFFE9D5FF),
    secondary = Color(0xFF6DD5FA),
    onSecondary = Color(0xFF003546),
    secondaryContainer = Color(0xFF0F3D4E),
    onSecondaryContainer = Color(0xFFB8ECFF),
    tertiary = Color(0xFFF472B6),
    background = Color(0xFF0E0E12),
    surface = Color(0xFF15151B),
    surfaceContainerLowest = Color(0xFF0B0B0F),
    surfaceContainer = Color(0xFF1A1A22),
    surfaceContainerHigh = Color(0xFF22222D),
    surfaceContainerHighest = Color(0xFF2A2A37),
)

private val KuroLightScheme = lightColorScheme(
    primary = Color(0xFF5B4CE6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5E0FF),
    onPrimaryContainer = Color(0xFF1A0F66),
    secondary = Color(0xFF0891B2),
    tertiary = Color(0xFFDB2777),
)

private fun customDarkScheme(primary: Color, secondary: Color, accent: Color) = darkColorScheme(
    primary = primary,
    onPrimary = if (primary.luminance() > 0.48f) Color(0xFF0B1018) else Color.White,
    primaryContainer = lerp(Color(0xFF121722), primary, 0.28f),
    onPrimaryContainer = lerp(primary, Color.White, 0.72f),
    secondary = secondary,
    onSecondary = if (secondary.luminance() > 0.48f) Color(0xFF06161B) else Color.White,
    secondaryContainer = lerp(Color(0xFF121722), secondary, 0.26f),
    onSecondaryContainer = lerp(secondary, Color.White, 0.72f),
    tertiary = accent,
    onTertiary = if (accent.luminance() > 0.48f) Color(0xFF150A22) else Color.White,
    tertiaryContainer = lerp(Color(0xFF121722), accent, 0.28f),
    onTertiaryContainer = lerp(accent, Color.White, 0.74f),
    background = lerp(Color(0xFF0B0E14), primary, 0.04f),
    onBackground = Color(0xFFE8EEF7),
    surface = lerp(Color(0xFF131822), primary, 0.06f),
    onSurface = Color(0xFFE8EEF7),
    surfaceContainerLowest = lerp(Color(0xFF090B10), primary, 0.03f),
    surfaceContainer = lerp(Color(0xFF181E2A), secondary, 0.07f),
    surfaceContainerHigh = lerp(Color(0xFF202837), accent, 0.08f),
    surfaceContainerHighest = lerp(Color(0xFF273042), accent, 0.11f),
    surfaceVariant = lerp(Color(0xFF222B3B), secondary, 0.09f),
    onSurfaceVariant = Color(0xFFA8B5CA),
    outline = lerp(Color(0xFF4B5A73), secondary, 0.30f),
    outlineVariant = lerp(Color(0xFF263042), primary, 0.20f),
    surfaceTint = primary,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KuroFlowTheme(
    themeMode: String = "dynamic",
    customPrimary: Color = Color(0xFF5B4CE6),
    customSecondary: Color = Color(0xFF6DD5FA),
    customAccent: Color = Color(0xFFC084FC),
    gradientEnabled: Boolean = false,
    gradientStops: List<Color> = listOf(customPrimary, customSecondary, customAccent),
    gradientAngle: Float = 135f,
    seedColorOverride: Color? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        "dark", "custom" -> true
        "light" -> false
        else -> systemDark
    }

    val baseScheme: ColorScheme = when (themeMode) {
        "custom" -> customDarkScheme(customPrimary, customSecondary, customAccent)
        "dark" -> KuroDarkScheme
        "light" -> KuroLightScheme
        else -> if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }

    val targetPrimary = seedColorOverride ?: baseScheme.primary
    val animatedPrimary by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "seed-primary",
    )
    val animatedContainer by animateColorAsState(
        targetValue = if (seedColorOverride != null) {
            lerp(baseScheme.surfaceContainer, seedColorOverride, if (useDark) 0.28f else 0.16f)
        } else {
            baseScheme.primaryContainer
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "seed-container",
    )
    val animatedSurfaceLowest by animateColorAsState(
        targetValue = if (seedColorOverride != null) {
            lerp(baseScheme.surfaceContainerLowest, seedColorOverride, if (useDark) 0.08f else 0.04f)
        } else {
            baseScheme.surfaceContainerLowest
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "seed-surface-lowest",
    )

    val colorScheme = baseScheme.copy(
        primary = animatedPrimary,
        primaryContainer = animatedContainer,
        surfaceContainerLowest = animatedSurfaceLowest,
    )

    val resolvedGradient = if (themeMode == "custom" && gradientEnabled) {
        ThemeGradientConfig(
            enabled = true,
            stops = if (gradientStops.size >= 2) gradientStops else listOf(customPrimary, customSecondary, customAccent),
            angleDegrees = gradientAngle,
        )
    } else {
        ThemeGradientConfig(
            enabled = false,
            stops = listOf(colorScheme.primary, colorScheme.secondary, colorScheme.tertiary),
            angleDegrees = gradientAngle,
        )
    }

    CompositionLocalProvider(LocalThemeGradient provides resolvedGradient) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}
