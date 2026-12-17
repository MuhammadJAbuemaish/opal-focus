package com.opalfocus.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.engine.MilestoneEngine
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.LockedAppBadge
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalThinProgressBar
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalGemHeroWithPedestal
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors

@Composable
fun HomeScreen(
    viewModel: OpalViewModel,
    onOpenMilestones: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMyApps: () -> Unit,
    onOpenTimer: () -> Unit
) {
    val s = LocalStrings.current
    val activeSession by viewModel.activeSession.collectAsState()
    val schedules by viewModel.schedules.collectAsState()
    val appLimits by viewModel.appLimits.collectAsState()
    val savedSessionRules by viewModel.savedSessionRules.collectAsState()
    val todayStats by viewModel.todayStats.collectAsState()
    val streak by viewModel.currentStreak.collectAsState()
    val totalFocusMinutes by viewModel.totalFocusMinutes.collectAsState()
    val permissions by viewModel.permissionStatus.collectAsState()
    val milestoneSnapshot = remember(streak, totalFocusMinutes, todayStats.focusMinutes) {
        MilestoneEngine.evaluate(streak, totalFocusMinutes, todayStats.focusMinutes)
    }
    val appGroups by viewModel.appGroups.collectAsState()
    val topApps by viewModel.topUsedApps.collectAsState()
    val screenTimeMinutes by viewModel.todayScreenTimeMinutes.collectAsState()

    val now = System.currentTimeMillis()
    val animatedScore by animateIntAsState(
        targetValue = todayStats.focusScore,
        animationSpec = tween(durationMillis = 650),
        label = "homeScoreAnim"
    )
    val animatedScreenTime by animateIntAsState(
        targetValue = screenTimeMinutes,
        animationSpec = tween(durationMillis = 650),
        label = "homeScreenTimeAnim"
    )
    val flamePulse by rememberInfiniteTransition(label = "flamePulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "flameScale"
    )
    val activeSchedules = schedules.filter {
        it.isEnabled && RuleEvaluator.hasAnyActiveRule(now, null, listOf(it))
    }
    val visibleRules = RuleEvaluator.collectVisibleRules(now, activeSession, schedules, appLimits, savedSessionRules)
    val enabledLimitsCount = appLimits.count { it.isEnabled }
    val sessionRunning = activeSession?.let { it.isActive && it.endTimeMillis > now } == true
    val activeRulesCount = activeSchedules.size + enabledLimitsCount + (if (sessionRunning) 1 else 0)

    val blockedPackages = buildSet {
        if (sessionRunning) activeSession?.targetPackages?.let(::addAll)
        activeSchedules.forEach { addAll(it.targetPackages) }
    }

    OpalAuroraBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Header: "Opal" left | Flame + Streak + Pentagon Profile right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Focus Flow",
                        color = OpalColors.TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenMilestones)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = OpalColors.Amber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = milestoneSnapshot.effectiveStreak.toString(),
                                color = OpalColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Faceted Pentagon Profile icon matching Opal (opening Milestones & Settings)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenMilestones),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(34.dp)) {
                                val w = size.width
                                val h = size.height
                                val p = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(w * 0.50f, h * 0.06f)
                                    cubicTo(w * 0.86f, h * 0.14f, w * 0.94f, h * 0.40f, w * 0.86f, h * 0.68f)
                                    cubicTo(w * 0.78f, h * 0.92f, w * 0.58f, h * 0.96f, w * 0.36f, h * 0.92f)
                                    cubicTo(w * 0.14f, h * 0.86f, w * 0.06f, h * 0.60f, w * 0.12f, h * 0.34f)
                                    cubicTo(w * 0.18f, h * 0.12f, w * 0.32f, h * 0.04f, w * 0.50f, h * 0.06f)
                                    close()
                                }
                                drawPath(
                                    path = p,
                                    color = OpalColors.MintPillBg
                                )
                                drawPath(
                                    path = p,
                                    color = OpalColors.MintSage.copy(alpha = 0.88f),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = 2.dp.toPx(),
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                                    )
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = s.milestonesTitle,
                                tint = OpalColors.MintSage,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Setup Alert Banner if permissions missing
                if (!permissions.allRecommendedReady) {
                    OpalCard(
                        borderColor = OpalColors.Amber.copy(alpha = 0.45f),
                        containerColor = Color(0xFF17130A)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = OpalColors.Amber)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.setupBannerTitle, color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(s.setupBannerSub, color = OpalColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OpalCapsuleButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.setupBannerBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Centerpiece: Opal Stone Pedestal + Growing Crystal Gem
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    OpalGemHeroWithPedestal(
                        size = 168.dp,
                        useMilestoneCrystal = true,
                        gemStage = milestoneSnapshot.collectedCount
                    )
                }

                // 3-Column Hero Summary Strip (Score | Screen time | Culprits)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.scoreLabel, color = OpalColors.TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$animatedScore ▾",
                            color = OpalColors.MintSage,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.screenTimeLabel, color = OpalColors.TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = formatHrsMins(animatedScreenTime),
                            color = OpalColors.MintSage,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.culpritsLabel, color = OpalColors.TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        val culprits = topApps.take(3)
                        if (culprits.isEmpty()) {
                            Text("—", color = OpalColors.TextMuted, fontSize = 18.sp)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                culprits.forEach { app ->
                                    InstalledAppIcon(
                                        packageName = app.packageName,
                                        fallbackLabel = app.appName,
                                        size = 24.dp,
                                        cornerRadius = 12.dp
                                    )
                                }
                            }
                        }
                    }
                }

                // Card 1: Screen time > Card (with real app icons & thin mint progress bars)
                OpalCard(
                    modifier = Modifier.clickable(onClick = onOpenMilestones)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.screenTimeLabel, color = OpalColors.TextSecondary, fontSize = 14.sp)
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = OpalColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = formatHrsMins(animatedScreenTime),
                        color = OpalColors.TextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(s.todayLabel, color = OpalColors.TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))

                    if (topApps.isEmpty()) {
                        Text(s.grantUsageHintFallback(), color = OpalColors.TextMuted, fontSize = 12.sp)
                    } else {
                        val maxMins = topApps.maxOfOrNull { it.totalMinutes }?.coerceAtLeast(1) ?: 1
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            topApps.take(5).forEach { app ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    InstalledAppIcon(
                                        packageName = app.packageName,
                                        fallbackLabel = app.appName,
                                        size = 34.dp,
                                        cornerRadius = 17.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.appName,
                                            color = OpalColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(Modifier.height(5.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            OpalThinProgressBar(
                                                progress = (app.totalMinutes.toFloat() / maxMins).coerceIn(0.06f, 1f),
                                                fillColor = OpalColors.MintSage,
                                                trackColor = Color.White.copy(alpha = 0.08f),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = formatHrsMins(app.totalMinutes),
                                                color = OpalColors.TextSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Card 2: First step taken / Focus Streak Card
                OpalCard(
                    modifier = Modifier.clickable(onClick = onOpenMilestones)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.firstStepTitle,
                                color = OpalColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = s.firstStepSub,
                                color = OpalColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.size(64.dp)) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(Color(0x55FFB74D), Color.Transparent),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = size.width / 2f
                                    )
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = OpalColors.Amber,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .scale(flamePulse)
                                )
                                Text(
                                    text = milestoneSnapshot.effectiveStreak.toString(),
                                    color = OpalColors.Amber,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Card 3: My apps > Active Rules + Locked Apps + White "Manage apps" pill
                OpalCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenMyApps),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.navMyApps, color = OpalColors.TextSecondary, fontSize = 14.sp)
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = OpalColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (activeRulesCount > 0) OpalColors.MintSage else OpalColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (activeRulesCount > 0) s.rulesActiveCount(activeRulesCount) else s.noRulesActive,
                            color = OpalColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (visibleRules.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visibleRules.forEach { entry ->
                                val (icon, title, enabled) = when (entry) {
                                    is RuleEvaluator.VisibleRuleEntry.SessionEntry ->
                                        Triple(Icons.Default.Timer, entry.session.name, true)
                                    is RuleEvaluator.VisibleRuleEntry.SavedSessionEntry ->
                                        Triple(Icons.Default.Timer, entry.saved.name, false)
                                    is RuleEvaluator.VisibleRuleEntry.ScheduleEntry ->
                                        Triple(Icons.Default.CalendarMonth, entry.schedule.name, entry.schedule.isEnabled)
                                    is RuleEvaluator.VisibleRuleEntry.LimitEntry -> {
                                        val isOpen = entry.limit.dailyOpenLimit > 0 && entry.limit.dailyTimeLimitMinutes == 0
                                        Triple(if (isOpen) Icons.Default.Lock else Icons.Default.HourglassTop, entry.limit.name, entry.limit.isEnabled)
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (enabled) Color(0xFF1A251F) else Color(0xFF191C1B),
                                    border = BorderStroke(
                                        1.dp,
                                        if (enabled) OpalColors.MintSage.copy(alpha = 0.40f) else OpalColors.CardBorder
                                    ),
                                    modifier = Modifier.clip(CircleShape).clickable(onClick = onOpenMyApps)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (enabled) OpalColors.MintSage else OpalColors.TextMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = title,
                                            color = if (enabled) OpalColors.TextPrimary else OpalColors.TextMuted,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    if (blockedPackages.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            blockedPackages.take(3).forEach { pkg ->
                                val appLabel = viewModel.repo.usageHelper.getAppLabel(pkg)
                                LockedAppBadge(
                                    packageName = pkg,
                                    label = appLabel,
                                    bottomCaption = s.unblockLabel,
                                    onClick = onOpenMyApps
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                    repeat(3) { idx ->
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF1A1D1C)),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            if (idx == 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(bottom = 6.dp)
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .background(OpalColors.TextSecondary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (s.isArabic) "لا توجد تطبيقات محظورة" else "No apps are blocked",
                                    color = OpalColors.TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        OpalCapsuleButton(
                            onClick = onOpenMyApps,
                            modifier = Modifier.height(42.dp)
                        ) {
                            Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.manageAppsBtn, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Floating Pill: "Start to focus" when idle, or blocked-apps status when active (matches Opal 6:49 PM)
            if (activeRulesCount > 0 && blockedPackages.isNotEmpty()) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xEE181B1A),
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 92.dp)
                        .clickable(onClick = onOpenTimer)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val preview = blockedPackages.take(2)
                        preview.forEachIndexed { idx, pkg ->
                            Box(
                                modifier = Modifier
                                    .offset(x = (-4 * idx).dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(OpalColors.MintPillBg),
                                contentAlignment = Alignment.Center
                            ) {
                                InstalledAppIcon(
                                    packageName = pkg,
                                    fallbackLabel = pkg,
                                    size = 20.dp,
                                    cornerRadius = 10.dp
                                )
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        if (blockedPackages.size > 2) {
                            Text(
                                text = "+${blockedPackages.size - 2}",
                                color = OpalColors.TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = s.unblockAppsPill,
                            color = OpalColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = Color(0xEE18211C),
                    border = BorderStroke(1.dp, OpalColors.MintSage.copy(alpha = 0.25f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 92.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenTimer)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (s.isArabic) "ابدأ التركيز" else "Start to focus",
                            color = OpalColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

private fun com.opalfocus.app.ui.theme.OpalStrings.grantUsageHintFallback(): String =
    if (isArabic) "فعّل صلاحية 'الوصول للاستخدام' من الإعدادات لعرض وقت الشاشة."
    else "Enable Usage Access in Settings to track live screen time."

private fun formatHrsMins(mins: Int): String {
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
