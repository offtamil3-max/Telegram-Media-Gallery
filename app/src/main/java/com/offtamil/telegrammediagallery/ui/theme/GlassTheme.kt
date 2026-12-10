package com.offtamil.telegrammediagallery.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
object GlassPalette {
    val Midnight = Color(0xFF071427)
    val DeepBlue = Color(0xFF0B1F3F)
    val RoyalBlue = Color(0xFF123A73)
    val OceanBlue = Color(0xFF1A5FA8)
    val IceBlue = Color(0xFF8FD3FF)
    val SoftCyan = Color(0xFF7AD7FF)
    val White = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFFF4F8FF)
    val TextSecondary = Color(0xFFB9CBE3)
    val TextMuted = Color(0xFF8FA6C4)
    val Danger = Color(0xFFFF8A9A)

    val GlassSurface = Color(0x26FFFFFF)
    val GlassSurfaceStrong = Color(0x33FFFFFF)
    val GlassSurfaceSoft = Color(0x1AFFFFFF)
    val GlassBorder = Color(0x40BFE3FF)
    val GlassBorderStrong = Color(0x73D9F2FF)
    val GlassHighlight = Color(0x33AEEBFF)
    val NavSelected = Color(0x3329A7FF)
}

@Immutable
data class GlassMetrics(
    val screenPadding: Dp = 16.dp,
    val cardPadding: Dp = 16.dp,
    val smallRadius: Dp = 14.dp,
    val cardRadius: Dp = 22.dp,
    val pillRadius: Dp = 28.dp,
    val iconSize: Dp = 22.dp,
    val borderWidth: Dp = 1.dp,
)

val LocalGlassMetrics = staticCompositionLocalOf { GlassMetrics() }

object GlassBrushes {
    val background = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0A1E3D),
            GlassPalette.Midnight,
            Color(0xFF081A33),
            Color(0xFF0C2A57),
        ),
    )
    val ambientTop = Brush.radialGradient(
        colors = listOf(Color(0x553B8DFF), Color(0x003B8DFF)),
    )
    val ambientBottom = Brush.radialGradient(
        colors = listOf(Color(0x3320D0FF), Color(0x0020D0FF)),
    )
    val glassCard = Brush.linearGradient(
        colors = listOf(Color(0x38FFFFFF), Color(0x14A9D8FF), Color(0x10FFFFFF)),
    )
    val glassButton = Brush.linearGradient(
        colors = listOf(Color(0x663A9DFF), Color(0x3347C2FF)),
    )
}

private val GlassColorScheme: ColorScheme = darkColorScheme(
    primary = GlassPalette.SoftCyan,
    onPrimary = Color(0xFF042033),
    primaryContainer = GlassPalette.RoyalBlue,
    onPrimaryContainer = GlassPalette.TextPrimary,
    secondary = GlassPalette.IceBlue,
    onSecondary = Color(0xFF042033),
    background = GlassPalette.Midnight,
    onBackground = GlassPalette.TextPrimary,
    surface = GlassPalette.DeepBlue,
    onSurface = GlassPalette.TextPrimary,
    surfaceVariant = Color(0xFF16345D),
    onSurfaceVariant = GlassPalette.TextSecondary,
    outline = GlassPalette.GlassBorder,
    error = GlassPalette.Danger,
    onError = Color(0xFF2A0006),
)

@Composable
fun TelegramMediaGalleryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GlassColorScheme,
        typography = Typography(),
        content = content,
    )
}
