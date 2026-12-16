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
    val Crimson = Color(0xFFFF5C7A)
    val Amber = Color(0xFFFFC857)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9E9FA4)
    val TextMuted = Color(0xFF6B6D72)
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
