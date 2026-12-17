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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.opalfocus.app.ui.components.AppCategoryBox
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.LockedAppBadge
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalEditRuleSheet
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.OpalProgressCountdownPill
import com.opalfocus.app.ui.components.OpalRuleDetailSheet
import com.opalfocus.app.ui.components.OpalSafeBottomSheet
import com.opalfocus.app.ui.components.OpalSwitch
import com.opalfocus.app.ui.components.PinVerifyDialog
import com.opalfocus.app.ui.components.formatUsageTodayLabel
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.UUID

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
    val protectionConfig by viewModel.protectionConfig.collectAsState()

    var detailGroup by remember { mutableStateOf<AppGroup?>(null) }
    var editingGroup by remember { mutableStateOf<AppGroup?>(null) }
    var inspectingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var editingRulePair by remember { mutableStateOf<Pair<ScheduleRule, Boolean>?>(null) }
    var showRuleTypeChooser by remember { mutableStateOf(false) }
    var showSessionCreatorSheet by remember { mutableStateOf(false) }
    var editingLimitPair by remember { mutableStateOf<Pair<AppLimitRule?, String>?>(null) }
    var showDailyLimitsSheet by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun runGuarded(action: () -> Unit) {
        if (!protectionConfig.pinCode.isNullOrBlank()) {
            pendingPinAction = action
        } else {
            action()
        }
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        viewModel.refreshPermissionsAndUsage()
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }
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
        packages = setOf("com.whatsapp", "com.google.android.dialer", "com.android.dialer")
            .filter { pkg -> installedApps.any { it.packageName == pkg } }
            .toSet()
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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            repeat(4) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFF191C1B), Color(0xFF090B0A))
                                            )
                                        )
                                )
                            }
                        }
                        Text(
                            text = if (s.isArabic) "Ù„Ø§ ØªÙˆØ¬Ø¯ ØªØ·Ø¨ÙŠÙ‚Ø§Øª Ù…Ø­Ø¸ÙˆØ±Ø© Ø­Ø§Ù„ÙŠØ§Ù‹" else "No apps are blocked currently",
                            color = OpalColors.TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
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

            // Rules section with Daily Limits pill + -> button + 2-column cards
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.rulesHeader, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = OpalColors.SurfaceElevated,
                            border = BorderStroke(1.dp, OpalColors.CardBorder),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showDailyLimitsSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.HourglassTop, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "${s.dailyLimitsTitle} (${appLimits.size})",
                                    color = OpalColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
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
                }

                val ruleCards = schedules.take(2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OpalAddRuleBoxCard(
                        isArabic = s.isArabic,
                        onClick = { showRuleTypeChooser = true },
                        modifier = Modifier
                            .width(236.dp)
                            .height(258.dp)
                    )
                    ruleCards.forEach { item ->
                        OpalRuleBoxCard(
                            rule = item,
                            now = now,
                            onClick = { inspectingRule = item },
                            modifier = Modifier
                                .width(236.dp)
                                .height(258.dp)
                        )
                    }
                }
            }

            // Apps Category Boxes: Exact 3 Opal Boxes ("Distracting", "Always allowed", "Never allowed")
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
                            onClick = { detailGroup = distractingGroup }
                        )
                    }

                    AppCategoryBox(
                        title = s.alwaysAllowedTitle,
                        subtitle = s.itemsCount(allowedGroup.packages.size),
                        packages = allowedGroup.packages,
                        onClick = { detailGroup = allowedGroup }
                    )

                    val dailyLimitPackages = remember(appLimits) {
                        appLimits.flatMap { it.targetPackages }.toSet()
                    }
                    AppCategoryBox(
                        title = if (s.isArabic) "Ø§Ù„Ø­Ø¯ÙˆØ¯ Ø§Ù„ÙŠÙˆÙ…ÙŠØ©" else "Daily limits",
                        subtitle = s.itemsCount(dailyLimitPackages.size),
                        packages = dailyLimitPackages,
                        onClick = { showDailyLimitsSheet = true }
                    )
                }
            }
        }
    }

    detailGroup?.let { group ->
        val latestGroup = appGroups.firstOrNull { it.id == group.id } ?: group
        CategoryGroupDetailSheet(
            group = latestGroup,
            installedApps = installedApps,
            isArabic = s.isArabic,
            onDismiss = { detailGroup = null },
            onRemovePackage = { pkg ->
                runGuarded {
                    viewModel.saveAppGroup(latestGroup.copy(packages = latestGroup.packages - pkg))
                }
            },
            onAutoFillFromUsage = if (latestGroup.id == "group_social") {
                { viewModel.autoPopulateDistractingFromUsage() }
            } else null,
            onAddApps = {
                detailGroup = null
                editingGroup = latestGroup
            }
        )
    }

    editingGroup?.let { group ->
        AppPickerDialog(
            title = group.name,
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = group.packages,
            onDismiss = { editingGroup = null },
            onConfirm = { newPkgs ->
                runGuarded { viewModel.saveAppGroup(group.copy(packages = newPkgs)) }
                editingGroup = null
            }
        )
    }

    inspectingRule?.let { rule ->
        OpalRuleDetailSheet(
            rule = rule,
            onDismiss = { inspectingRule = null },
            onToggleEnabled = { enabled ->
                runGuarded { viewModel.toggleSchedule(rule.id, enabled) }
                inspectingRule = null
            },
            onSnoozeMinutes = { mins ->
                runGuarded { viewModel.repo.snoozeSchedule(rule.name, mins) }
                inspectingRule = null
            },
            onEditClick = {
                inspectingRule = null
                editingRulePair = rule to false
            }
        )
    }

    editingRulePair?.let { (rule, isNew) ->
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
            onPauseOrDelete = if (!isNew) {
                {
                    runGuarded { viewModel.deleteSchedule(rule.id) }
                    editingRulePair = null
                }
            } else null
        )
    }

    if (showRuleTypeChooser) {
        OpalRuleTypeChooserSheet(
            isArabic = s.isArabic,
            onDismiss = { showRuleTypeChooser = false },
            onPickSession = {
                showRuleTypeChooser = false
                showSessionCreatorSheet = true
            },
            onPickSchedule = {
                showRuleTypeChooser = false
                val cal = Calendar.getInstance()
                val startNowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                val endLaterMin = (startNowMin + 120) % 1440
                editingRulePair = ScheduleRule(
                    id = UUID.randomUUID().toString(),
                    name = if (s.isArabic) "Ù‚Ø§Ø¹Ø¯Ø© ØªØ±ÙƒÙŠØ²" else "Focus Rule",
                    blockMode = BlockMode.BLOCK_LIST,
                    targetPackages = emptySet(),
                    difficulty = DifficultyLevel.DEEP_FOCUS,
                    startMinuteOfDay = startNowMin,
                    endMinuteOfDay = endLaterMin,
                    daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                    isEnabled = true
                ) to true
            },
            onPickTimeLimit = {
                showRuleTypeChooser = false
                editingLimitPair = null to "TIME"
            },
            onPickOpenLimit = {
                showRuleTypeChooser = false
                editingLimitPair = null to "OPEN"
            }
        )
    }

    if (showSessionCreatorSheet) {
        OpalSessionRuleSheet(
            installedApps = installedApps,
            appGroups = appGroups,
            onDismiss = { showSessionCreatorSheet = false },
            onCommit = { name, durationMin, packages, hardMode ->
                viewModel.startSession(
                    name = name,
                    durationMinutes = durationMin,
                    blockMode = BlockMode.BLOCK_LIST,
                    packages = packages,
                    difficulty = if (hardMode) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL
                )
                showSessionCreatorSheet = false
            }
        )
    }

    editingLimitPair?.let { (existingLimit, mode) ->
        OpalLimitRuleSheet(
            initialLimit = existingLimit,
            initialFocusMode = mode,
            installedApps = installedApps,
            appGroups = appGroups,
            onDismiss = { editingLimitPair = null },
            onSave = { limit ->
                runGuarded { viewModel.saveAppLimit(limit) }
                editingLimitPair = null
            },
            onDelete = if (existingLimit != null) {
                {
                    runGuarded { viewModel.deleteAppLimit(existingLimit.id) }
                    editingLimitPair = null
                }
            } else null
        )
    }

    if (showDailyLimitsSheet) {
        DailyLimitsQuickSheet(
            limits = appLimits,
            isArabic = s.isArabic,
            onDismiss = { showDailyLimitsSheet = false },
            onToggleLimit = { id, enabled -> runGuarded { viewModel.toggleAppLimit(id, enabled) } },
            onOpenRulesManager = {
                showDailyLimitsSheet = false
                onOpenAllRules()
            }
        )
    }

    pendingPinAction?.let { action ->
        PinVerifyDialog(
            title = if (s.isArabic) "ØªØ£ÙƒÙŠØ¯ Ø±Ù…Ø² PIN" else "Verify PIN",
            expectedPin = protectionConfig.pinCode.orEmpty(),
            onDismiss = { pendingPinAction = null },
            onVerified = {
                pendingPinAction = null
                action()
            }
        )
    }
}

