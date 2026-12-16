package com.opalfocus.app.ui.screens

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
import com.opalfocus.app.domain.model.DailyStats
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalGemHeroWithPedestal
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors

private data class MilestoneStone(
    val title: String,
    val progressText: String,
    val ratio: Float,
    val unlocked: Boolean
)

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

    // Genuine sequential milestones: Section 1 (5 Focus Streak gems) + Section 2 (5 Focus Hours gems)
    val cumulativeFocusMin = maxOf(totalFocusMinutes, todayStats.focusMinutes)
    val focusHours = cumulativeFocusMin / 60f
    val focusHoursText = String.format(java.util.Locale.US, "%.1f", focusHours)
    val hasStartedFocus = cumulativeFocusMin > 0 || streak > 0 || totalGems > 0

    val stones = listOf(
        MilestoneStone(
            title = "First",
            progressText = if (streak >= 1 || cumulativeFocusMin > 0) "1/1 day" else "0/1 day",
            ratio = if (streak >= 1 || cumulativeFocusMin > 0) 1f else 0f,
            unlocked = streak >= 1 || cumulativeFocusMin > 0
        ),
        MilestoneStone(
            title = "Invested",
            progressText = if (hasStartedFocus) "${streak.coerceAtMost(3)}/3 days" else "0/3 days",
            ratio = if (streak >= 1) (streak / 3f).coerceIn(0f, 1f) else 0f,
            unlocked = streak >= 3
        ),
        MilestoneStone(
            title = "Steadfast",
            progressText = if (streak >= 3) "${streak.coerceAtMost(7)}/7 days" else "0/7 days",
            ratio = if (streak >= 3) (streak / 7f).coerceIn(0f, 1f) else 0f,
            unlocked = streak >= 7
        ),
        MilestoneStone(
            title = "Driven",
            progressText = if (streak >= 7) "${streak.coerceAtMost(14)}/14 days" else "0/14 days",
            ratio = if (streak >= 7) (streak / 14f).coerceIn(0f, 1f) else 0f,
            unlocked = streak >= 14
        ),
        MilestoneStone(
            title = "Persevering",
            progressText = if (streak >= 14) "${streak.coerceAtMost(30)}/30 days" else "0/30 days",
            ratio = if (streak >= 14) (streak / 30f).coerceIn(0f, 1f) else 0f,
            unlocked = streak >= 30
        )
    )

    val focusHourStones = listOf(
        MilestoneStone(
            title = "Focused",
            progressText = if (cumulativeFocusMin > 0) "$focusHoursText/1h" else "0/1h",
            ratio = (cumulativeFocusMin / 60f).coerceIn(0f, 1f),
            unlocked = cumulativeFocusMin >= 60
        ),
        MilestoneStone(
            title = "Dedicated",
            progressText = if (cumulativeFocusMin > 0) "$focusHoursText/10h" else "0/10h",
            ratio = (cumulativeFocusMin / 600f).coerceIn(0f, 1f),
            unlocked = cumulativeFocusMin >= 600
        ),
        MilestoneStone(
            title = "Resolute",
            progressText = if (cumulativeFocusMin > 0) "$focusHoursText/25h" else "0/25h",
            ratio = (cumulativeFocusMin / 1500f).coerceIn(0f, 1f),
            unlocked = cumulativeFocusMin >= 1500
        ),
        MilestoneStone(
            title = "Flow Master",
            progressText = if (cumulativeFocusMin > 0) "$focusHoursText/50h" else "0/50h",
            ratio = (cumulativeFocusMin / 3000f).coerceIn(0f, 1f),
            unlocked = cumulativeFocusMin >= 3000
        ),
        MilestoneStone(
            title = "Zenith",
            progressText = if (cumulativeFocusMin > 0) "$focusHoursText/100h" else "0/100h",
            ratio = (cumulativeFocusMin / 6000f).coerceIn(0f, 1f),
            unlocked = cumulativeFocusMin >= 6000
        )
    )
    val allStones = stones + focusHourStones
    val collectedCount = allStones.count { it.unlocked }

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
                                    text = "$streak",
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
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (stone.unlocked) Color(0xFF151C20) else Color(0xFF121415),
                        border = BorderStroke(
                            1.dp,
                            when {
                                stone.unlocked -> Color(0x5567E8F9)
                                isNextTarget -> OpalColors.CyanEmerald.copy(alpha = 0.38f)
                                else -> OpalColors.CardBorder
                            }
                        ),
                        modifier = Modifier.width(104.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        if (stone.unlocked) listOf(Color(0xFF1A262D), Color(0xFF101316))
                                        else OpalColors.CardSurfaceGradient
                                    )
                                )
                                .padding(horizontal = 10.dp, vertical = 14.dp)
                        ) {
                            if (stone.unlocked) {
                                OpalGemHeroWithPedestal(size = 76.dp)
                            } else {
                                FacetedObsidianStone(size = 76.dp, highlighted = isNextTarget)
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { stone.ratio },
                                color = when {
                                    stone.unlocked -> Color(0xFF67E8F9)
                                    isNextTarget -> OpalColors.CyanEmerald
                                    else -> OpalColors.TextSecondary
                                },
                                trackColor = Color(0xFF20252A),
                                modifier = Modifier
                                    .width(62.dp)
                                    .height(4.dp)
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
            fillHeightFraction = 0.90f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF232624),
                        modifier = Modifier.size(36.dp).clip(CircleShape).clickable { showAllMilestonesSheet = false }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, contentDescription = s.back, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.milestonesTitle, color = OpalColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (s.isArabic) "المكتسب: $collectedCount / ${allStones.size}" else "Collected: $collectedCount / ${allStones.size}",
                            color = OpalColors.MintSage,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.size(36.dp))
                }

                // Section 1: Focus Streak Milestones
                MilestoneSectionGrid(
                    title = if (s.isArabic) "محطات الاستمرار" else "Focus Streak",
                    stones = stones
                )

                // Section 2: Focus Hours Milestones (Invites & Special Gems omitted per request)
                MilestoneSectionGrid(
                    title = if (s.isArabic) "ساعات التركيز" else "Focus Hours",
                    stones = focusHourStones
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun MilestoneSectionGrid(
    title: String,
    stones: List<MilestoneStone>
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            color = OpalColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        stones.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { stone ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (stone.unlocked) Color(0xFF151C20) else Color(0xFF121415),
                        border = BorderStroke(
                            1.dp,
                            if (stone.unlocked) Color(0x5567E8F9) else OpalColors.CardBorder
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            if (stone.unlocked) {
                                OpalGemHeroWithPedestal(size = 70.dp)
                            } else {
                                FacetedObsidianStone(size = 70.dp, highlighted = stone.ratio > 0f)
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { stone.ratio },
                                color = if (stone.unlocked) Color(0xFF67E8F9) else OpalColors.CyanEmerald,
                                trackColor = Color(0xFF20252A),
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stone.title,
                                color = if (stone.unlocked) OpalColors.TextPrimary else OpalColors.TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(stone.progressText, color = OpalColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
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

@Composable
private fun FacetedObsidianStone(size: androidx.compose.ui.unit.Dp, highlighted: Boolean = false) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val outerRock = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.84f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.68f)
            lineTo(w * 0.52f, h * 0.92f)
            lineTo(w * 0.14f, h * 0.72f)
            lineTo(w * 0.16f, h * 0.30f)
            close()
        }
        drawPath(
            path = outerRock,
            brush = Brush.verticalGradient(
                if (highlighted) listOf(Color(0xFF475752), Color(0xFF1E2825), Color(0xFF0E1311))
                else listOf(Color(0xFF3A3E3C), Color(0xFF1A1D1C), Color(0xFF0E100F))
            )
        )
        drawPath(
            path = outerRock,
            color = if (highlighted) OpalColors.CyanEmerald.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
            style = Stroke(width = if (highlighted) 1.8.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawLine(
            color = Color.White.copy(alpha = 0.09f),
            start = Offset(w * 0.50f, h * 0.08f),
            end = Offset(w * 0.44f, h * 0.55f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(w * 0.44f, h * 0.55f),
            end = Offset(w * 0.88f, h * 0.68f),
            strokeWidth = 1.dp.toPx()
        )
    }
}

private fun com.opalfocus.app.ui.theme.OpalStrings.mostUsedTodayFallback(): String =
    if (isArabic) "أكثر التطبيقات استخداماً اليوم" else "Most Used Apps Today"
