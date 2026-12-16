package com.opalfocus.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppIconCluster
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.DifficultySelector
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalEditRuleSheet
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.OpalRuleDetailSheet
import com.opalfocus.app.ui.components.PinVerifyDialog
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import java.util.UUID

/**
 * Exact match to Opal's dedicated "<- Rules +" screen (opened via the -> arrow in My apps):
 * - Top bar: Back circular button | "Rules" | + circular button
 * - 2-column grid of Rule Boxes ("Work Time", "Weekend Zen", plus custom rules)
 * - Tapping any Rule Box opens OpalRuleDetailSheet -> Edit Rule Sheet
 * - Second tab for Daily App Time & Open Limits
 */
@Composable
fun RulesScreen(
    viewModel: OpalViewModel,
    onBack: () -> Unit = {}
) {
    val s = LocalStrings.current
    val schedules by viewModel.schedules.collectAsState()
    val appLimits by viewModel.appLimits.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val config by viewModel.protectionConfig.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var inspectingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var editingRulePair by remember { mutableStateOf<Pair<ScheduleRule, Boolean>?>(null) }
    var showCreateLimit by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val now = System.currentTimeMillis()
    val strictLockNow = RuleEvaluator.hasActiveStrictLock(now, activeSession, schedules)

    fun runGuarded(action: () -> Unit) {
        val pin = config.pinCode
        if (!pin.isNullOrBlank()) {
            pendingPinAction = action
        } else {
            action()
        }
    }

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp)
        ) {
            // Top bar: <- | Rules | +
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
                    Text(s.rulesHeader, color = OpalColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }

                Surface(
                    shape = CircleShape,
                    color = OpalColors.SurfaceElevated,
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (selectedTab == 0) {
                                val defaultPkgs = appGroups.firstOrNull()?.packages ?: emptySet()
                                editingRulePair = ScheduleRule(
                                    id = UUID.randomUUID().toString(),
                                    name = "Focus Rule",
                                    blockMode = BlockMode.BLOCK_LIST,
                                    targetPackages = defaultPkgs,
                                    difficulty = DifficultyLevel.DEEP_FOCUS,
                                    startMinuteOfDay = 9 * 60,
                                    endMinuteOfDay = 17 * 60,
                                    daysOfWeek = setOf(1, 2, 3, 4, 5),
                                    isEnabled = true
                                ) to true
                            } else {
                                showCreateLimit = true
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(22.dp))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = OpalColors.Surface,
                contentColor = OpalColors.PrimaryWhite
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.tabSchedules) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(s.tabLimits) })
            }
            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    schedules.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { rule ->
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
                                    else -> "Paused"
                                }
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = if (isActiveNow) Color(0xFF17201C) else OpalColors.Surface,
                                    border = BorderStroke(1.dp, if (isActiveNow) OpalColors.MintSage.copy(alpha = 0.4f) else OpalColors.CardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { inspectingRule = rule }
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = if (rule.isEnabled) OpalColors.MintSage else OpalColors.TextMuted, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = OpalColors.TextMuted, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Icon(Icons.Default.Shield, contentDescription = null, tint = if (isActiveNow) OpalColors.MintSage else OpalColors.TextMuted, modifier = Modifier.size(20.dp))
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
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        Text(rule.name, color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(4.dp))
                                        Text(s.appsBlockedSub(rule.targetPackages.size), color = OpalColors.TextSecondary, fontSize = 12.sp)
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    appLimits.forEach { limit ->
                        OpalCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(limit.name, color = OpalColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    val timeTxt = if (limit.dailyTimeLimitMinutes > 0) "${limit.dailyTimeLimitMinutes} min/day" else "No time cap"
                                    val openTxt = if (limit.dailyOpenLimit > 0) "${limit.dailyOpenLimit} opens/day" else "Unlimited opens"
                                    Text("$timeTxt • $openTxt", color = OpalColors.TextSecondary, fontSize = 12.sp)
                                    Spacer(Modifier.height(8.dp))
                                    AppIconCluster(packages = limit.targetPackages, maxVisible = 6)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = limit.isEnabled,
                                        onCheckedChange = { next -> runGuarded { viewModel.toggleAppLimit(limit.id, next) } },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.Black,
                                            checkedTrackColor = OpalColors.PrimaryWhite
                                        )
                                    )
                                    IconButton(onClick = { runGuarded { viewModel.deleteAppLimit(limit.id) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = OpalColors.TextMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingRule?.let { rule ->
        OpalRuleDetailSheet(
            rule = rule,
            onDismiss = { inspectingRule = null },
            onToggleEnabled = { enabled ->
                runGuarded { viewModel.toggleSchedule(rule.id, enabled) }
                inspectingRule = null
            },
            onSnoozeOrUnblock = {
                viewModel.repo.snoozeSchedule(rule.name, 5)
                inspectingRule = null
            },
            onEditClick = {
                inspectingRule = null
                editingRulePair = rule to false
            }
        )
    }

    editingRulePair?.let { (rule, isNew) ->
        val lockedByStrict = !isNew && rule.isEnabled && rule.difficulty == DifficultyLevel.DEEP_FOCUS && strictLockNow
        OpalEditRuleSheet(
            initialRule = rule,
            isNewRule = isNew,
            installedApps = installedApps,
            appGroups = appGroups,
            onDismiss = { editingRulePair = null },
            onSave = { updated ->
                runGuarded { viewModel.saveSchedule(updated) }
                editingRulePair = null
            },
            onPauseOrDelete = if (!lockedByStrict) {
                {
                    runGuarded { viewModel.deleteSchedule(rule.id) }
                    editingRulePair = null
                }
            } else null
        )
    }

    if (showCreateLimit) {
        CreateAppLimitDialog(
            installedApps = installedApps,
            appGroups = appGroups,
            onDismiss = { showCreateLimit = false },
            onSave = { limit ->
                viewModel.saveAppLimit(limit)
                showCreateLimit = false
            }
        )
    }

    pendingPinAction?.let { action ->
        PinVerifyDialog(
            title = "PIN",
            expectedPin = config.pinCode.orEmpty(),
            onDismiss = { pendingPinAction = null },
            onVerified = {
                pendingPinAction = null
                action()
            }
        )
    }
}

@Composable
private fun CreateAppLimitDialog(
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    appGroups: List<AppGroup>,
    onDismiss: () -> Unit,
    onSave: (AppLimitRule) -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf("Social Cap") }
    var timeLimitMin by remember { mutableIntStateOf(30) }
    var openLimit by remember { mutableIntStateOf(8) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.DEEP_FOCUS) }
    var packages by remember { mutableStateOf(appGroups.firstOrNull()?.packages ?: emptySet()) }
    var showPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpalColors.Surface,
        title = { Text(s.newLimitBox, color = OpalColors.TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.sessionNameLabel) }, singleLine = true)

                Text("Daily Time: $timeLimitMin min", color = OpalColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 15, 30, 60).forEach { m ->
                        FilterChip(selected = timeLimitMin == m, onClick = { timeLimitMin = m }, label = { Text("${m}m") })
                    }
                }

                Text("Daily Opens: $openLimit", color = OpalColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 5, 10, 20).forEach { o ->
                        FilterChip(selected = openLimit == o, onClick = { openLimit = o }, label = { Text("$o") })
                    }
                }

                OpalOutlinedCapsuleButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Apps (${packages.size})")
                }
                DifficultySelector(selected = difficulty, onSelect = { difficulty = it })
            }
        },
        confirmButton = {
            OpalCapsuleButton(
                onClick = {
                    onSave(
                        AppLimitRule(
                            id = UUID.randomUUID().toString(),
                            name = name.ifBlank { "App Limit" },
                            targetPackages = packages,
                            dailyTimeLimitMinutes = timeLimitMin,
                            dailyOpenLimit = openLimit,
                            difficulty = difficulty,
                            isEnabled = true
                        )
                    )
                },
                enabled = packages.isNotEmpty() && (timeLimitMin > 0 || openLimit > 0),
                modifier = Modifier.height(42.dp)
            ) {
                Text(s.save, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel, color = OpalColors.TextSecondary) }
        }
    )

    if (showPicker) {
        AppPickerDialog(
            title = s.newLimitBox,
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = packages,
            onDismiss = { showPicker = false },
            onConfirm = {
                packages = it
                showPicker = false
            }
        )
    }
}
