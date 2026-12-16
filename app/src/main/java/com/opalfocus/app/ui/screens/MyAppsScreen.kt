package com.opalfocus.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppCategoryBox
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.LockedAppBadge
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalRuleDetailSheet
import com.opalfocus.app.ui.components.OpalEditRuleSheet
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors

/**
 * Exact match to Opal's "Apps" / "My apps" tab:
 * - Blocked apps horizontal padlock circles
 * - Rules section with -> button + 2-column Schedule Rule Boxes ("Work Time", "Weekend Zen")
 * - Apps Category Boxes ("Distracting", "Always allowed", "Daily limits") with 2x2 real app icons
 */
@Composable
fun MyAppsScreen(
    viewModel: OpalViewModel,
    onOpenAllRules: () -> Unit
) {
    val s = LocalStrings.current
    val schedules by viewModel.schedules.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val appLimits by viewModel.appLimits.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()

    var editingGroup by remember { mutableStateOf<AppGroup?>(null) }
    var inspectingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var editingRule by remember { mutableStateOf<ScheduleRule?>(null) }

    val now = System.currentTimeMillis()
    val activeSchedules = schedules.filter {
        it.isEnabled && RuleEvaluator.hasAnyActiveRule(now, null, listOf(it))
    }
    val sessionRunning = activeSession?.let { it.isActive && it.endTimeMillis > now } == true
    val blockedPackages = buildSet {
        if (sessionRunning) activeSession?.targetPackages?.let(::addAll)
        activeSchedules.forEach { addAll(it.targetPackages) }
    }

    val distractingGroup = appGroups.firstOrNull { it.id == "group_social" } ?: appGroups.firstOrNull()
    val videoGroup = appGroups.firstOrNull { it.id == "group_video" }
    val allowedGroup = appGroups.firstOrNull { it.id == "group_always_allowed" } ?: AppGroup(
        id = "group_always_allowed",
        name = s.alwaysAllowedTitle,
        iconKey = "allowed",
        packages = setOf("com.whatsapp", "com.android.dialer")
    )

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = s.appsTitle,
                color = OpalColors.TextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            // Blocked apps section
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = OpalColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(s.blockedAppsHeader, color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }

                if (blockedPackages.isEmpty()) {
                    Text(s.noRulesActive, color = OpalColors.TextMuted, fontSize = 12.sp)
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        blockedPackages.forEach { pkg ->
                            val label = viewModel.repo.usageHelper.getAppLabel(pkg)
                            LockedAppBadge(
                                packageName = pkg,
                                label = label,
                                bottomCaption = s.unblockLabel,
                                onClick = onOpenAllRules
                            )
                        }
                    }
                }
            }

            // Rules section with -> button + 2-column cards
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.rulesHeader, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(OpalColors.SurfaceElevated)
                            .clickable(onClick = onOpenAllRules),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = OpalColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                val pairRows = schedules.chunked(2)
                if (pairRows.isEmpty()) {
                    Text(s.noRulesActive, color = OpalColors.TextMuted, fontSize = 12.sp)
                } else {
                    pairRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { rule ->
                                OpalRuleBoxCard(
                                    rule = rule,
                                    now = now,
                                    onClick = { inspectingRule = rule },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Apps Category Boxes ("Distracting", "Always allowed", "Video & Streaming")
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s.appsSectionHeader, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (distractingGroup != null) {
                        AppCategoryBox(
                            title = s.distractingTitle,
                            subtitle = s.itemsCount(distractingGroup.packages.size),
                            packages = distractingGroup.packages,
                            onClick = { editingGroup = distractingGroup }
                        )
                    }

                    AppCategoryBox(
                        title = s.alwaysAllowedTitle,
                        subtitle = s.itemsCount(allowedGroup.packages.size),
                        packages = allowedGroup.packages,
                        onClick = { editingGroup = allowedGroup }
                    )

                    if (videoGroup != null) {
                        AppCategoryBox(
                            title = videoGroup.name,
                            subtitle = s.itemsCount(videoGroup.packages.size),
                            packages = videoGroup.packages,
                            onClick = { editingGroup = videoGroup }
                        )
                    }

                    AppCategoryBox(
                        title = s.dailyLimitsTitle,
                        subtitle = s.itemsCount(appLimits.size),
                        packages = appLimits.flatMap { it.targetPackages }.toSet(),
                        onClick = onOpenAllRules
                    )
                }
            }
        }
    }

    editingGroup?.let { group ->
        AppPickerDialog(
            title = group.name,
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = group.packages,
            onDismiss = { editingGroup = null },
            onConfirm = { newPkgs ->
                viewModel.saveAppGroup(group.copy(packages = newPkgs))
                editingGroup = null
            }
        )
    }

    inspectingRule?.let { rule ->
        OpalRuleDetailSheet(
            rule = rule,
            onDismiss = { inspectingRule = null },
            onToggleEnabled = { enabled ->
                viewModel.toggleSchedule(rule.id, enabled)
                inspectingRule = null
            },
            onSnoozeOrUnblock = {
                viewModel.repo.snoozeSchedule(rule.name, 5)
                inspectingRule = null
            },
            onEditClick = {
                inspectingRule = null
                editingRule = rule
            }
        )
    }

    editingRule?.let { rule ->
        OpalEditRuleSheet(
            initialRule = rule,
            isNewRule = false,
            installedApps = installedApps,
            appGroups = appGroups,
            onDismiss = { editingRule = null },
            onSave = { updated ->
                viewModel.saveSchedule(updated)
                editingRule = null
            },
            onPauseOrDelete = {
                viewModel.deleteSchedule(rule.id)
                editingRule = null
            }
        )
    }
}

@Composable
private fun OpalRuleBoxCard(
    rule: ScheduleRule,
    now: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val isActiveNow = rule.isEnabled && RuleEvaluator.hasAnyActiveRule(now, null, listOf(rule))
    val nextBoundary = RuleEvaluator.computeNextScheduleTransitionMillis(now, listOf(rule))
    val pillText = when {
        isActiveNow && nextBoundary != null -> {
            val mins = ((nextBoundary - now) / 60_000L).coerceAtLeast(1L)
            if (mins >= 60) "${mins / 60}h ${mins % 60}m left" else "${mins}m left"
        }
        rule.isEnabled && nextBoundary != null -> {
            val hrs = ((nextBoundary - now) / 3_600_000L).coerceAtLeast(1L)
            if (hrs >= 24) "Starts in ${hrs / 24}d" else "Starts in ${hrs}h"
        }
        else -> "Off"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isActiveNow) Color(0xFF17201C) else OpalColors.Surface,
        border = BorderStroke(1.dp, if (isActiveNow) OpalColors.MintSage.copy(alpha = 0.4f) else OpalColors.CardBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = if (rule.isEnabled) OpalColors.MintSage else OpalColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = OpalColors.TextMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = if (isActiveNow) OpalColors.MintSage else OpalColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(14.dp))

            Surface(
                shape = CircleShape,
                color = if (isActiveNow) OpalColors.MintPillBg else OpalColors.SurfaceElevated,
                border = BorderStroke(1.dp, OpalColors.CardBorder)
            ) {
                Text(
                    text = pillText,
                    color = if (isActiveNow) OpalColors.MintSage else OpalColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(12.dp))

            Text(
                text = rule.name,
                color = OpalColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (rule.blockMode == BlockMode.ALLOW_ONLY) {
                    s.selectAppsToAllow(rule.targetPackages.size)
                } else {
                    s.appsBlockedSub(rule.targetPackages.size)
                },
                color = OpalColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}
