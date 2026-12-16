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
 * Exact Opal Android color palette extracted from Opal's dark UI:
 * - Pure OLED Black (#000000)
 * - Charcoal Glass Card (#141615) with hairline border (#262927)
 * - Soft Sage / Pastel Mint (#B8F2D0) for active indicators, progress bars, countdown pills & shields
 * - Crisp Pure White (#FFFFFF) for primary capsule CTA buttons ("Start", "Manage apps")
 */
object OpalColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF131514)
    val SurfaceElevated = Color(0xFF1C1F1D)
    val GlassFill = Color(0x14FFFFFF)
    val CardBorder = Color(0xFF252826)

    val PrimaryWhite = Color(0xFFFFFFFF)
    val PrimaryOnWhite = Color(0xFF050507)

    val MintSage = Color(0xFFB8F2D0)
    val MintPillBg = Color(0xFF1B2B23)
    val CyanEmerald = Color(0xFF9EE8BF)
    val ElectricBlue = Color(0xFF70B8FF)
    val Amethyst = Color(0xFFA78BFA)
    // Harmonious cool Aurora Indigo replacing harsh red across Strict/Hard Mode & Guards
    val Crimson = Color(0xFF9FB8FF)
    val Amber = Color(0xFFE2C887)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9E9FA4)
    val TextMuted = Color(0xFF6B6D72)

    // Signature Opal 3D iridescent & atmospheric gradients
    val PearlGradientColors = listOf(
        Color(0xFFC9F8D4),
        Color(0xFFD5F9F0),
        Color(0xFFD2ECFF),
        Color(0xFFE7DAFF)
    )
    val CardSurfaceGradient = listOf(Color(0xFF191C1B), Color(0xFF101211))
    val SheetGlowGradient = listOf(Color(0xFF212D25), Color(0xFF131614), Color(0xFF0A0C0B))
}

private val OpalDarkScheme = darkColorScheme(
    primary = OpalColors.PrimaryWhite,
    onPrimary = OpalColors.PrimaryOnWhite,
    secondary = OpalColors.MintSage,
    onSecondary = Color.Black,
    tertiary = OpalColors.Amethyst,
    background = OpalColors.Background,
    onBackground = OpalColors.TextPrimary,
    surface = OpalColors.Surface,
    onSurface = OpalColors.TextPrimary,
    surfaceVariant = OpalColors.SurfaceElevated,
    onSurfaceVariant = OpalColors.TextSecondary,
    surfaceContainerLowest = Color(0xFF0A0C0E),
    surfaceContainerLow = Color(0xFF111418),
    surfaceContainer = Color(0xFF15191E),
    surfaceContainerHigh = Color(0xFF1A1F26),
    surfaceContainerHighest = Color(0xFF21262E),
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
