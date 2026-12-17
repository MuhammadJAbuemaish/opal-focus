package com.opalfocus.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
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

    // Pixel-sampled Opal Rule Card & Countdown Pill tokens (from reference screenshot)
    val RuleCardBase = Color(0xFF0D0D0D)
    val RuleCardActiveGlowPeak = Color(0xFF2C403F)
    val RuleCardActiveGlowMid = Color(0xFF1E2726)
    val RuleCardActiveGlowEdge = Color(0xFF141819)
    val RuleCardInactiveGlowPeak = Color(0xFF192120)
    val RuleCardInactiveGlowMid = Color(0xFF121515)
    val RuleCardActiveBorderTop = Color(0xFF323C3E)
    val RuleCardInactiveBorderTop = Color(0xFF28292B)
    val RuleCardBorderBottom = Color(0xFF171717)
    val RuleIconMint = Color(0xFFC8F5D4)
    val RuleShieldGlow = Color(0xFFB0FEE6)
    val RuleIconDim = Color(0xFF6C6C6E)
    val RulePillActiveFill = Color(0xFF5C7356)
    val RulePillActiveFillSoft = Color(0xFF405C36)
    val RulePillActiveTrack = Color(0xFF1E2622)
    val RulePillInactiveTrack = Color(0xFF131515)
    val RuleDetailGrey = Color(0xFF8E8E93)
}

data class OpalThemePalette(
    val id: String?,
    val nameEn: String,
    val nameAr: String,
    val topGlow: Color,
    val accent: Color,
    val surfaceGlow: Color
)

private val DefaultOpalPalette = OpalThemePalette(
    id = null,
    nameEn = "Default Emerald",
    nameAr = "الافتراضي (الزمردي)",
    topGlow = OpalColors.TopGlowTeal,
    accent = OpalColors.MintSage,
    surfaceGlow = Color(0xFF18241E)
)

val LocalOpalThemePalette = staticCompositionLocalOf { DefaultOpalPalette }

fun opalPaletteForStoneId(stoneId: String?): OpalThemePalette = when (stoneId) {
    "streak_1" -> OpalThemePalette("streak_1", "First Amber", "عنبر البداية", Color(0xFF473014), Color(0xFFFFD66B), Color(0xFF281D0F))
    "streak_3" -> OpalThemePalette("streak_3", "Invested Gold", "ذهبي دافئ", Color(0xFF4D3410), Color(0xFFFFC14D), Color(0xFF2B200E))
    "streak_7" -> OpalThemePalette("streak_7", "Steadfast Coral", "مرجاني دافئ", Color(0xFF4B211E), Color(0xFFFF8F7A), Color(0xFF291413))
    "streak_30" -> OpalThemePalette("streak_30", "Radiant Solar", "شعاع الشمس", Color(0xFF4A2E14), Color(0xFFFFB259), Color(0xFF281A0E))
    "streak_60" -> OpalThemePalette("streak_60", "Prismatic Rose", "منشور وردي", Color(0xFF451E31), Color(0xFFFF88B8), Color(0xFF26121C))
    "streak_90" -> OpalThemePalette("streak_90", "Legendary Ruby", "ياقوت أسطوري", Color(0xFF4B1622), Color(0xFFFF6B8B), Color(0xFF2A0E14))
    "streak_100" -> OpalThemePalette("streak_100", "Consistent Bronze", "برونز ثابت", Color(0xFF422A1B), Color(0xFFE6A57E), Color(0xFF241812))
    "streak_150" -> OpalThemePalette("streak_150", "Disciplined Crimson", "قرمزي منضبط", Color(0xFF49181D), Color(0xFFFF7582), Color(0xFF281013))
    "streak_200" -> OpalThemePalette("streak_200", "Intentional Peach", "خوخي واعي", Color(0xFF48291C), Color(0xFFFFAD87), Color(0xFF261712))
    "streak_300" -> OpalThemePalette("streak_300", "Dedicated Magenta", "أرجواني متفاني", Color(0xFF3E1C47), Color(0xFFE28CFF), Color(0xFF221128))
    "streak_365" -> OpalThemePalette("streak_365", "Tenacious Citrine", "سترين صلب", Color(0xFF463B14), Color(0xFFF5E06B), Color(0xFF25200E))
    "streak_500" -> OpalThemePalette("streak_500", "Transcendent Pearl", "لؤلؤي متجاوز", Color(0xFF2D3048), Color(0xFFC9D4FF), Color(0xFF1A1C28))
    "streak_1000" -> OpalThemePalette("streak_1000", "Immortal Diamond", "ماس خالد", Color(0xFF2E3C42), Color(0xFFE5FAFF), Color(0xFF1B2326))
    "hours_10" -> OpalThemePalette("hours_10", "Driven Jade", "يشم شغوف", Color(0xFF153D2C), Color(0xFF8EF5BE), Color(0xFF10241B))
    "hours_24" -> OpalThemePalette("hours_24", "Persevering Teal", "فيروزي مثابر", Color(0xFF123B40), Color(0xFF7AF2EE), Color(0xFF0E2326))
    "hours_50" -> OpalThemePalette("hours_50", "Determined Turquoise", "تركواز عازم", Color(0xFF113847), Color(0xFF74E0FF), Color(0xFF0E2028))
    "hours_100" -> OpalThemePalette("hours_100", "Diligent Azure", "أزرق سماوي", Color(0xFF163252), Color(0xFF86BFFF), Color(0xFF101D2E))
    "hours_250" -> OpalThemePalette("hours_250", "Resolute Indigo", "نيلي حازم", Color(0xFF1F2754), Color(0xFF9EA8FF), Color(0xFF13182E))
    "hours_500" -> OpalThemePalette("hours_500", "Dutiful Violet", "بنفسجي ملتزم", Color(0xFF2E1E52), Color(0xFFC19EFF), Color(0xFF1A122C))
    "hours_1000" -> OpalThemePalette("hours_1000", "Devoted Amethyst", "جمشت مخلص", Color(0xFF391D4D), Color(0xFFD69BFF), Color(0xFF20122A))
    "hours_2000" -> OpalThemePalette("hours_2000", "Empowered Aurora", "شفق ممكن", Color(0xFF18403A), Color(0xFF96FFE6), Color(0xFF112622))
    "hours_3000" -> OpalThemePalette("hours_3000", "Awakened Prism", "موشور مستنير", Color(0xFF23384D), Color(0xFFB3E5FF), Color(0xFF141F2B))
    "hours_5000" -> OpalThemePalette("hours_5000", "Mythical Starlight", "نجمي ملحمي", Color(0xFF29264E), Color(0xFFD4CCFF), Color(0xFF17152B))
    "hours_8760" -> OpalThemePalette("hours_8760", "Full Year Nebula", "سديم العام", Color(0xFF1C3A45), Color(0xFFA8F5FF), Color(0xFF122126))
    "hours_10000" -> OpalThemePalette("hours_10000", "Masterful Opal", "أوبال متقن", Color(0xFF244038), Color(0xFFD0FFE8), Color(0xFF152520))
    else -> DefaultOpalPalette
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
    themeStoneId: String? = null,
    content: @Composable () -> Unit
) {
    val strings = stringsFor(language)
    val direction = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    val palette = opalPaletteForStoneId(themeStoneId)
    val themedScheme = OpalDarkScheme.copy(
        secondary = palette.accent,
        surfaceContainerLow = palette.surfaceGlow
    )
    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides direction,
        LocalOpalThemePalette provides palette
    ) {
        MaterialTheme(
            colorScheme = themedScheme,
            typography = FocusTypography,
            shapes = FocusShapes,
            content = content
        )
    }
}
