package com.opalfocus.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object OpalColors {
    val Background = Color(0xFF060911)
    val Surface = Color(0xFF0E1525)
    val SurfaceElevated = Color(0xFF162038)
    val CardBorder = Color(0xFF233252)

    val CyanEmerald = Color(0xFF29E6B5)
    val DeepTeal = Color(0xFF0D7D6D)
    val Amethyst = Color(0xFF8B6BFF)
    val Crimson = Color(0xFFFF5A79)
    val Amber = Color(0xFFFFC857)

    val TextPrimary = Color(0xFFF3F7FF)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val OpalDarkScheme = darkColorScheme(
    primary = OpalColors.CyanEmerald,
    onPrimary = Color(0xFF031914),
    secondary = OpalColors.Amethyst,
    onSecondary = Color.White,
    tertiary = OpalColors.Amber,
    background = OpalColors.Background,
    onBackground = OpalColors.TextPrimary,
    surface = OpalColors.Surface,
    onSurface = OpalColors.TextPrimary,
    surfaceVariant = OpalColors.SurfaceElevated,
    onSurfaceVariant = OpalColors.TextSecondary,
    error = OpalColors.Crimson,
    outline = OpalColors.CardBorder
)

@Composable
fun OpalFocusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OpalDarkScheme,
        content = content
    )
}
