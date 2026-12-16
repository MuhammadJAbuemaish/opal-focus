package com.opalfocus.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.opalfocus.app.domain.model.AppLanguage

object OpalColors {
    val Background = Color(0xFF05070C)
    val Surface = Color(0xFF0C1220)
    val SurfaceElevated = Color(0xFF141D33)
    val CardBorder = Color(0xFF1E2B48)

    val CyanEmerald = Color(0xFF2BF0BD)
    val DeepTeal = Color(0xFF0C7B6B)
    val Amethyst = Color(0xFF8C6EFF)
    val Crimson = Color(0xFFFF5A79)
    val Amber = Color(0xFFFFC857)

    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFF9AA8C7)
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
fun OpalFocusTheme(
    language: AppLanguage = AppLanguage.EN,
    content: @Composable () -> Unit
) {
    val strings = stringsFor(language)
    val direction = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides direction
    ) {
        MaterialTheme(
            colorScheme = OpalDarkScheme,
            content = content
        )
    }
}
