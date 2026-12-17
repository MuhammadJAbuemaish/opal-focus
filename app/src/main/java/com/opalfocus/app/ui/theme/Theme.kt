package com.opalfocus.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.model.AppLanguage

/**
 * Pure OLED Black & Green-Teal Atmospheric Design System for Focus Flow:
 * - Base #000000 pure black with soft radial #1B3A2D top glow (zero navy/blue tint)
 * - Cards #121212 with 1dp 7% white border and 28-36dp corners
 * - Accent Mint #A8F5D0, Streak Amber #FFD66B, Rose Destructive #E8546F / #B84A60 / #FF5C7A
 */
object OpalColors {
    val Background = Color(0xFF000000)
    val TopGlowTeal = Color(0xFF1B3A2D)
    val Surface = Color(0xFF121212)
    val SurfaceElevated = Color(0xFF1A1A1A)
    val SheetSurface = Color(0xFF141414)
    val GlassFill = Color(0x14FFFFFF)
    val CardBorder = Color(0x12FFFFFF) // ~7% white border
    val CircleBtnFill = Color(0x1AFFFFFF) // 10% white fill

    val PrimaryWhite = Color(0xFFFFFFFF)
    val PrimaryOnWhite = Color(0xFF050505)

    val MintSage = Color(0xFFA8F5D0)
    val MintPillBg = Color(0xFF1E3A2F)
    val CyanEmerald = Color(0xFFA8F5D0)
    val ElectricBlue = Color(0xFF6F97AA)
    val Amethyst = Color(0xFFA78BFA)

    // Destructive / Leave / Alert Rose Palette + Strict accent
    val RoseBright = Color(0xFFE8546F)
    val RoseMuted = Color(0xFFB84A60)
    val RoseIcon = Color(0xFFFF5C7A)
    val Crimson = RoseBright
    val Amber = Color(0xFFFFD66B)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8E8E93)
    val TextMuted = Color(0xFF636366)

    val PearlGradientColors = listOf(
        Color(0xFFC9F8D4),
        Color(0xFFD5F9F0),
        Color(0xFFD2ECFF),
        Color(0xFFE7DAFF)
    )
    val CardSurfaceGradient = listOf(Color(0xFF151515), Color(0xFF101010))
    val SheetGlowGradient = listOf(Color(0xFF1B241F), Color(0xFF141414), Color(0xFF111111))
}

object FocusSpacing {
    val Xs: Dp = 6.dp
    val Sm: Dp = 10.dp
    val Md: Dp = 16.dp
    val Lg: Dp = 22.dp
    val Xl: Dp = 28.dp
    val CircleButtonSize: Dp = 56.dp
    val CardCorner: Dp = 28.dp
    val LargeCardCorner: Dp = 36.dp
    val SheetCorner: Dp = 54.dp
}

val FocusShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(28.dp),
    large = RoundedCornerShape(36.dp),
    extraLarge = RoundedCornerShape(54.dp)
)

// Clean geometric Sans typography scale matching Inter / Figtree proportions cleanly on Android
val FocusTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp
    )
)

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
    surfaceContainerLowest = Color(0xFF0A0A0A),
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF161616),
    surfaceContainerHigh = Color(0xFF1C1C1C),
    surfaceContainerHighest = Color(0xFF222222),
    error = OpalColors.RoseBright,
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
            typography = FocusTypography,
            shapes = FocusShapes,
            content = content
        )
    }
}