@Composable
private fun CategoryGroupDetailSheet(
    group: AppGroup,
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onRemovePackage: (String) -> Unit,
    onAutoFillFromUsage: (() -> Unit)? = null,
    onAddApps: () -> Unit
) {
    val isAlwaysAllowed = group.id == "group_always_allowed"
    val appsInBox = remember(group.packages, installedApps) {
        val byPkg = installedApps.associateBy { it.packageName }
        group.packages.map { pkg ->
            byPkg[pkg] ?: com.opalfocus.app.domain.model.InstalledAppInfo(
                packageName = pkg,
                label = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                isSystem = false
            )
        }.sortedBy { it.label }
    }

    OpalSafeBottomSheet(
        onBackPressed = onDismiss,
        fillHeightFraction = 0.88f
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0x44FFFFFF))
            )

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
                Text(
                    text = group.name,
                    color = OpalColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141817),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = OpalColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isAlwaysAllowed) {
                            if (isArabic) "Ø§Ù„ØªØ·Ø¨ÙŠÙ‚Ø§Øª Ù‡Ù†Ø§ ØªØ¨Ù‚Ù‰ Ù…Ø³Ù…ÙˆØ­Ø© Ø¯Ø§Ø¦Ù…Ø§Ù‹ Ø­ØªÙ‰ Ø£Ø«Ù†Ø§Ø¡ Ø§Ù„Ø¬Ù„Ø³Ø§Øª ÙˆØ§Ù„Ù‚ÙˆØ§Ø¹Ø¯."
                            else "Apps here stay allowed during active Focus sessions & rules."
                        } else {
                            if (isArabic) "Ø³ÙŠØ¶ÙŠÙ Focus Flow Ø§Ù„ØªØ·Ø¨ÙŠÙ‚Ø§Øª ÙˆØ§Ù„Ù…ÙˆØ§Ù‚Ø¹ Ø§Ù„Ù…Ø´ØªØªØ© Ø­Ø³Ø¨ Ø§Ø³ØªØ®Ø¯Ø§Ù…Ùƒ."
                            else "Focus Flow will add distracting apps & websites based on your usage."
                        },
                        color = OpalColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF141716),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (appsInBox.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isArabic) "Ù„Ù… ØªÙØ¶Ù ØªØ·Ø¨ÙŠÙ‚Ø§Øª ÙÙŠ Ù‡Ø°Ù‡ Ø§Ù„Ù‚Ø§Ø¦Ù…Ø© Ø¨Ø¹Ø¯" else "No apps added to this box yet",
                            color = OpalColors.TextMuted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(appsInBox, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InstalledAppIcon(
                                    packageName = app.packageName,
                                    fallbackLabel = app.label,
                                    size = 42.dp,
                                    cornerRadius = 21.dp
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatUsageTodayLabel(app.todayUsageMinutes, isArabic), color = OpalColors.TextSecondary, fontSize = 12.sp)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF232624),
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { onRemovePackage(app.packageName) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (onAutoFillFromUsage != null) {
                OpalOutlinedCapsuleButton(
                    onClick = onAutoFillFromUsage,
                    borderColor = OpalColors.MintSage.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isArabic) "ØªØ¹Ø¨Ø¦Ø© ØªÙ„Ù‚Ø§Ø¦ÙŠØ© Ù…Ù† ÙˆÙ‚Øª Ø§Ù„Ø´Ø§Ø´Ø©" else "Auto-fill from Screen Time",
                        color = OpalColors.MintSage,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            OpalCapsuleButton(
                onClick = onAddApps,
                containerColor = OpalColors.PrimaryWhite,
                contentColor = Color.Black,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isArabic) "Ø¥Ø¶Ø§ÙØ© ØªØ·Ø¨ÙŠÙ‚ Ø£Ùˆ Ù…ÙˆÙ‚Ø¹" else "Add app or website", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun DailyLimitsQuickSheet(
    limits: List<AppLimitRule>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onToggleLimit: (String, Boolean) -> Unit,
    onOpenRulesManager: () -> Unit
) {
    OpalSafeBottomSheet(
        onBackPressed = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.HourglassTop, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
                Text(
                    text = if (isArabic) "Ø§Ù„Ø­Ø¯ÙˆØ¯ Ø§Ù„ÙŠÙˆÙ…ÙŠØ© (Ø§Ù„ÙˆÙ‚Øª ÙˆØ¹Ø¯Ø¯ Ø§Ù„ÙØªØ­)" else "Daily Limits",
                    color = OpalColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isArabic) "ÙŠØªÙ… Ø­Ø¸Ø± Ø§Ù„ØªØ·Ø¨ÙŠÙ‚ ØªÙ„Ù‚Ø§Ø¦ÙŠØ§Ù‹ Ø¨Ù…Ø¬Ø±Ø¯ Ø§Ø³ØªÙ‡Ù„Ø§Ùƒ Ø§Ù„Ù…Ø¯Ø© Ø§Ù„Ù…Ø³Ù…ÙˆØ­Ø© Ø£Ùˆ Ø¹Ø¯Ø¯ Ù…Ø±Ø§Øª Ø§Ù„ÙØªØ­ Ø§Ù„ÙŠÙˆÙ…ÙŠØ©." else "Apps lock automatically once daily allowed time or open limit is reached.",
                color = OpalColors.TextSecondary,
                fontSize = 13.sp
            )
            if (limits.isEmpty()) {
                Text(
                    text = if (isArabic) "Ù„Ø§ ØªÙˆØ¬Ø¯ Ø­Ø¯ÙˆØ¯ ÙŠÙˆÙ…ÙŠØ© Ù…Ø¶Ø§ÙØ© Ø¨Ø¹Ø¯." else "No daily limits added yet.",
                    color = OpalColors.TextMuted,
                    fontSize = 13.sp
                )
            } else {
                limits.forEach { rule ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = OpalColors.SurfaceElevated,
                        border = BorderStroke(1.dp, OpalColors.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.name, color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                val summary = buildString {
                                    if (rule.dailyTimeLimitMinutes > 0) {
                                        append(RuleEvaluator.formatDurationLabel(rule.dailyTimeLimitMinutes, isArabic))
                                    }
                                    if (rule.dailyOpenLimit > 0) {
                                        if (isNotEmpty()) append(" â€¢ ")
                                        append(if (isArabic) "${rule.dailyOpenLimit} ÙØªØ­Ø§Øª" else "${rule.dailyOpenLimit} opens")
                                    }
                                }
                                Text(summary, color = OpalColors.TextSecondary, fontSize = 12.sp)
                            }
                            OpalSwitch(
                                checked = rule.isEnabled,
                                onCheckedChange = { onToggleLimit(rule.id, it) }
                            )
                        }
                    }
                }
            }
            OpalCapsuleButton(onClick = onOpenRulesManager, modifier = Modifier.fillMaxWidth()) {
                Text(if (isArabic) "Ø¥Ø¯Ø§Ø±Ø© Ø£Ùˆ Ø¥Ø¶Ø§ÙØ© Ø­Ø¯ ÙŠÙˆÙ…ÙŠ" else "Manage / Add Daily Limit", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
        }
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
    val (pillText, pillProgress) = RuleEvaluator.computeSchedulePillProgress(now, rule)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isActiveNow) Color(0xFF17201C) else OpalColors.Surface,
        shadowElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            if (isActiveNow) OpalColors.MintSage.copy(alpha = 0.45f) else OpalColors.CardBorder
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        if (isActiveNow) listOf(Color(0xFF203026), Color(0xFF121714))
                        else OpalColors.CardSurfaceGradient
                    )
                )
                .padding(16.dp)
        ) {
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

            OpalProgressCountdownPill(
                text = if (!rule.isEnabled && s.isArabic) "Ù…ØªÙˆÙ‚Ù" else pillText,
                progress = pillProgress,
                isActive = isActiveNow,
                modifier = Modifier.fillMaxWidth()
            )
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
                text = if (!rule.isEnabled) {
                    if (s.isArabic) "Ù…ØªÙˆÙ‚Ù Ù…Ø¤Ù‚ØªØ§Ù‹" else "Paused â€¢ Tap to configure"
                } else if (rule.blockMode == BlockMode.ALLOW_ONLY) {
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

@Composable
private fun OpalAddRuleBoxCard(
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF141716),
        border = BorderStroke(1.dp, Color(0x2AFFFFFF)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = OpalColors.TextSecondary,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = if (isArabic) "Ø¥Ø¶Ø§ÙØ© Ù‚Ø§Ø¹Ø¯Ø©" else "Add Rule",
                color = OpalColors.TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
