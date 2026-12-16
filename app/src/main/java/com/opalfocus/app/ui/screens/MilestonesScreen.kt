package com.opalfocus.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.engine.MilestoneCategory
import com.opalfocus.app.domain.engine.MilestoneEngine
import com.opalfocus.app.domain.engine.MilestoneProgress
import com.opalfocus.app.domain.model.DailyStats
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalMilestoneStoneArtwork
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors

/**
 * Exact match to Opal's "Milestones" & Analytics screen (opened from top-right Pentagon icon):
 * - Top bar: Back arrow | "Milestones" | Gear button (opens Settings & Shield)
 * - Horizontal Gem Milestones row ("First", "Invested", "Steadfast", "Driven", "Radiant")
 * - Smooth Area Line Chart ("AVG SCREEN TIME & FOCUS")
 * - Most Used Apps Today with real icons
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
    val totalGems by viewModel.totalGems.collectAsState()
    val totalFocusMinutes by viewModel.totalFocusMinutes.collectAsState()
    val todayScreenTimeMin by viewModel.todayScreenTimeMinutes.collectAsState()
    val userName by viewModel.userName.collectAsState()
    var editingProfileName by remember { mutableStateOf(false) }
    var draftProfileName by remember(userName) { mutableStateOf(userName) }
    var showAllMilestonesSheet by remember { mutableStateOf(false) }
    var inspectingStone by remember { mutableStateOf<MilestoneProgress?>(null) }

    // Authentic Opal Core Milestones: 13 Day Streak stones + 12 Focus Hours stones = 25 total (verified by MilestoneEngineTest)
    val snapshot = remember(streak, totalFocusMinutes, todayStats.focusMinutes) {
        MilestoneEngine.evaluate(
            streak = streak,
            cumulativeFocusMinutes = totalFocusMinutes,
            todayFocusMinutes = todayStats.focusMinutes
        )
    }
    val effectiveStreak = snapshot.effectiveStreak
    val cumulativeFocusMin = snapshot.effectiveFocusMinutes
    val cumulativeHoursInt = snapshot.effectiveHoursInt
    val streakStones = snapshot.streakStones
    val focusHourStones = snapshot.focusHourStones
    val stones = snapshot.summaryStrip
    val allStones = snapshot.allStones
    val collectedCount = snapshot.collectedCount
    val focusHoursText = String.format(java.util.Locale.US, "%.1f", cumulativeFocusMin / 60f)

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top bar: Back | Milestones | Settings Gear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = OpalColors.SurfaceElevated,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(s.milestonesTitle, color = OpalColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }

                Surface(
                    shape = CircleShape,
                    color = OpalColors.SurfaceElevated,
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSettings)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Settings, contentDescription = s.settingsTitle, tint = OpalColors.TextPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Opal-inspired Profile Header: "THE FOCUS COMPANY" badge + Avatar + User's Display Name
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        draftProfileName = userName
                        editingProfileName = true
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "THE FOCUS COMPANY",
                    color = OpalColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = CircleShape,
                    color = OpalColors.SurfaceElevated,
                    border = BorderStroke(1.5.dp, OpalColors.MintSage.copy(alpha = 0.45f)),
                    modifier = Modifier.size(62.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = OpalColors.MintSage,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = userName.ifBlank { if (s.isArabic) "ملف التركيز" else "Focus Profile" },
                        color = OpalColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = OpalColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (s.isArabic) {
                        "اضغط لتخصيص اسمك • إحصائياتك محلية بالكامل"
                    } else {
                        "Tap to personalize name • 100% local profile"
                    },
                    color = OpalColors.MintSage.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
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
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OpalColors.SurfaceElevated,
                        border = BorderStroke(1.dp, OpalColors.CardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.HourglassTop, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
                            Column {
                                Text(
                                    text = "${focusHoursText}h",
                                    color = OpalColors.MintSage,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (s.isArabic) "ساعات التركيز" else "FOCUS HOURS",
                                    color = OpalColors.TextMuted,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OpalColors.SurfaceElevated,
                        border = BorderStroke(1.dp, OpalColors.CardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = OpalColors.Amber, modifier = Modifier.size(22.dp))
                            Column {
                                Text(
                                    text = "$effectiveStreak",
                                    color = OpalColors.Amber,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (s.isArabic) "أيام الاستمرار" else "DAY STREAK",
                                    color = OpalColors.TextMuted,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }
                }
            }

            // Explicit Milestones Section Header + Arrow + Collected Count (matching Opal Pro)
            val firstLockedIndex = stones.indexOfFirst { !it.unlocked }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showAllMilestonesSheet = true }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.milestonesTitle,
                        color = OpalColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1A2220),
                        border = BorderStroke(1.dp, OpalColors.MintSage.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = if (s.isArabic) "تم جمع $collectedCount/${allStones.size}" else "$collectedCount/${allStones.size} Collected",
                            color = OpalColors.MintSage,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = OpalColors.SurfaceElevated,
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = OpalColors.TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                stones.forEachIndexed { idx, stone ->
                    val isNextTarget = idx == firstLockedIndex
                    val smoothRatio by animateFloatAsState(
                        targetValue = stone.ratio,
                        animationSpec = tween(durationMillis = 550),
                        label = "stripRatio_$idx"
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (stone.unlocked) Color(0xFF151C20) else Color(0xFF0A0C0B),
                        border = BorderStroke(
                            1.dp,
                            when {
                                stone.unlocked -> Color(0x5567E8F9)
                                isNextTarget -> OpalColors.CyanEmerald.copy(alpha = 0.38f)
                                else -> OpalColors.CardBorder
                            }
                        ),
                        modifier = Modifier
                            .width(108.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { inspectingStone = stone }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        if (stone.unlocked) listOf(Color(0xFF161E24), Color(0xFF07090B))
                                        else listOf(Color(0xFF111312), Color(0xFF040505))
                                    )
                                )
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        ) {
                            OpalMilestoneStoneArtwork(
                                unlocked = stone.unlocked,
                                category = stone.definition.category,
                                variantIndex = stone.definition.variantIndex,
                                size = 78.dp,
                                highlighted = isNextTarget
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { smoothRatio },
                                color = when {
                                    stone.unlocked -> Color(0xFF67E8F9)
                                    isNextTarget -> OpalColors.CyanEmerald
                                    else -> OpalColors.TextSecondary
                                },
                                trackColor = Color(0xFF20252A),
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(3.5.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stone.title,
                                color = if (stone.unlocked || isNextTarget) OpalColors.TextPrimary else OpalColors.TextMuted,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(stone.progressText, color = OpalColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Live Real Screen Time & Weekly Focus Analytics Card (zero placeholder numbers)
            OpalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.avgScreenTimeLabel, color = OpalColors.TextMuted, fontSize = 11.sp, letterSpacing = 0.8.sp)
                    Text(
                        text = if (s.isArabic) "تقييم التركيز ${todayStats.focusScore}%" else "Score ${todayStats.focusScore}%",
                        color = OpalColors.CyanEmerald,
                        fontSize = 12.sp,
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
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(14.dp))
                OpalSmoothAreaChart(weeklyStats)
            }

            // Most Used Apps Today with real icons
            OpalCard {
                Text(s.mostUsedTodayFallback(), color = OpalColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                if (topApps.isEmpty()) {
                    Text(s.permUsageSub, color = OpalColors.TextMuted, fontSize = 12.sp)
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
                                        Text(app.appName, color = OpalColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text("${app.totalMinutes}m • ${app.openCount}x", color = OpalColors.TextSecondary, fontSize = 12.sp)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { (app.totalMinutes.toFloat() / maxMin).coerceIn(0.05f, 1f) },
                                        color = OpalColors.MintSage,
                                        trackColor = OpalColors.SurfaceElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAllMilestonesSheet) {
        com.opalfocus.app.ui.components.OpalSafeBottomSheet(
            onBackPressed = { showAllMilestonesSheet = false },
            fillHeightFraction = 0.94f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF232624),
                            modifier = Modifier.size(38.dp).clip(CircleShape).clickable { showAllMilestonesSheet = false }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(s.milestonesTitle, color = OpalColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (s.isArabic) "$collectedCount/${allStones.size} تم جمعها" else "$collectedCount/${allStones.size} collected",
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (collectedCount.toFloat() / allStones.size.coerceAtLeast(1)).coerceIn(0.03f, 1f) },
                            color = OpalColors.TextPrimary,
                            trackColor = Color(0xFF232627),
                            modifier = Modifier
                                .width(104.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                // Section 1: Day Streak Milestones (matching Opal 6:40 PM screenshot)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp)) {
                        Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = OpalColors.Amber, modifier = Modifier.size(34.dp))
                        Text("$effectiveStreak", color = OpalColors.Amber, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (s.isArabic) "أيام الاستمرار" else "Day Streak",
                            color = OpalColors.Amber,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (s.isArabic) "أيام متتالية من التركيز مع Focus Flow" else "Days in a row you focused with Focus Flow",
                            color = OpalColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
                MilestoneSectionGrid3Col(
                    stones = streakStones,
                    onSelectStone = { inspectingStone = it }
                )

                // Section 2: Focus Hours Milestones (matching Opal 6:40 PM screenshot)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp)) {
                        Icon(Icons.Default.HourglassTop, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(34.dp))
                        Text("$cumulativeHoursInt", color = OpalColors.MintSage, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (s.isArabic) "ساعات التركيز" else "Focus Hours",
                            color = OpalColors.MintSage,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (s.isArabic) "إجمالي وقت التركيز مع Focus Flow" else "Total time spent focusing with Focus Flow",
                            color = OpalColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
                MilestoneSectionGrid3Col(
                    stones = focusHourStones,
                    onSelectStone = { inspectingStone = it }
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    inspectingStone?.let { stone ->
        MilestoneStoneDetailSheet(
            stone = stone,
            isArabic = s.isArabic,
            onDismiss = { inspectingStone = null }
        )
    }
}

@Composable
private fun MilestoneSectionGrid3Col(
    stones: List<MilestoneProgress>,
    onSelectStone: (MilestoneProgress) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        stones.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { stone ->
                    val animatedRatio by animateFloatAsState(
                        targetValue = stone.ratio,
                        animationSpec = tween(durationMillis = 550),
                        label = "gridStoneRatio_${stone.definition.id}"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectStone(stone) }
                            .padding(vertical = 4.dp)
                    ) {
                        OpalMilestoneStoneArtwork(
                            unlocked = stone.unlocked,
                            category = stone.definition.category,
                            variantIndex = stone.definition.variantIndex,
                            size = 86.dp,
                            highlighted = stone.ratio > 0f && !stone.unlocked
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { animatedRatio },
                            color = when {
                                stone.unlocked && stone.definition.category == MilestoneCategory.DAY_STREAK -> OpalColors.Amber
                                stone.unlocked -> Color(0xFF67E8F9)
                                else -> OpalColors.TextPrimary
                            },
                            trackColor = Color(0xFF1F2224),
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(3.dp)
                                .clip(CircleShape)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stone.title,
                            color = if (stone.unlocked || stone.ratio > 0f) OpalColors.TextPrimary else OpalColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(stone.progressText, color = OpalColors.TextMuted, fontSize = 11.sp, maxLines = 1)
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MilestoneStoneDetailSheet(
    stone: MilestoneProgress,
    isArabic: Boolean,
    onDismiss: () -> Unit
) {
    val pct = (stone.ratio * 100f).toInt().coerceIn(0, 100)
    com.opalfocus.app.ui.components.OpalSafeBottomSheet(
        onBackPressed = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier
                        .size(36.dp)
                        .align(Alignment.CenterStart)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (stone.unlocked) Color(0xFF1A2825) else Color(0xFF1C1F1E),
                    border = BorderStroke(
                        1.dp,
                        if (stone.unlocked) OpalColors.MintSage.copy(alpha = 0.5f) else OpalColors.CardBorder
                    ),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = if (stone.unlocked) {
                            if (isArabic) "مكتمل • جوهرة مضاءة" else "Collected Gem"
                        } else {
                            if (isArabic) "التقدم الحالي $pct%" else "$pct% Progress"
                        },
                        color = if (stone.unlocked) OpalColors.MintSage else OpalColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            OpalMilestoneStoneArtwork(
                unlocked = stone.unlocked,
                category = stone.definition.category,
                variantIndex = stone.definition.variantIndex,
                size = 156.dp,
                highlighted = stone.ratio > 0f
            )

            Text(
                text = stone.title,
                color = OpalColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = stone.progressText,
                color = if (stone.unlocked) OpalColors.MintSage else OpalColors.TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )

            LinearProgressIndicator(
                progress = { stone.ratio },
                color = when {
                    stone.unlocked && stone.definition.category == MilestoneCategory.DAY_STREAK -> OpalColors.Amber
                    stone.unlocked -> Color(0xFF67E8F9)
                    else -> OpalColors.MintSage
                },
                trackColor = Color(0xFF1F2224),
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(6.dp)
                    .clip(CircleShape)
            )

            Text(
                text = when {
                    stone.unlocked -> if (isArabic) "أحسنت! أضفت هذه الجوهرة المميزة إلى مجموعتك باستمرارك." else "Unlocked! You earned this crystal stone through consistent focus."
                    stone.definition.category == MilestoneCategory.DAY_STREAK -> if (isArabic) "أكمل جلسة تركيز يومياً للحفاظ على السلسلة حتى ${stone.threshold} يوم." else "Complete daily focus sessions consecutively to reach ${stone.threshold} days and awaken this stone."
                    else -> if (isArabic) "استمر في جمع دقائق التركيز لتنمو الجوهرة وتُضاء عند ${stone.threshold} ساعة." else "Accumulate ${stone.threshold} total focus hours to transform this stone into a glowing crystal."
                },
                color = OpalColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )

            Spacer(Modifier.height(6.dp))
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

        // Grid lines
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
