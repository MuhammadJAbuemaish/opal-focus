package com.opalfocus.app.ui.screens

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.opalfocus.app.R
import com.opalfocus.app.domain.engine.MilestoneCategory
import com.opalfocus.app.domain.engine.MilestoneDefinition
import com.opalfocus.app.domain.engine.MilestoneEngine
import com.opalfocus.app.domain.engine.MilestoneProgress
import com.opalfocus.app.domain.engine.MilestoneRevealState
import com.opalfocus.app.domain.model.AppLanguage
import com.opalfocus.app.domain.model.DailyStats
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.HapticRampController
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalCircleIconButton
import com.opalfocus.app.ui.components.OpalMilestoneStoneArtwork
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.OpalSafeBottomSheet
import com.opalfocus.app.ui.components.OpalThinProgressBar
import com.opalfocus.app.ui.theme.LocalOpalThemePalette
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import com.opalfocus.app.ui.theme.OpalFocusTheme
import com.opalfocus.app.ui.theme.opalPaletteForStoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fullscreen Focus Flow Milestones & Analytics screen:
 * - Visible bottom navigation bar (via MainActivity SubRoute.MILESTONES)
 * - Clean top bar: 56dp circle back | "MileStones" | collected counter + thin bar | 56dp gear
 * - Glowing ~96dp Flame/Hourglass hero icons with overlaid streak/hours number & matched section titles
 * - Transparent 3-column GemTile grid with 3 states: LOCKED (dimmed + 4dp bar),
 *   EARNED_UNREVEALED ("Tap to reveal" pulsing glow), and REVEALED (plural threshold, no bar)
 * - Fullscreen crack-and-reveal celebration with particle dust, audio chime, haptic burst, and Share
 */
