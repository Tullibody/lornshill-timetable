package com.example.simplebutton.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Typography
import com.example.simplebutton.wear.R

val WatchPureBlack = Color(0xFF000000)
val WatchSurfaceDark = Color(0xFF0F172A)
val WatchSurfaceCard = Color(0xFF1E293B)
val WatchSurfaceCardElevated = Color(0xFF243044)
val WatchSurfaceHighlight = Color(0xFF334155)
val WatchBorderSubtle = Color(0x2694A3B8)

val WatchCobalt = Color(0xFF3B82F6)
val WatchCobaltDark = Color(0xFF1D4ED8)
val WatchCobaltGlow = Color(0x333B82F6)
val WatchCyan = Color(0xFF38BDF8)
val WatchCyanDark = Color(0xFF0284C7)
val WatchCyanGlow = Color(0x2E38BDF8)
val WatchEmerald = Color(0xFF10B981)
val WatchEmeraldGlow = Color(0x3310B981)
val WatchAmber = Color(0xFFF59E0B)
val WatchAmberGlow = Color(0x33F59E0B)
val WatchPurple = Color(0xFF8B5CF6)
val WatchRose = Color(0xFFF43F5E)

val WatchTextPrimary = Color(0xFFFFFFFF)
val WatchTextSecondary = Color(0xFFCBD5E1)
val WatchTextMuted = Color(0xFF94A3B8)

// Gradients matching mobile app design (Pure AMOLED black canvas)
val WatchHeroGradient = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF071731),
        Color(0xFF0D2854),
        Color(0xFF133C78)
    )
)

val WatchCardGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFF071835),
        Color(0xFF0E2D5E),
        Color(0xFF184589)
    )
)

val WatchActiveCardGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFF081C3D),
        Color(0xFF103670),
        Color(0xFF1D52A0)
    )
)

val WatchButtonGradient = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFF0F2C59),
        Color(0xFF1D4ED8),
        Color(0xFF2563EB)
    )
)

val WatchSubtleCardGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFF0C1322),
        Color(0xFF131F35)
    )
)

val WatchPassedCardGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFF080C14),
        Color(0xFF0D1422)
    )
)

// Custom Modern Typography
val Lexend = FontFamily(
    Font(R.font.lexend_variable, FontWeight.Normal)
)

val Staatliches = FontFamily(
    Font(R.font.staatliches_regular, FontWeight.Normal)
)

val WearTypography = Typography(
    defaultFontFamily = Lexend
)

private val WatchColorPalette = Colors(
    primary = WatchCyan,
    primaryVariant = WatchCobalt,
    secondary = WatchEmerald,
    background = WatchPureBlack,
    surface = WatchSurfaceCard,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = WatchTextPrimary,
    onSurface = WatchTextPrimary,
    onSurfaceVariant = WatchTextSecondary,
    error = WatchRose
)

@Composable
fun LornshillWatchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = WatchColorPalette,
        typography = WearTypography,
        content = content
    )
}
