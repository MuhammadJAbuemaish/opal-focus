package com.opalfocus.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.PillBadge
import com.opalfocus.app.ui.components.PinVerifyDialog
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(viewModel: OpalViewModel) {
    val s = LocalStrings.current
    val schedules by viewModel.schedules.collectAsState()
    val appLimits by viewModel.appLimits.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val config by viewModel.protectionConfig.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateSchedule by remember { mutableStateOf(false) }
    var showCreateLimit by remember { mutableStateOf(false) }
    var showCreateGroup by remember { mutableStateOf(false) }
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

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> showCreateSchedule = true
                        1 -> showCreateLimit = true
                        else -> showCreateGroup = true
                    }
                },
                shape = CircleShape,
                containerColor = OpalColors.PrimaryWhite,
                contentColor = Color.Black,
                modifier = Modifier.padding(bottom = 86.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
            }
        }
    ) { padding ->
        OpalAuroraBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = s.blocksTitle,
                    color = OpalColors.TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = s.blocksSubtitle,
                    color = OpalColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(14.dp))

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = OpalColors.Surface,
                    contentColor = OpalColors.PrimaryWhite
                ) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.tabSchedules) })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(s.tabLimits) })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(s.tabGroups) })
                }
                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            Text(s.quickTemplatesTitle, color = OpalColors.TextSecondary, fontSize = 12.sp)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val defaultSocial = appGroups.firstOrNull()?.packages ?: emptySet()
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.saveSchedule(
                                            ScheduleRule(
                                                id = UUID.randomUUID().toString(),
                                                name = "Morning Focus",
                                                blockMode = BlockMode.BLOCK_LIST,
                                                targetPackages = defaultSocial,
                                                difficulty = DifficultyLevel.DEEP_FOCUS,
                                                startMinuteOfDay = 8 * 60,
                                                endMinuteOfDay = 12 * 60,
                                                daysOfWeek = setOf(1, 2, 3, 4, 5),
                                                isEnabled = true
                                            )
                                        )
                                    },
                                    label = { Text("+ Morning Focus", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.saveSchedule(
                                            ScheduleRule(
                                                id = UUID.randomUUID().toString(),
                                                name = "Study Box",
                                                blockMode = BlockMode.BLOCK_LIST,
                                                targetPackages = defaultSocial,
                                                difficulty = DifficultyLevel.DEEP_FOCUS,
                                                startMinuteOfDay = 17 * 60,
                                                endMinuteOfDay = 21 * 60,
                                                daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                                                isEnabled = true
                                            )
                                        )
                                    },
                                    label = { Text("+ Study Box", fontSize = 11.sp) }
                                )
                            }

                            schedules.forEach { rule ->
                                val lockedByStrict = rule.isEnabled &&
                                    rule.difficulty == DifficultyLevel.DEEP_FOCUS &&
                                    strictLockNow
                                val isActiveNow = rule.isEnabled &&
                                    RuleEvaluator.hasAnyActiveRule(now, null, listOf(rule))

                                OpalCard(
                                    borderColor = if (isActiveNow) OpalColors.ElectricBlue.copy(alpha = 0.7f) else OpalColors.CardBorder
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = rule.name,
                                                    color = OpalColors.TextPrimary,
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (isActiveNow) {
                                                    PillBadge(text = s.activeNowBadge, color = OpalColors.CyanEmerald)
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "${formatMinute(rule.startMinuteOfDay)} – ${formatMinute(rule.endMinuteOfDay)} • ${daysSummary(rule.daysOfWeek, s.everydayLabel)}",
                                                color = OpalColors.TextSecondary,
                                                fontSize = 12.sp
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            AppIconCluster(packages = rule.targetPackages, maxVisible = 6)
                                            Spacer(Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                PillBadge(
                                                    text = rule.difficulty.name.replace('_', ' '),
                                                    color = if (rule.difficulty == DifficultyLevel.DEEP_FOCUS) OpalColors.Crimson else OpalColors.Amethyst
                                                )
                                                PillBadge(
                                                    text = if (rule.blockMode == BlockMode.ALLOW_ONLY) s.allowOnlyMode else s.blockSelectedMode,
                                                    color = OpalColors.ElectricBlue
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Switch(
                                                checked = rule.isEnabled,
                                                enabled = !lockedByStrict,
                                                onCheckedChange = { next ->
                                                    runGuarded { viewModel.toggleSchedule(rule.id, next) }
                                                },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = Color.Black,
                                                    checkedTrackColor = OpalColors.PrimaryWhite
                                                )
                                            )
                                            if (!lockedByStrict) {
                                                IconButton(onClick = { runGuarded { viewModel.deleteSchedule(rule.id) } }) {
                                                    Icon(Icons.Default.Delete, contentDescription = null, tint = OpalColors.TextMuted)
                                                }
                                            } else {
                                                Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.padding(8.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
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

                        else -> {
                            appGroups.forEach { group ->
                                OpalCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(group.name, color = OpalColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.height(8.dp))
                                            AppIconCluster(packages = group.packages, maxVisible = 6)
                                        }
                                        PillBadge(text = "${group.packages.size} apps", color = OpalColors.Amethyst)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(104.dp))
                }
            }
        }
    }

    if (showCreateSchedule) {
        CreateScheduleDialog(
            installedApps = installedApps,
            appGroups = appGroups,
            onDismiss = { showCreateSchedule = false },
            onSave = { rule ->
                viewModel.saveSchedule(rule)
                showCreateSchedule = false
            }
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

    if (showCreateGroup) {
        CreateAppGroupDialog(
            installedApps = installedApps,
            appGroups = appGroups,
            onDismiss = { showCreateGroup = false },
            onSave = { group ->
                viewModel.saveAppGroup(group)
                showCreateGroup = false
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateScheduleDialog(
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    appGroups: List<AppGroup>,
    onDismiss: () -> Unit,
    onSave: (ScheduleRule) -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf("Study Box") }
    var startHour by remember { mutableIntStateOf(18) }
    var startMin by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(22) }
    var endMin by remember { mutableIntStateOf(0) }
    var days by remember { mutableStateOf(setOf(1, 2, 3, 4, 5, 6, 7)) }
    var blockMode by remember { mutableStateOf(BlockMode.BLOCK_LIST) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.DEEP_FOCUS) }
    var packages by remember { mutableStateOf(appGroups.firstOrNull()?.packages ?: emptySet()) }
    var showPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpalColors.Surface,
        title = { Text(s.newScheduleBox, color = OpalColors.TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.sessionNameLabel) }, singleLine = true)

                Text("Start: ${String.format(Locale.US, "%02d:%02d", startHour, startMin)}", color = OpalColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { startHour = (startHour + 1) % 24 }) { Text("+1h") }
                    OutlinedButton(onClick = { startMin = (startMin + 15) % 60 }) { Text("+15m") }
                }

                Text("End: ${String.format(Locale.US, "%02d:%02d", endHour, endMin)}", color = OpalColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { endHour = (endHour + 1) % 24 }) { Text("+1h") }
                    OutlinedButton(onClick = { endMin = (endMin + 15) % 60 }) { Text("+15m") }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val dayLabels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
                    dayLabels.forEach { (iso, lbl) ->
                        FilterChip(
                            selected = iso in days,
                            onClick = { days = if (iso in days && days.size > 1) days - iso else days + iso },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = blockMode == BlockMode.BLOCK_LIST,
                        onClick = { blockMode = BlockMode.BLOCK_LIST },
                        label = { Text(s.blockSelectedMode, fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = blockMode == BlockMode.ALLOW_ONLY,
                        onClick = { blockMode = BlockMode.ALLOW_ONLY },
                        label = { Text(s.allowOnlyMode, fontSize = 11.sp) }
                    )
                }

                OpalOutlinedCapsuleButton(
                    onClick = { showPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Apps (${packages.size})")
                }

                DifficultySelector(selected = difficulty, onSelect = { difficulty = it })
                if (startHour * 60 + startMin == endHour * 60 + endMin) {
                    Text(
                        text = "Start and end time must be different.",
                        color = OpalColors.Crimson,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            OpalCapsuleButton(
                onClick = {
                    onSave(
                        ScheduleRule(
                            id = UUID.randomUUID().toString(),
                            name = name.ifBlank { "Custom Box" },
                            blockMode = blockMode,
                            targetPackages = packages,
                            difficulty = difficulty,
                            startMinuteOfDay = startHour * 60 + startMin,
                            endMinuteOfDay = endHour * 60 + endMin,
                            daysOfWeek = days,
                            isEnabled = true
                        )
                    )
                },
                enabled = packages.isNotEmpty() && (startHour * 60 + startMin != endHour * 60 + endMin),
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
            title = s.newScheduleBox,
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

@Composable
private fun CreateAppGroupDialog(
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    appGroups: List<AppGroup>,
    onDismiss: () -> Unit,
    onSave: (AppGroup) -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf("Distractions") }
    var packages by remember { mutableStateOf(emptySet<String>()) }
    var showPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpalColors.Surface,
        title = { Text(s.newGroupBox, color = OpalColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.sessionNameLabel) }, singleLine = true)
                OpalOutlinedCapsuleButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Apps (${packages.size})")
                }
            }
        },
        confirmButton = {
            OpalCapsuleButton(
                onClick = {
                    onSave(
                        AppGroup(
                            id = UUID.randomUUID().toString(),
                            name = name.ifBlank { "Custom Group" },
                            iconKey = "custom",
                            packages = packages
                        )
                    )
                },
                enabled = packages.isNotEmpty(),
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
            title = s.newGroupBox,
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

private fun formatMinute(minuteOfDay: Int): String =
    String.format(Locale.US, "%02d:%02d", (minuteOfDay / 60) % 24, minuteOfDay % 60)

private fun daysSummary(days: Set<Int>, everydayLabel: String): String {
    if (days.size == 7) return everydayLabel
    val names = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    return days.sorted().mapNotNull { names[it] }.joinToString(", ")
}
