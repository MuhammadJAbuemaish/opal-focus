package com.opalfocus.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.opalfocus.app.domain.model.AppLanguage

/**
 * Opal-exact Black Glassmorphism design tokens:
 * - Pure OLED black canvas (#000000 / #050507)
 * - Frosted translucent dark glass surfaces with hairline 10% white border
 * - Crisp Pure White (#FFFFFF) primary capsule actions (never loud green buttons)
 * - Cool grey subtitles (#9E9EA8)
 * - Soft iridescent Cyan/Blue/Amethyst reserved strictly for the Opal Gem & active badges
 */
object OpalColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF101116)
    val SurfaceElevated = Color(0xFF1A1B22)
    val GlassFill = Color(0x14FFFFFF)
    val CardBorder = Color(0x1FFFFFFF)

    // Primary interactive accent is crisp Opal White on pure black, with electric blue/mint only for subtle indicators
    val PrimaryWhite = Color(0xFFFFFFFF)
    val PrimaryOnWhite = Color(0xFF050507)

    val ElectricBlue = Color(0xFF4F8EFF)
    val CyanEmerald = Color(0xFF38E8C6)
    val Amethyst = Color(0xFF9D7BFF)
    val Crimson = Color(0xFFFF5C7A)
    val Amber = Color(0xFFFFC857)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFBCBBC0)
    val TextMuted = Color(0xFF767680)
}

private val OpalDarkScheme = darkColorScheme(
    primary = OpalColors.PrimaryWhite,
    onPrimary = OpalColors.PrimaryOnWhite,
    secondary = OpalColors.ElectricBlue,
    onSecondary = Color.White,
    tertiary = OpalColors.Amethyst,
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