@Composable
fun MilestonesScreen(
    viewModel: OpalViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val s = LocalStrings.current
    val streak by viewModel.currentStreak.collectAsState()
    val todayStats by viewModel.todayStats.collectAsState()
    val weeklyStats by viewModel.weeklyStats.collectAsState()
    val topApps by viewModel.topUsedApps.collectAsState()
    val totalFocusMinutes by viewModel.totalFocusMinutes.collectAsState()
    val todayScreenTimeMin by viewModel.todayScreenTimeMinutes.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val revealedIds by viewModel.revealedMilestones.collectAsState()
    val activeThemeStoneId by viewModel.activeThemeStoneId.collectAsState()

    var editingProfileName by remember { mutableStateOf(false) }
    var draftProfileName by remember(userName) { mutableStateOf(userName) }
    var inspectingStone by remember { mutableStateOf<MilestoneProgress?>(null) }
    var revealingStone by remember { mutableStateOf<MilestoneProgress?>(null) }

    val snapshot = remember(streak, totalFocusMinutes, todayStats.focusMinutes, revealedIds) {
        MilestoneEngine.evaluate(
            streak = streak,
            cumulativeFocusMinutes = totalFocusMinutes,
            todayFocusMinutes = todayStats.focusMinutes,
            revealedIds = revealedIds
        )
    }

    val effectiveStreak = snapshot.effectiveStreak
    val cumulativeFocusMin = snapshot.effectiveFocusMinutes
    val cumulativeHoursInt = snapshot.effectiveHoursInt
    val streakStones = snapshot.streakStones
    val focusHourStones = snapshot.focusHourStones
    val collectedCount = snapshot.collectedCount
    val totalCount = snapshot.totalCount
    val collectedRatio = (collectedCount.toFloat() / totalCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val focusHoursText = String.format(java.util.Locale.US, "%.1f", cumulativeFocusMin / 60f)

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Top Header: Back Circle (56dp) | Title | Collected Counter + Thin Bar | Settings Circle (56dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OpalCircleIconButton(onClick = onBack, size = 56.dp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = s.back,
                            tint = OpalColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = if (s.isArabic) s.milestonesTitle else "MileStones",
                        color = OpalColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (s.isArabic) {
                                "$collectedCount/$totalCount تم جمعها"
                            } else {
                                "$collectedCount/$totalCount collected"
                            },
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(5.dp))
                        OpalThinProgressBar(
                            progress = collectedRatio,
                            fillColor = OpalColors.PrimaryWhite,
                            trackColor = Color(0xFF242424),
                            modifier = Modifier.width(86.dp)
                        )
                    }

                    OpalCircleIconButton(onClick = onOpenSettings, size = 56.dp) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = s.settingsTitle,
                            tint = OpalColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Section 1: Day Streak Hero (~96dp glowing icon with overlaid number + matching Amber titles)
            MilestoneSectionHero(
                isStreak = true,
                valueText = "$effectiveStreak",
                title = if (s.isArabic) "أيام الاستمرار" else "Day Streak",
                subtitle = if (s.isArabic) {
                    "أيام متتالية من التركيز مع Focus Flow"
                } else {
                    "Days in a row you focused with Focus Flow"
                },
                accentColor = OpalColors.Amber
            )

            MilestoneSectionGrid3Col(
                stones = streakStones,
                isArabic = s.isArabic,
                activeThemeStoneId = activeThemeStoneId,
                onSelectStone = { stone ->
                    if (stone.revealState == MilestoneRevealState.EARNED_UNREVEALED) {
                        revealingStone = stone
                    } else {
                        inspectingStone = stone
                    }
                }
            )

            HorizontalDivider(thickness = 1.dp, color = Color.White.copy(alpha = 0.08f))

            // Section 2: Focus Hours Hero (~96dp glowing Hourglass with overlaid number + Mint titles)
            MilestoneSectionHero(
                isStreak = false,
                valueText = "$cumulativeHoursInt",
                title = if (s.isArabic) "ساعات التركيز" else "Focus Hours",
                subtitle = if (s.isArabic) {
                    "إجمالي وقت التركيز مع Focus Flow"
                } else {
                    "Total time spent focusing with Focus Flow"
                },
                accentColor = OpalColors.MintSage
            )

            MilestoneSectionGrid3Col(
                stones = focusHourStones,
                isArabic = s.isArabic,
                activeThemeStoneId = activeThemeStoneId,
                onSelectStone = { stone ->
                    if (stone.revealState == MilestoneRevealState.EARNED_UNREVEALED) {
                        revealingStone = stone
                    } else {
                        inspectingStone = stone
                    }
                }
            )

            HorizontalDivider(thickness = 1.dp, color = Color.White.copy(alpha = 0.08f))

            // Compact Profile Card + Local Analytics
            OpalCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            draftProfileName = userName
                            editingProfileName = true
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = OpalColors.SurfaceElevated,
                            border = BorderStroke(1.5.dp, OpalColors.MintSage.copy(alpha = 0.45f)),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = OpalColors.MintSage,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = userName.ifBlank { if (s.isArabic) "ملف التركيز" else "Focus Profile" },
                                color = OpalColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (s.isArabic) {
                                    "${focusHoursText}س تركيز • سلسلة $effectiveStreak يوم"
                                } else {
                                    "${focusHoursText}h focused • $effectiveStreak day streak"
                                },
                                color = OpalColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                    OpalCircleIconButton(
                        onClick = {
                            draftProfileName = userName
                            editingProfileName = true
                        },
                        size = 42.dp
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = OpalColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Live Screen Time & Focus Analytics Card
            OpalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.avgScreenTimeLabel, color = OpalColors.TextMuted, fontSize = 12.sp, letterSpacing = 0.8.sp)
                    Text(
                        text = if (s.isArabic) "تقييم التركيز ${todayStats.focusScore}%" else "Score ${todayStats.focusScore}%",
                        color = OpalColors.MintSage,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                val stHours = todayScreenTimeMin / 60
                val stRemMin = todayScreenTimeMin % 60
                val stFormatted = if (stHours > 0) "${stHours}h ${stRemMin}m" else "${stRemMin}m"
                Text(
                    text = if (s.isArabic) {
                        "وقت الشاشة اليوم: $stFormatted • تركيز: ${todayStats.focusMinutes}د • وفّرت: ${todayStats.savedMinutes}د"
                    } else {
                        "Today: $stFormatted screen time • ${todayStats.focusMinutes}m focused • ${todayStats.savedMinutes}m saved"
                    },
                    color = OpalColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(14.dp))
                OpalSmoothAreaChart(weeklyStats)
            }

            // Most Used Apps Today
            OpalCard {
                Text(s.mostUsedTodayFallback(), color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                if (topApps.isEmpty()) {
                    Text(s.permUsageSub, color = OpalColors.TextSecondary, fontSize = 13.sp)
                } else {
                    val maxMin = topApps.maxOfOrNull { it.totalMinutes }?.coerceAtLeast(1) ?: 1
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        topApps.take(8).forEach { app ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InstalledAppIcon(
                                    packageName = app.packageName,
                                    fallbackLabel = app.appName,
                                    size = 36.dp,
                                    cornerRadius = 18.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(app.appName, color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text("${app.totalMinutes}m • ${app.openCount}x", color = OpalColors.TextSecondary, fontSize = 13.sp)
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    OpalThinProgressBar(
                                        progress = (app.totalMinutes.toFloat() / maxMin).coerceIn(0.05f, 1f),
                                        fillColor = OpalColors.MintSage,
                                        trackColor = OpalColors.SurfaceElevated,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingProfileName) {
        AlertDialog(
            onDismissRequest = { editingProfileName = false },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (s.isArabic) "تعديل الاسم الشخصي" else "Edit Display Name",
                    color = OpalColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = draftProfileName,
                    onValueChange = { if (it.length <= 40) draftProfileName = it },
                    singleLine = true,
                    placeholder = {
                        Text(if (s.isArabic) "اكتب اسمك الثنائي..." else "Your full name...")
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateUserName(draftProfileName)
                    editingProfileName = false
                }) {
                    Text(s.save, color = OpalColors.MintSage, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingProfileName = false }) {
                    Text(s.cancel, color = OpalColors.TextSecondary)
                }
            }
        )
    }

    revealingStone?.let { stone ->
        MilestoneRevealCelebrationDialog(
            stone = stone,
            isArabic = s.isArabic,
            onRevealedPersist = { viewModel.revealMilestone(stone.definition.id) },
            onDismiss = { revealingStone = null }
        )
    }

    inspectingStone?.let { stone ->
        MilestoneStoneDetailSheet(
            stone = stone,
            isArabic = s.isArabic,
            activeThemeStoneId = activeThemeStoneId,
            onApplyTheme = {
                viewModel.applyMilestoneTheme(stone.definition.id)
                inspectingStone = null
            },
            onDismiss = { inspectingStone = null }
        )
    }
}

@Composable
private fun MilestoneSectionHero(
    isStreak: Boolean,
    valueText: String,
    title: String,
    subtitle: String,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.28f),
                                accentColor.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.52f
                        ),
                        radius = size.minDimension * 0.52f,
                        center = center
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isStreak) Icons.Default.LocalFireDepartment else Icons.Default.HourglassTop,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.42f),
                modifier = Modifier.size(84.dp)
            )
            Text(
                text = valueText,
                style = TextStyle(
                    color = OpalColors.PrimaryWhite,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.85f),
                        offset = Offset(0f, 3f),
                        blurRadius = 10f
                    )
                ),
                maxLines = 1
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = accentColor,
                fontSize = 32.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = accentColor.copy(alpha = 0.85f),
                fontSize = 18.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun MilestoneSectionGrid3Col(
    stones: List<MilestoneProgress>,
    isArabic: Boolean,
    activeThemeStoneId: String? = null,
    onSelectStone: (MilestoneProgress) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        stones.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { stone ->
                    GemTile(
                        stone = stone,
                        isArabic = isArabic,
                        isSelectedTheme = stone.definition.id == activeThemeStoneId,
                        onClick = { onSelectStone(stone) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun GemTile(
    stone: MilestoneProgress,
    isArabic: Boolean = false,
    isSelectedTheme: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRevealed = stone.revealState == MilestoneRevealState.REVEALED
    val isReady = stone.revealState == MilestoneRevealState.EARNED_UNREVEALED
    val isLocked = stone.revealState == MilestoneRevealState.LOCKED

    val animatedRatio by animateFloatAsState(
        targetValue = stone.ratio,
        animationSpec = tween(durationMillis = 550),
        label = "gemRatio_${stone.definition.id}"
    )

    val readyPulse = if (isReady) {
        rememberInfiniteTransition(label = "readyPulse_${stone.definition.id}").animateFloat(
            initialValue = 0.96f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "readyPulseScale"
        ).value
    } else {
        1f
    }

    val gemPalette = opalPaletteForStoneId(stone.definition.id)
    val accent = if (isRevealed) {
        gemPalette.accent
    } else if (stone.definition.category == MilestoneCategory.DAY_STREAK) {
        OpalColors.Amber
    } else {
        OpalColors.MintSage
    }

    val artRes = when {
        isRevealed && stone.definition.category == MilestoneCategory.DAY_STREAK -> R.drawable.milestone_unlocked_amber
        isRevealed -> R.drawable.milestone_unlocked_opal
        stone.definition.variantIndex % 3 == 1 -> R.drawable.milestone_locked_2
        stone.definition.variantIndex % 3 == 2 -> R.drawable.milestone_locked_3
        else -> R.drawable.milestone_locked_1
    }

    val displayLabel = when (stone.revealState) {
        MilestoneRevealState.EARNED_UNREVEALED -> if (isArabic) "اضغط للكشف" else "Tap to reveal"
        MilestoneRevealState.REVEALED -> if (isSelectedTheme) {
            if (isArabic) "✓ مُفعّل" else "✓ Selected"
        } else {
            localizeStoneProgress(stone, isArabic, revealed = true)
        }
        MilestoneRevealState.LOCKED -> localizeStoneProgress(stone, isArabic, revealed = false)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .graphicsLayer {
                alpha = if (isLocked) stone.dimAlpha else 1f
            }
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer {
                    scaleX = readyPulse
                    scaleY = readyPulse
                }
                .drawBehind {
                    if (isRevealed || isReady) {
                        val haloAlpha = if (isSelectedTheme) 0.42f else if (isRevealed) 0.30f else 0.20f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = haloAlpha), Color.Transparent),
                                center = center,
                                radius = size.minDimension * 0.52f
                            ),
                            radius = size.minDimension * 0.52f,
                            center = center
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = artRes),
                contentDescription = stone.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = if (isArabic) stone.definition.titleAr else stone.title,
            color = if (isLocked && stone.ratio <= 0f) OpalColors.TextSecondary else OpalColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(4.dp))

        when (stone.revealState) {
            MilestoneRevealState.LOCKED -> {
                OpalThinProgressBar(
                    progress = animatedRatio,
                    fillColor = accent,
                    trackColor = Color(0xFF202224),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 110.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = displayLabel,
                    color = OpalColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            MilestoneRevealState.EARNED_UNREVEALED -> {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = displayLabel,
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            MilestoneRevealState.REVEALED -> {
                Text(
                    text = displayLabel,
                    color = if (isSelectedTheme) LocalOpalThemePalette.current.accent else accent,
                    fontSize = 12.sp,
                    fontWeight = if (isSelectedTheme) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MilestoneRevealCelebrationDialog(
    stone: MilestoneProgress,
    isArabic: Boolean,
    onRevealedPersist: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hapticRamp = remember(context) { HapticRampController(context) }
    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 45) }.getOrNull()
    }
    var cracked by remember { mutableStateOf(false) }
    val burstProgress = remember { Animatable(0f) }

    DisposableEffect(Unit) {
        onDispose {
            hapticRamp.cancel()
            runCatching { toneGenerator?.release() }
        }
    }

    LaunchedEffect(stone.definition.id) {
        hapticRamp.playConfirmClick()
        delay(220)
        cracked = true
        onRevealedPersist()
        hapticRamp.playConfirmClick()
        runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 180) }
        burstProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
        )
    }

    val gemScale by animateFloatAsState(
        targetValue = if (cracked) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "revealGemScale"
    )

    val accent = if (stone.definition.category == MilestoneCategory.DAY_STREAK) {
        OpalColors.Amber
    } else {
        OpalColors.MintSage
    }
    val stoneName = if (isArabic) stone.definition.titleAr else stone.title
    val earnedLabel = localizeStoneProgress(stone, isArabic, revealed = true)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (cracked) 0.28f else 0.12f),
                                accent.copy(alpha = 0.06f),
                                Color.Black
                            ),
                            center = Offset(size.width / 2f, size.height * 0.40f),
                            radius = size.minDimension * 0.85f
                        )
                    )
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            // Top Close circle button
            OpalCircleIconButton(
                onClick = onDismiss,
                size = 56.dp,
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = if (isArabic) "إغلاق" else "Close",
                    tint = OpalColors.PrimaryWhite,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isArabic) "تم فتح محطة إنجاز جديدة" else "MILESTONE UNLOCKED",
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stoneName,
                        color = OpalColors.PrimaryWhite,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = earnedLabel,
                        color = accent,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Center gem + animated dust particle burst Canvas
                Box(
                    modifier = Modifier.size(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val p = burstProgress.value
                        if (p > 0f && p < 1f) {
                            val particleCount = 28
                            val maxRadius = size.minDimension * 0.48f
                            val fade = (1f - p).coerceIn(0f, 1f)
                            for (i in 0 until particleCount) {
                                val angle = (2.0 * PI * i / particleCount) + (i % 3) * 0.14
                                val dist = maxRadius * (0.28f + 0.72f * p) * (0.75f + (i % 4) * 0.12f)
                                val px = center.x + (cos(angle) * dist).toFloat()
                                val py = center.y + (sin(angle) * dist).toFloat()
                                val radius = (4.dp.toPx() * (1f - p * 0.55f)).coerceAtLeast(1.dp.toPx())
                                drawCircle(
                                    color = if (i % 2 == 0) accent.copy(alpha = fade * 0.9f) else Color.White.copy(alpha = fade * 0.8f),
                                    radius = radius,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.graphicsLayer {
                            scaleX = gemScale
                            scaleY = gemScale
                        }
                    ) {
                        OpalMilestoneStoneArtwork(
                            unlocked = cracked,
                            category = stone.definition.category,
                            variantIndex = stone.definition.variantIndex,
                            size = 200.dp,
                            highlighted = true
                        )
                    }
                }

                AnimatedVisibility(
                    visible = cracked,
                    enter = fadeIn(tween(350)) + scaleIn(initialScale = 0.94f, animationSpec = tween(350))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isArabic) {
                                "أحسنت! أضفت هذه الجوهرة إلى مجموعتك بالالتزام والتركيز المستمر."
                            } else {
                                "You earned this crystal stone through steady focus and consistency."
                            },
                            color = OpalColors.TextSecondary,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(4.dp))

                        OpalCapsuleButton(
                            onClick = {
                                val shareText = if (isArabic) {
                                    "فتحت جوهرة \"$stoneName\" ($earnedLabel) في تطبيق Focus Flow!"
                                } else {
                                    "I just unlocked the \"$stoneName\" milestone ($earnedLabel) in Focus Flow!"
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(
                                            sendIntent,
                                            if (isArabic) "مشاركة الإنجاز" else "Share Milestone"
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isArabic) "مشاركة" else "Share",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OpalOutlinedCapsuleButton(
                            onClick = onDismiss,
                            borderColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isArabic) "متابعة" else "Continue",
                                color = OpalColors.PrimaryWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Opal-exact Auto Fullscreen Milestone Celebration Overlay ("MileStone reached!" -> "TAP TO REVEAL").
 * Automatically pops over Focus Flow when an unrevealed milestone is earned, showing the hovering
 * uncracked stone on its dark rock pedestal flanked by neighbor gems until the user taps to reveal
 * or dismisses/skips cleanly.
 */
@Composable
fun OpalAutoMilestoneCelebrationOverlay(
    stone: MilestoneProgress,
    previousUnlockedStone: MilestoneProgress?,
    nextLockedStone: MilestoneProgress?,
    isArabic: Boolean,
    onRevealedPersist: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hapticRamp = remember(context) { HapticRampController(context) }
    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 45) }.getOrNull()
    }
    var cracked by remember(stone.definition.id) { mutableStateOf(false) }
    var revealing by remember(stone.definition.id) { mutableStateOf(false) }
    val burstProgress = remember(stone.definition.id) { Animatable(0f) }

    DisposableEffect(Unit) {
        onDispose {
            hapticRamp.cancel()
            runCatching { toneGenerator?.release() }
        }
    }

    val accent = if (stone.definition.category == MilestoneCategory.DAY_STREAK) {
        OpalColors.Amber
    } else {
        OpalColors.MintSage
    }
    val stoneName = if (isArabic) stone.definition.titleAr else stone.title
    val earnedLabel = localizeStoneProgress(stone, isArabic, revealed = true)

    val floatTransition = rememberInfiniteTransition(label = "autoMilestoneFloat")
    val hoverOffsetY by floatTransition.animateFloat(
        initialValue = -7f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "milestoneHoverY"
    )
    val hoverSwayDeg by floatTransition.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "milestoneSwayDeg"
    )
    val promptAlpha by floatTransition.animateFloat(
        initialValue = 0.58f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tapToRevealPulse"
    )

    val gemScale by animateFloatAsState(
        targetValue = when {
            cracked -> 1.06f
            revealing -> 0.84f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "autoRevealScale"
    )

    fun triggerReveal() {
        if (cracked || revealing) return
        revealing = true
        hapticRamp.playConfirmClick()
        scope.launch {
            delay(180L)
            cracked = true
            revealing = false
            onRevealedPersist()
            hapticRamp.playConfirmClick()
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 180) }
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(dialogWindow) {
            dialogWindow?.let { win ->
                WindowCompat.setDecorFitsSystemWindows(win, false)
                @Suppress("DEPRECATION")
                win.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                win.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Atmospheric cavern backdrop + spotlight glow
            Image(
                painter = painterResource(id = R.drawable.bg_block_shield),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (cracked) 0.56f else 0.72f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.00f to Color(0xCC040508),
                                0.45f to Color(0x78070910),
                                1.00f to Color(0xEE040507)
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (cracked) accent else Color(0xFF8B99D6)).copy(
                                        alpha = if (cracked) 0.30f else 0.17f
                                    ),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.46f),
                                radius = size.minDimension * 0.75f
                            )
                        )
                    }
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Top Left X Close & Top Right Skip Pill (matches Opal reference)
                OpalCircleIconButton(
                    onClick = onDismiss,
                    size = 48.dp,
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isArabic) "إغلاق" else "Close",
                        tint = OpalColors.PrimaryWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (!cracked) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                    ) {
                        Text(
                            text = if (isArabic) "تخطي" else "Skip",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Upper Headline
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        if (!cracked) {
                            val reachedLine = if (isArabic) {
                                "وصلت لمحطة إنجاز جديدة!\nحافظت على تركيزك لمدة $earnedLabel."
                            } else {
                                "MileStone reached! You\nstayed focused for $earnedLabel."
                            }
                            Text(
                                text = reachedLine,
                                color = Color.White,
                                fontSize = 23.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = if (isArabic) "تم فتح محطة إنجاز جديدة" else "MILESTONE UNLOCKED",
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stoneName,
                                color = OpalColors.PrimaryWhite,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = earnedLabel,
                                color = accent,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Center Stage: Neighbor Peeks + Pedestal Shadow + Floating Tappable Stone + Dust Burst
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = !cracked,
                                onClick = ::triggerReveal
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previousUnlockedStone != null && !cracked) {
                            Box(
                                modifier = Modifier
                                    .offset(x = (-168).dp, y = 10.dp)
                                    .alpha(0.75f)
                            ) {
                                OpalMilestoneStoneArtwork(
                                    unlocked = true,
                                    category = previousUnlockedStone.definition.category,
                                    variantIndex = previousUnlockedStone.definition.variantIndex,
                                    size = 112.dp,
                                    highlighted = false
                                )
                            }
                        }

                        if (nextLockedStone != null && !cracked) {
                            Box(
                                modifier = Modifier
                                    .offset(x = 168.dp, y = 12.dp)
                                    .alpha(0.68f)
                            ) {
                                OpalMilestoneStoneArtwork(
                                    unlocked = false,
                                    category = nextLockedStone.definition.category,
                                    variantIndex = nextLockedStone.definition.variantIndex,
                                    size = 108.dp,
                                    highlighted = false
                                )
                            }
                        }

                        // Dark stone pedestal base under center gem
                        Canvas(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 26.dp)
                                .size(width = 160.dp, height = 38.dp)
                        ) {
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF0A0B0F), Color(0xCC12141A), Color.Transparent),
                                    center = center,
                                    radius = size.width * 0.52f
                                )
                            )
                            drawOval(
                                color = Color(0xFF151821),
                                topLeft = Offset(size.width * 0.25f, size.height * 0.22f),
                                size = androidx.compose.ui.geometry.Size(size.width * 0.50f, size.height * 0.44f)
                            )
                        }

                        // Particle burst on reveal
                        Canvas(modifier = Modifier.size(260.dp)) {
                            val p = burstProgress.value
                            if (p > 0f && p < 1f) {
                                val particleCount = 28
                                val maxRadius = size.minDimension * 0.48f
                                val fade = (1f - p).coerceIn(0f, 1f)
                                for (i in 0 until particleCount) {
                                    val angle = (2.0 * PI * i / particleCount) + (i % 3) * 0.14
                                    val dist = maxRadius * (0.28f + 0.72f * p) * (0.75f + (i % 4) * 0.12f)
                                    val px = center.x + (cos(angle) * dist).toFloat()
                                    val py = center.y + (sin(angle) * dist).toFloat()
                                    val radius = (4.dp.toPx() * (1f - p * 0.55f)).coerceAtLeast(1.dp.toPx())
                                    drawCircle(
                                        color = if (i % 2 == 0) accent.copy(alpha = fade * 0.9f) else Color.White.copy(alpha = fade * 0.8f),
                                        radius = radius,
                                        center = Offset(px, py)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = gemScale
                                scaleY = gemScale
                                translationY = if (cracked) 0f else hoverOffsetY
                                rotationZ = if (cracked) 0f else hoverSwayDeg
                            }
                        ) {
                            OpalMilestoneStoneArtwork(
                                unlocked = cracked,
                                category = stone.definition.category,
                                variantIndex = stone.definition.variantIndex,
                                size = 196.dp,
                                highlighted = true
                            )
                        }
                    }

                    // Bottom Prompt / Post-Reveal Actions
                    if (!cracked) {
                        Text(
                            text = if (isArabic) "اضغط للكشف" else "TAP TO REVEAL",
                            color = Color(0xFFC4CCFF).copy(alpha = promptAlpha),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            modifier = Modifier
                                .clickable(onClick = ::triggerReveal)
                                .padding(horizontal = 24.dp, vertical = 18.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (isArabic) {
                                    "أحسنت! أضفت هذه الجوهرة إلى مجموعتك بالالتزام والتركيز المستمر."
                                } else {
                                    "You earned this crystal stone through steady focus and consistency."
                                },
                                color = OpalColors.TextSecondary,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                textAlign = TextAlign.Center
                            )

                            OpalCapsuleButton(
                                onClick = {
                                    val shareText = if (isArabic) {
                                        "فتحت جوهرة \"$stoneName\" ($earnedLabel) في تطبيق Focus Flow!"
                                    } else {
                                        "I just unlocked the \"$stoneName\" milestone ($earnedLabel) in Focus Flow!"
                                    }
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(
                                                sendIntent,
                                                if (isArabic) "مشاركة الإنجاز" else "Share Milestone"
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isArabic) "مشاركة" else "Share",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OpalOutlinedCapsuleButton(
                                onClick = onDismiss,
                                borderColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isArabic) "متابعة" else "Continue",
                                    color = OpalColors.PrimaryWhite,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneStoneDetailSheet(
    stone: MilestoneProgress,
    isArabic: Boolean,
    activeThemeStoneId: String? = null,
    onApplyTheme: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isRevealed = stone.revealState == MilestoneRevealState.REVEALED
    val isCurrentTheme = activeThemeStoneId == stone.definition.id
    val gemPalette = opalPaletteForStoneId(stone.definition.id)
    val accent = if (isRevealed) {
        gemPalette.accent
    } else if (stone.definition.category == MilestoneCategory.DAY_STREAK) {
        OpalColors.Amber
    } else {
        OpalColors.MintSage
    }
    val stoneName = if (isArabic) stone.definition.titleAr else stone.title
    val headerTitle = if (isArabic) "جوهرة $stoneName" else "$stoneName Gem"
    val remaining = (stone.threshold - stone.currentValue).coerceAtLeast(0)
    val ownedPct = when {
        stone.threshold <= 1 -> 98
        stone.threshold <= 3 -> 95
        stone.threshold <= 7 -> 84
        stone.threshold <= 30 -> 69
        stone.threshold <= 60 -> 51
        stone.threshold <= 100 -> 27
        else -> 9
    }

    val haloPulse = rememberInfiniteTransition(label = "gemDetailHalo")
    val haloScale by haloPulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemHaloScale"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(dialogWindow) {
            dialogWindow?.let { win ->
                WindowCompat.setDecorFitsSystemWindows(win, false)
                @Suppress("DEPRECATION")
                win.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                win.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                (if (isRevealed) gemPalette.topGlow else Color(0xFF1A1E24)).copy(alpha = 0.58f),
                                Color(0xFF07080A),
                                Color.Black
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.44f),
                            radius = size.minDimension * 0.85f
                        )
                    )
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp)
        ) {
            // Top bar: Back left + Share right (on revealed gems)
            OpalCircleIconButton(
                onClick = onDismiss,
                size = 46.dp,
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isArabic) "رجوع" else "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (isRevealed) {
                OpalCircleIconButton(
                    onClick = {
                        val shareTxt = if (isArabic) {
                            "فتحت $headerTitle في تطبيق Focus Flow!"
                        } else {
                            "I earned the $headerTitle milestone in Focus Flow!"
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareTxt)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(sendIntent, if (isArabic) "مشاركة الإنجاز" else "Share Gem")
                            )
                        }
                    },
                    size = 46.dp,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = if (isArabic) "مشاركة" else "Share",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 56.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = headerTitle,
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF121417),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Text(
                            text = if (isArabic) "يمتلكها $ownedPct% من المستخدمين" else "Owned by $ownedPct%",
                            color = if (isRevealed) accent else Color(0xFFAEAEB2),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                // Center Crystal on sculpted dark pedestal with shimmering colored aura
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(0.92f)
                            .height(104.dp)
                    ) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF20242A), Color(0xFF101215), Color.Black),
                                center = Offset(size.width * 0.5f, size.height * 0.55f),
                                radius = size.width * 0.52f
                            )
                        )
                        drawOval(
                            color = Color(0xFF1B1E24),
                            topLeft = Offset(size.width * 0.38f, size.height * 0.10f),
                            size = androidx.compose.ui.geometry.Size(size.width * 0.24f, 20.dp.toPx())
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .padding(bottom = 26.dp)
                            .graphicsLayer {
                                scaleX = haloScale
                                scaleY = haloScale
                            }
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            (if (isRevealed) accent else Color(0xFF6B778D)).copy(alpha = if (isRevealed) 0.42f else 0.16f),
                                            (if (isRevealed) gemPalette.topGlow else Color(0xFF1E2228)).copy(alpha = if (isRevealed) 0.22f else 0.06f),
                                            Color.Transparent
                                        )
                                    ),
                                    radius = size.minDimension * 0.52f
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        OpalMilestoneStoneArtwork(
                            unlocked = isRevealed,
                            category = stone.definition.category,
                            variantIndex = stone.definition.variantIndex,
                            size = 188.dp,
                            highlighted = true
                        )
                    }
                }

                // Bottom Description + Remaining Progress / Apply Theme Button
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (isRevealed) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFFE5E5EA),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isArabic) "تم فتح الجوهرة" else "Revealed gem",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = when (stone.definition.category) {
                                MilestoneCategory.DAY_STREAK -> if (isArabic) {
                                    "وصلت لهذا الإنجاز بعد الالتزام بالتركيز لمدة ${stone.threshold} يوم متتالي."
                                } else {
                                    "You reached this MileStone after staying focused for ${stone.threshold} day(s) in a row."
                                }
                                MilestoneCategory.FOCUS_HOURS -> if (isArabic) {
                                    "وصلت لهذا الإنجاز بعد إتمام ${stone.threshold} ساعة من التركيز التراكمي."
                                } else {
                                    "You reached this MileStone after accumulating ${stone.threshold} total focus hours."
                                }
                            },
                            color = OpalColors.TextSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )

                        if (isCurrentTheme) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF14161A),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) "الثيم الحالي مُفعّل" else "Current Gem",
                                        color = Color(0xFFAEAEB2),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                gemPalette.topGlow,
                                                accent.copy(alpha = 0.72f),
                                                gemPalette.topGlow
                                            )
                                        )
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                    .clickable(onClick = onApplyTheme),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isArabic) "تطبيق ثيم هذه الجوهرة" else "Apply theme",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        val goalLine = when (stone.definition.category) {
                            MilestoneCategory.DAY_STREAK -> if (isArabic) {
                                "تُفتح هذه الجوهرة عند إتمام ${stone.threshold} يوم متتالي.\nمتبقي لك $remaining يوم (${stone.currentValue} من ${stone.threshold} يوم)."
                            } else {
                                "Reach this MileStone when you focus ${stone.threshold} days in a row.\n$remaining day(s) remaining (${stone.currentValue} of ${stone.threshold} days)."
                            }
                            MilestoneCategory.FOCUS_HOURS -> if (isArabic) {
                                "تُفتح هذه الجوهرة عند إتمام ${stone.threshold} ساعة تركيز.\nمتبقي لك $remaining ساعة (${stone.currentValue} من ${stone.threshold} ساعة)."
                            } else {
                                "Reach this MileStone when you complete ${stone.threshold} focus hours.\n$remaining hour(s) remaining (${stone.currentValue} of ${stone.threshold} hours)."
                            }
                        }
                        Text(
                            text = goalLine,
                            color = OpalColors.TextSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )

                        val barLabel = when (stone.definition.category) {
                            MilestoneCategory.DAY_STREAK -> if (isArabic) {
                                "${stone.currentValue} / ${stone.threshold} يوم"
                            } else {
                                "${stone.currentValue} / ${stone.threshold} days"
                            }
                            MilestoneCategory.FOCUS_HOURS -> if (isArabic) {
                                "${stone.currentValue} / ${stone.threshold} ساعة"
                            } else {
                                "${stone.currentValue} / ${stone.threshold} hours"
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF131416))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (stone.ratio > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxWidth(stone.ratio.coerceIn(0.05f, 1f))
                                        .fillMaxHeight()
                                        .background(Color(0xFF2B2E33))
                                )
                            }
                            Text(
                                text = barLabel,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun localizeStoneProgress(
    stone: MilestoneProgress,
    isArabic: Boolean,
    revealed: Boolean
): String {
    if (!isArabic) return stone.progressText
    return if (stone.definition.category == MilestoneCategory.DAY_STREAK) {
        if (revealed) {
            if (stone.threshold == 1) "يوم واحد" else "${stone.threshold} يوم"
        } else {
            "${stone.currentValue}/${stone.threshold} يوم"
        }
    } else {
        if (revealed) {
            "${stone.threshold} ساعة"
        } else {
            "${stone.currentValue}/${stone.threshold} ساعة"
        }
    }
}

@Composable
private fun OpalSmoothAreaChart(stats: List<DailyStats>) {
    val rawPoints = stats.takeLast(7).map { it.focusMinutes.toFloat() }
    val points = if (rawPoints.size >= 2) {
        rawPoints
    } else {
        List(7 - rawPoints.size) { 0f } + rawPoints
    }

    val maxVal = (points.maxOrNull() ?: 0f).coerceAtLeast(30f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)
        val coords = points.mapIndexed { idx, v ->
            val x = idx * stepX
            val ratio = (v / maxVal).coerceIn(0.03f, 0.92f)
            val y = size.height - (ratio * size.height)
            Offset(x, y)
        }

        for (i in 1..3) {
            val y = size.height * (i / 4f)
            drawLine(
                color = Color.White.copy(alpha = 0.06f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val linePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val curr = coords[i]
                val cx = (prev.x + curr.x) / 2f
                cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, size.height)
            lineTo(coords.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(OpalColors.MintSage.copy(alpha = 0.25f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = OpalColors.MintSage.copy(alpha = 0.85f),
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
        )
    }
}

private fun com.opalfocus.app.ui.theme.OpalStrings.mostUsedTodayFallback(): String =
    if (isArabic) "أكثر التطبيقات استخداماً اليوم" else "Most Used Apps Today"

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun GemTileLockedPreview() {
    OpalFocusTheme(AppLanguage.EN) {
        GemTile(
            stone = MilestoneProgress(
                definition = MilestoneDefinition("streak_30", "Radiant", "متألق", MilestoneCategory.DAY_STREAK, 30, 0),
                title = "Radiant",
                currentValue = 12,
                threshold = 30,
                ratio = 0.4f,
                unlocked = false,
                revealState = MilestoneRevealState.LOCKED,
                dimAlpha = 0.85f,
                progressText = "12/30 days"
            ),
            onClick = {},
            modifier = Modifier.width(120.dp)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun GemTileUnrevealedPreview() {
    OpalFocusTheme(AppLanguage.EN) {
        GemTile(
            stone = MilestoneProgress(
                definition = MilestoneDefinition("streak_1", "First", "الأول", MilestoneCategory.DAY_STREAK, 1, 0),
                title = "First",
                currentValue = 1,
                threshold = 1,
                ratio = 1f,
                unlocked = true,
                revealState = MilestoneRevealState.EARNED_UNREVEALED,
                dimAlpha = 1f,
                progressText = "Tap to reveal"
            ),
            onClick = {},
            modifier = Modifier.width(120.dp)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun GemTileRevealedPreview() {
    OpalFocusTheme(AppLanguage.EN) {
        GemTile(
            stone = MilestoneProgress(
                definition = MilestoneDefinition("hours_10", "Driven", "شغوف", MilestoneCategory.FOCUS_HOURS, 10, 0),
                title = "Driven",
                currentValue = 10,
                threshold = 10,
                ratio = 1f,
                unlocked = true,
                revealState = MilestoneRevealState.REVEALED,
                dimAlpha = 1f,
                progressText = "10 hours"
            ),
            onClick = {},
            modifier = Modifier.width(120.dp)
        )
    }
}
