package com.opalfocus.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.opalfocus.app.data.usage.UsageStatsHelper
import com.opalfocus.app.domain.engine.DomainMatcher
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.SavedSessionRule
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppCategoryBox
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.LockedAppBadge
import com.opalfocus.app.ui.components.LockedDomainBadge
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalBreathingUnblockDialog
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCircleIconButton
import com.opalfocus.app.ui.components.OpalEditRuleSheet
import com.opalfocus.app.ui.components.OpalLimitBoxCard
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.OpalProgressCountdownPill
import com.opalfocus.app.ui.components.OpalRuleDetailSheet
import com.opalfocus.app.ui.components.OpalSafeBottomSheet
import com.opalfocus.app.ui.components.OpalSavedSessionBoxCard
import com.opalfocus.app.ui.components.OpalSavedSessionDetailSheet
import com.opalfocus.app.ui.components.OpalScheduleBoxCard
import com.opalfocus.app.ui.components.OpalSessionBoxCard
import com.opalfocus.app.ui.components.OpalSessionDetailSheet
import com.opalfocus.app.ui.components.OpalSwitch
import com.opalfocus.app.ui.components.PinVerifyDialog
import com.opalfocus.app.ui.components.formatUsageTodayLabel
import com.opalfocus.app.ui.theme.LocalOpalThemePalette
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
    val savedSessionRules by viewModel.savedSessionRules.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val appLimits by viewModel.appLimits.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val protectionConfig by viewModel.protectionConfig.collectAsState()

    var detailGroup by remember { mutableStateOf<AppGroup?>(null) }
    var editingGroup by remember { mutableStateOf<AppGroup?>(null) }
    var inspectingSession by remember { mutableStateOf<FocusSession?>(null) }
    var inspectingSavedSession by remember { mutableStateOf<SavedSessionRule?>(null) }
    var editingSavedSession by remember { mutableStateOf<SavedSessionRule?>(null) }
    var inspectingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var editingRulePair by remember { mutableStateOf<Pair<ScheduleRule, Boolean>?>(null) }
    var showRuleTypeChooser by remember { mutableStateOf(false) }
    var showSessionCreatorSheet by remember { mutableStateOf(false) }
    var editingLimitPair by remember { mutableStateOf<Pair<AppLimitRule?, String>?>(null) }
    var inspectingAppPkg by remember { mutableStateOf<String?>(null) }
    var inspectingDomainHost by remember { mutableStateOf<String?>(null) }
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
    val distractingGroup = appGroups.firstOrNull { it.id == "group_social" } ?: appGroups.firstOrNull()
    val allowedGroup = appGroups.firstOrNull { it.id == "group_always_allowed" } ?: AppGroup(
        id = "group_always_allowed",
        name = s.alwaysAllowedTitle,
        iconKey = "allowed",
        packages = setOf("com.whatsapp", "com.google.android.dialer", "com.android.dialer")
            .filter { pkg -> installedApps.any { it.packageName == pkg } }
            .toSet()
    )
    val activeBlockedSummary = remember(
        now,
        activeSession,
        schedules,
        appLimits,
        allowedGroup.packages,
        protectionConfig.alwaysAllowedDomains
    ) {
        RuleEvaluator.collectActiveBlockedTargets(
            nowMillis = now,
            activeSession = activeSession,
            schedules = schedules,
            appLimits = appLimits,
            alwaysAllowedPackages = allowedGroup.packages,
            alwaysAllowedDomains = protectionConfig.alwaysAllowedDomains,
            usageMinutesProvider = { pkg -> viewModel.repo.usageHelper.getTodayUsageMinutes(pkg) },
            openCountProvider = { pkg -> viewModel.repo.usageHelper.getTodayOpenCount(pkg) },
            openCountSinceProvider = { pkg, sinceMs ->
                viewModel.repo.usageHelper.getOpenCountSince(pkg, sinceMs, 0L)
            }
        )
    }
    val blockedPackages = activeBlockedSummary.packages
    val blockedDomains = activeBlockedSummary.domains

    fun findViolatedLimitFor(pkg: String? = null, domain: String? = null): AppLimitRule? {
        return appLimits.firstOrNull { limit ->
            if (!limit.isEnabled || now < limit.snoozedUntilMillis) return@firstOrNull false
            val matchesPkg = pkg != null && pkg in limit.targetPackages
            val matchesDom = domain != null && DomainMatcher.findBlockedMatch(
                candidates = listOf(domain),
                blockExplicitSites = false,
                customBlockedDomains = DomainMatcher.effectiveDomains(limit.targetPackages, limit.targetDomains)
            ) != null
            if (!matchesPkg && !matchesDom) return@firstOrNull false
            limit.targetPackages.any { targetPkg ->
                val used = viewModel.repo.usageHelper.getTodayUsageMinutes(targetPkg)
                val opens = if (limit.openBaselineMillis > 0L) {
                    viewModel.repo.usageHelper.getOpenCountSince(targetPkg, limit.openBaselineMillis, 0L)
                } else {
                    viewModel.repo.usageHelper.getTodayOpenCount(targetPkg)
                }
                (limit.dailyTimeLimitMinutes > 0 && used >= limit.dailyTimeLimitMinutes) ||
                    (limit.dailyOpenLimit > 0 && opens > limit.dailyOpenLimit)
            }
        }
    }

    fun openBlockingRuleForPackage(pkg: String) {
        val sess = activeSession
        if (sessionRunning && sess != null && (sess.blockMode == BlockMode.ALLOW_ONLY || pkg in sess.targetPackages)) {
            inspectingSession = sess
            return
        }
        val sched = activeSchedules.firstOrNull { it.blockMode == BlockMode.ALLOW_ONLY || pkg in it.targetPackages }
        if (sched != null) {
            inspectingRule = sched
            return
        }
        val lim = findViolatedLimitFor(pkg = pkg)
        if (lim != null) {
            val isOpen = lim.dailyOpenLimit > 0 && lim.dailyTimeLimitMinutes == 0
            editingLimitPair = lim to (if (isOpen) "OPEN" else "TIME")
            return
        }
        onOpenAllRules()
    }

    fun openBlockingRuleForDomain(domain: String) {
        val sess = activeSession
        if (sessionRunning && sess != null) {
            val sessDomains = if (sess.blockMode == BlockMode.ALLOW_ONLY) {
                sess.targetDomains
            } else {
                DomainMatcher.effectiveDomains(sess.targetPackages, sess.targetDomains)
            }
            if (domain in sessDomains) {
                inspectingSession = sess
                return
            }
        }
        val sched = activeSchedules.firstOrNull {
            val eff = if (it.blockMode == BlockMode.ALLOW_ONLY) it.targetDomains
            else DomainMatcher.effectiveDomains(it.targetPackages, it.targetDomains)
            domain in eff
        }
        if (sched != null) {
            inspectingRule = sched
            return
        }
        val lim = findViolatedLimitFor(domain = domain)
        if (lim != null) {
            val isOpen = lim.dailyOpenLimit > 0 && lim.dailyTimeLimitMinutes == 0
            editingLimitPair = lim to (if (isOpen) "OPEN" else "TIME")
            return
        }
        onOpenAllRules()
    }

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = s.appsTitle,
                color = OpalColors.TextPrimary,
                fontSize = 32.sp,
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
                            text = if (s.isArabic) "لا توجد تطبيقات محظورة حالياً" else "No apps are blocked currently",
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
                                onClick = { inspectingAppPkg = pkg }
                            )
                        }
                    }
                }
            }

            if (blockedDomains.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = OpalColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (s.isArabic) "المواقع المحظورة" else "Blocked websites",
                            color = OpalColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        blockedDomains.forEachIndexed { idx, domain ->
                            LockedDomainBadge(
                                domain = domain,
                                bottomCaption = s.unblockLabel,
                                variantIndex = idx,
                                onClick = { inspectingDomainHost = domain }
                            )
                        }
                    }
                }
            }

            // Rules section with -> button + ALL Rule Cards (Session, Schedules, Time/Open Limits) + Add Rule at end
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.rulesHeader, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E2020))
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

                val visibleRules = RuleEvaluator.collectVisibleRules(
                    nowMillis = now,
                    activeSession = activeSession,
                    schedules = schedules,
                    appLimits = appLimits,
                    savedSessions = savedSessionRules
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    visibleRules.forEach { entry ->
                        val cardMod = Modifier.width(182.dp)
                        when (entry) {
                            is RuleEvaluator.VisibleRuleEntry.SessionEntry -> {
                                OpalSessionBoxCard(
                                    session = entry.session,
                                    now = now,
                                    onClick = { inspectingSession = entry.session },
                                    modifier = cardMod
                                )
                            }
                            is RuleEvaluator.VisibleRuleEntry.SavedSessionEntry -> {
                                OpalSavedSessionBoxCard(
                                    saved = entry.saved,
                                    isArabic = s.isArabic,
                                    onClick = { inspectingSavedSession = entry.saved },
                                    modifier = cardMod
                                )
                            }
                            is RuleEvaluator.VisibleRuleEntry.ScheduleEntry -> {
                                OpalScheduleBoxCard(
                                    rule = entry.schedule,
                                    now = now,
                                    onClick = { inspectingRule = entry.schedule },
                                    modifier = cardMod
                                )
                            }
                            is RuleEvaluator.VisibleRuleEntry.LimitEntry -> {
                                val isOpen = entry.limit.dailyOpenLimit > 0 && entry.limit.dailyTimeLimitMinutes == 0
                                val usedOpens = if (isOpen) {
                                    entry.limit.targetPackages.maxOfOrNull { targetPkg ->
                                        if (entry.limit.openBaselineMillis > 0L) {
                                            viewModel.repo.usageHelper.getOpenCountSince(targetPkg, entry.limit.openBaselineMillis, 0L)
                                        } else {
                                            viewModel.repo.usageHelper.getTodayOpenCount(targetPkg)
                                        }
                                    } ?: 0
                                } else 0
                                OpalLimitBoxCard(
                                    limit = entry.limit,
                                    isArabic = s.isArabic,
                                    opensUsedSinceBaseline = usedOpens,
                                    onClick = { editingLimitPair = entry.limit to (if (isOpen) "OPEN" else "TIME") },
                                    modifier = cardMod
                                )
                            }
                        }
                    }
                    OpalAddRuleBoxCard(
                        isArabic = s.isArabic,
                        onClick = { showRuleTypeChooser = true },
                        modifier = Modifier
                            .width(182.dp)
                            .height(198.dp)
                    )
                }
            }

            // Apps Category Boxes: Exact 2 Opal Boxes ("Distracting", "Always allowed")
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s.appsSectionHeader, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (distractingGroup != null) {
                        val totalDistracting = distractingGroup.packages.size + protectionConfig.blockedDomains.size
                        AppCategoryBox(
                            title = s.distractingTitle,
                            subtitle = s.itemsCount(totalDistracting),
                            packages = distractingGroup.packages,
                            onClick = { detailGroup = distractingGroup }
                        )
                    }

                    val totalAllowed = allowedGroup.packages.size + protectionConfig.alwaysAllowedDomains.size
                    AppCategoryBox(
                        title = s.alwaysAllowedTitle,
                        subtitle = s.itemsCount(totalAllowed),
                        packages = allowedGroup.packages,
                        onClick = { detailGroup = allowedGroup }
                    )
                }
            }
        }
    }

    detailGroup?.let { group ->
        val latestGroup = appGroups.firstOrNull { it.id == group.id } ?: group
        val isAllowedGroup = latestGroup.id == "group_always_allowed"
        val groupDomains = if (isAllowedGroup) protectionConfig.alwaysAllowedDomains else protectionConfig.blockedDomains
        CategoryGroupDetailSheet(
            group = latestGroup,
            domains = groupDomains,
            installedApps = installedApps,
            isArabic = s.isArabic,
            onDismiss = { detailGroup = null },
            onRemovePackage = { pkg ->
                runGuarded {
                    viewModel.saveAppGroup(latestGroup.copy(packages = latestGroup.packages - pkg))
                }
            },
            onRemoveDomain = { domain ->
                runGuarded {
                    val updatedConfig = if (isAllowedGroup) {
                        protectionConfig.copy(alwaysAllowedDomains = protectionConfig.alwaysAllowedDomains - domain)
                    } else {
                        protectionConfig.copy(blockedDomains = protectionConfig.blockedDomains - domain)
                    }
                    viewModel.updateProtectionConfig(updatedConfig)
                }
            },
            onAutoFillFromUsage = if (latestGroup.id == "group_social") {
                { viewModel.autoPopulateDistractingFromUsage() }
            } else null,
            onOpenAppDetail = { pkg ->
                detailGroup = null
                inspectingAppPkg = pkg
            },
            onAddApps = {
                detailGroup = null
                editingGroup = latestGroup
            }
        )
    }

    editingGroup?.let { group ->
        val isAllowedGroup = group.id == "group_always_allowed"
        val initialGroupDomains = if (isAllowedGroup) protectionConfig.alwaysAllowedDomains else protectionConfig.blockedDomains
        AppPickerDialog(
            title = group.name,
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = group.packages,
            initialDomains = initialGroupDomains,
            onDismiss = { editingGroup = null },
            onConfirm = { newPkgs ->
                runGuarded { viewModel.saveAppGroup(group.copy(packages = newPkgs)) }
                editingGroup = null
            },
            onConfirmWithDomains = { newPkgs, newDomains ->
                runGuarded {
                    viewModel.saveAppGroup(group.copy(packages = newPkgs))
                    val updatedConfig = if (isAllowedGroup) {
                        protectionConfig.copy(alwaysAllowedDomains = newDomains)
                    } else {
                        protectionConfig.copy(blockedDomains = newDomains)
                    }
                    viewModel.updateProtectionConfig(updatedConfig)
                }
                editingGroup = null
            }
        )
    }

    inspectingSession?.let { session ->
        OpalSessionDetailSheet(
            session = session,
            onDismiss = { inspectingSession = null },
            onTakeBreak = {
                runGuarded { viewModel.takeBreak(5) }
                inspectingSession = null
            },
            onTakeBreakMinutes = { mins ->
                runGuarded { viewModel.takeBreak(mins) }
                inspectingSession = null
            },
            onEndSession = {
                runGuarded { viewModel.endSessionEarly() }
                inspectingSession = null
            }
        )
    }

    inspectingAppPkg?.let { targetPkg ->
        OpalTargetDetailDialog(
            packageName = targetPkg,
            domainHost = null,
            now = now,
            activeSession = activeSession,
            savedSessionRules = savedSessionRules,
            schedules = schedules,
            appLimits = appLimits,
            distractingGroup = distractingGroup,
            allowedGroup = allowedGroup,
            usageHelper = viewModel.repo.usageHelper,
            isArabic = s.isArabic,
            onDismiss = { inspectingAppPkg = null },
            onSwitchCategory = { nextCategory ->
                runGuarded {
                    if (distractingGroup != null) {
                        val updatedDistracting = if (nextCategory == "DISTRACTING") {
                            distractingGroup.packages + targetPkg
                        } else {
                            distractingGroup.packages - targetPkg
                        }
                        viewModel.saveAppGroup(distractingGroup.copy(packages = updatedDistracting))
                    }
                    val updatedAllowed = if (nextCategory == "ALLOWED") {
                        allowedGroup.packages + targetPkg
                    } else {
                        allowedGroup.packages - targetPkg
                    }
                    viewModel.saveAppGroup(allowedGroup.copy(packages = updatedAllowed))
                }
            },
            onInspectSession = { inspectingAppPkg = null; inspectingSession = it },
            onInspectSavedSession = { inspectingAppPkg = null; inspectingSavedSession = it },
            onInspectSchedule = { inspectingAppPkg = null; inspectingRule = it },
            onInspectLimit = { lim, mode -> inspectingAppPkg = null; editingLimitPair = lim to mode },
            onUnblockWithMinutes = { mins ->
                runGuarded {
                    viewModel.repo.grantBreakForTarget(
                        ruleName = activeSession?.name ?: "",
                        targetPackage = targetPkg,
                        domain = null,
                        minutes = mins
                    )
                }
                inspectingAppPkg = null
            }
        )
    }

    inspectingDomainHost?.let { targetDom ->
        OpalTargetDetailDialog(
            packageName = null,
            domainHost = targetDom,
            now = now,
            activeSession = activeSession,
            savedSessionRules = savedSessionRules,
            schedules = schedules,
            appLimits = appLimits,
            distractingGroup = distractingGroup,
            allowedGroup = allowedGroup,
            usageHelper = viewModel.repo.usageHelper,
            isArabic = s.isArabic,
            onDismiss = { inspectingDomainHost = null },
            onSwitchCategory = { _ -> },
            onInspectSession = { inspectingDomainHost = null; inspectingSession = it },
            onInspectSavedSession = { inspectingDomainHost = null; inspectingSavedSession = it },
            onInspectSchedule = { inspectingDomainHost = null; inspectingRule = it },
            onInspectLimit = { lim, mode -> inspectingDomainHost = null; editingLimitPair = lim to mode },
            onUnblockWithMinutes = { mins ->
                runGuarded {
                    viewModel.repo.grantBreakForTarget(
                        ruleName = activeSession?.name ?: "",
                        targetPackage = "",
                        domain = targetDom,
                        minutes = mins
                    )
                }
                inspectingDomainHost = null
            }
        )
    }

    inspectingSavedSession?.let { saved ->
        OpalSavedSessionDetailSheet(
            saved = saved,
            onDismiss = { inspectingSavedSession = null },
            onStartNow = {
                runGuarded { viewModel.saveSessionRule(saved, startImmediately = true) }
                inspectingSavedSession = null
            },
            onEditClick = {
                inspectingSavedSession = null
                editingSavedSession = saved
            },
            onDelete = {
                runGuarded { viewModel.deleteSessionRule(saved.id) }
                inspectingSavedSession = null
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
                    name = if (s.isArabic) "قاعدة تركيز" else "Focus Rule",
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

    if (showSessionCreatorSheet || editingSavedSession != null) {
        val editTarget = editingSavedSession
        OpalSessionRuleSheet(
            initialSaved = editTarget,
            installedApps = installedApps,
            appGroups = appGroups,
            onDismiss = {
                showSessionCreatorSheet = false
                editingSavedSession = null
            },
            onCommit = { name, durationMin, packages, domains, hardMode ->
                val ruleObj = SavedSessionRule(
                    id = editTarget?.id ?: UUID.randomUUID().toString(),
                    name = name,
                    blockMode = editTarget?.blockMode ?: BlockMode.BLOCK_LIST,
                    targetPackages = packages,
                    targetDomains = domains,
                    durationMinutes = durationMin,
                    difficulty = if (hardMode) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL
                )
                viewModel.saveSessionRule(ruleObj, startImmediately = true)
                showSessionCreatorSheet = false
                editingSavedSession = null
            },
            onDelete = editTarget?.let { target ->
                {
                    runGuarded { viewModel.deleteSessionRule(target.id) }
                    editingSavedSession = null
                }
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

    pendingPinAction?.let { action ->
        PinVerifyDialog(
            title = if (s.isArabic) "تأكيد رمز PIN" else "Verify PIN",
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
    domains: Set<String>,
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onRemovePackage: (String) -> Unit,
    onRemoveDomain: (String) -> Unit,
    onAutoFillFromUsage: (() -> Unit)? = null,
    onOpenAppDetail: (String) -> Unit = {},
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
    val sortedDomains = remember(domains) { domains.sorted() }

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
                            if (isArabic) "التطبيقات هنا تبقى مسموحة دائماً حتى أثناء الجلسات والقواعد."
                            else "Apps here stay allowed during active Focus sessions & rules."
                        } else {
                            if (isArabic) "سيضيف Focus Flow التطبيقات والمواقع المشتتة حسب استخدامك."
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
                if (appsInBox.isEmpty() && sortedDomains.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isArabic) "لم تُضف تطبيقات أو مواقع في هذه القائمة بعد" else "No apps or websites added to this box yet",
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
                                    .clickable { onOpenAppDetail(app.packageName) }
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
                        items(sortedDomains, key = { "dom:$it" }) { dom ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF1F2B24),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Language, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dom, color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (isArabic) "موقع ويب" else "Website", color = OpalColors.TextSecondary, fontSize = 12.sp)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF232624),
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { onRemoveDomain(dom) }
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
                        text = if (isArabic) "تعبئة تلقائية من وقت الشاشة" else "Auto-fill from Screen Time",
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
                Text(if (isArabic) "إضافة تطبيق أو موقع" else "Add app or website", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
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
                text = if (isArabic) "إضافة قاعدة" else "Add Rule",
                color = OpalColors.TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * Opal-exact App / Website Detail View:
 * - Centered Icon + Name + Category pill dropdown (Distracting / Always allowed / None)
 * - "Today" 3-column metrics card (Unblocks | Screen time | Opens)
 * - "Rules" strip filtered strictly to ONLY rules affecting THIS target (Active AND Inactive)
 * - Bottom white "Unblock" capsule launching Opal's 5s Breathing Unblock flow (or Hard Mode lock badge)
 */
@Composable
private fun OpalTargetDetailDialog(
    packageName: String?,
    domainHost: String?,
    now: Long,
    activeSession: FocusSession?,
    savedSessionRules: List<SavedSessionRule>,
    schedules: List<ScheduleRule>,
    appLimits: List<AppLimitRule>,
    distractingGroup: AppGroup?,
    allowedGroup: AppGroup,
    usageHelper: UsageStatsHelper,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSwitchCategory: (String) -> Unit,
    onInspectSession: (FocusSession) -> Unit,
    onInspectSavedSession: (SavedSessionRule) -> Unit,
    onInspectSchedule: (ScheduleRule) -> Unit,
    onInspectLimit: (AppLimitRule, String) -> Unit,
    onUnblockWithMinutes: (Int) -> Unit
) {
    val targetTitle = when {
        packageName != null -> usageHelper.getAppLabel(packageName)
        domainHost != null -> domainHost
        else -> ""
    }
    val screenTimeMin = remember(packageName) {
        if (packageName != null) usageHelper.getTodayUsageMinutes(packageName) else 0
    }
    val openCount = remember(packageName) {
        if (packageName != null) usageHelper.getTodayOpenCount(packageName) else 0
    }
    val unblockCount = activeSession?.snoozeCount ?: 0

    var showCategoryMenu by remember { mutableStateOf(false) }
    var showBreathingUnblock by remember { mutableStateOf(false) }

    val currentCategoryKey = when {
        packageName == null -> "WEBSITE"
        packageName in allowedGroup.packages -> "ALLOWED"
        distractingGroup != null && packageName in distractingGroup.packages -> "DISTRACTING"
        else -> "NONE"
    }
    val categoryLabel = when (currentCategoryKey) {
        "ALLOWED" -> if (isArabic) "مسموح دائماً" else "Always allowed"
        "DISTRACTING" -> if (isArabic) "تطبيق مشتت" else "Distracting"
        "WEBSITE" -> if (isArabic) "موقع ويب" else "Website"
        else -> if (isArabic) "بدون تصنيف" else "None"
    }

    fun sessionApplies(s: FocusSession): Boolean = when {
        packageName != null -> if (s.blockMode == BlockMode.ALLOW_ONLY) packageName !in s.targetPackages else packageName in s.targetPackages
        domainHost != null -> if (s.blockMode == BlockMode.ALLOW_ONLY) DomainMatcher.findBlockedMatch(listOf(domainHost), false, s.targetDomains) == null
        else DomainMatcher.findBlockedMatch(listOf(domainHost), false, DomainMatcher.effectiveDomains(s.targetPackages, s.targetDomains)) != null
        else -> false
    }
    fun savedSessionApplies(saved: SavedSessionRule): Boolean = when {
        packageName != null -> if (saved.blockMode == BlockMode.ALLOW_ONLY) packageName !in saved.targetPackages else packageName in saved.targetPackages
        domainHost != null -> DomainMatcher.findBlockedMatch(listOf(domainHost), false, DomainMatcher.effectiveDomains(saved.targetPackages, saved.targetDomains)) != null
        else -> false
    }
    fun scheduleApplies(r: ScheduleRule): Boolean = when {
        packageName != null -> if (r.blockMode == BlockMode.ALLOW_ONLY) packageName !in r.targetPackages else packageName in r.targetPackages
        domainHost != null -> if (r.blockMode == BlockMode.ALLOW_ONLY) DomainMatcher.findBlockedMatch(listOf(domainHost), false, r.targetDomains) == null
        else DomainMatcher.findBlockedMatch(listOf(domainHost), false, DomainMatcher.effectiveDomains(r.targetPackages, r.targetDomains)) != null
        else -> false
    }
    fun limitApplies(lim: AppLimitRule): Boolean = when {
        packageName != null -> packageName in lim.targetPackages
        domainHost != null -> DomainMatcher.findBlockedMatch(listOf(domainHost), false, DomainMatcher.effectiveDomains(lim.targetPackages, lim.targetDomains)) != null
        else -> false
    }

    val matchingRunningSession = activeSession?.takeIf {
        it.isActive && it.endTimeMillis > now && sessionApplies(it)
    }
    val matchingSaved = savedSessionRules.filter { savedSessionApplies(it) }.filter { saved ->
        matchingRunningSession == null || matchingRunningSession.name != saved.name
    }
    val matchingSchedules = schedules.filter { scheduleApplies(it) }
    val matchingLimits = appLimits.filter { limitApplies(it) }

    val blockingDecision = remember(packageName, domainHost, now, activeSession, schedules, appLimits) {
        when {
            packageName != null -> RuleEvaluator.evaluatePackage(
                packageName = packageName,
                nowMillis = now,
                activeSession = activeSession,
                schedules = schedules,
                appLimits = appLimits,
                usageMinutesProvider = { usageHelper.getTodayUsageMinutes(it) },
                openCountProvider = { usageHelper.getTodayOpenCount(it) },
                exemptPackages = emptySet(),
                openCountSinceProvider = { pkg, sinceMs -> usageHelper.getOpenCountSince(pkg, sinceMs, 0L) }
            )
            domainHost != null -> RuleEvaluator.evaluateWebsite(
                browserPackage = "com.android.chrome",
                detectedCandidates = listOf(domainHost),
                nowMillis = now,
                activeSession = activeSession,
                schedules = schedules,
                appLimits = appLimits,
                blockExplicitSites = false,
                neverAllowedDomains = emptySet(),
                usageMinutesProvider = { usageHelper.getTodayUsageMinutes(it) },
                openCountProvider = { usageHelper.getTodayOpenCount(it) }
            )
            else -> BlockDecision.Allowed
        }
    }
    val isCurrentlyBlocked = blockingDecision is BlockDecision.Blocked
    val isLockedHardMode = (blockingDecision as? BlockDecision.Blocked)?.difficulty == DifficultyLevel.DEEP_FOCUS
    val accent = LocalOpalThemePalette.current.accent

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    OpalCircleIconButton(onClick = onDismiss, size = 46.dp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (packageName != null) {
                    InstalledAppIcon(
                        packageName = packageName,
                        fallbackLabel = targetTitle,
                        size = 66.dp,
                        cornerRadius = 20.dp
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1A2220),
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
                        modifier = Modifier.size(66.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = targetTitle,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))

                Box {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1A1B1D),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = packageName != null) { showCategoryMenu = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = categoryLabel,
                                color = Color(0xFFD1D1D6),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (packageName != null) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF8E8E93), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    if (packageName != null) {
                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false },
                            containerColor = Color(0xFF1A1C1B)
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "تطبيق مشتت" else "Distracting", color = Color.White) },
                                onClick = { showCategoryMenu = false; onSwitchCategory("DISTRACTING") }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "مسموح دائماً" else "Always allowed", color = Color.White) },
                                onClick = { showCategoryMenu = false; onSwitchCategory("ALLOWED") }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "بدون تصنيف" else "None", color = OpalColors.TextSecondary) },
                                onClick = { showCategoryMenu = false; onSwitchCategory("NONE") }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Today stats bar: Unblocks | Screen time | Opens
                Text(
                    text = if (isArabic) "اليوم" else "Today",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0E0F10),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricStatCell(
                            value = "$unblockCount",
                            label = if (isArabic) "فك حظر" else "Unblocks",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(modifier = Modifier.height(34.dp), color = Color.White.copy(alpha = 0.12f))
                        MetricStatCell(
                            value = "${screenTimeMin}m",
                            label = if (isArabic) "وقت الشاشة" else "Screen time",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(modifier = Modifier.height(34.dp), color = Color.White.copy(alpha = 0.12f))
                        MetricStatCell(
                            value = "$openCount",
                            label = if (isArabic) "مرات الفتح" else "Opens",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Rules affecting ONLY this app/website (Active AND Inactive)
                Text(
                    text = if (isArabic) "القواعد المطبقة" else "Rules",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                val hasAnyRules = matchingRunningSession != null ||
                    matchingSaved.isNotEmpty() ||
                    matchingSchedules.isNotEmpty() ||
                    matchingLimits.isNotEmpty()

                if (!hasAnyRules) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF101213),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isArabic) {
                                "لا توجد قواعد مخصصة لهذا العنصر حالياً."
                            } else {
                                "No active or inactive rules currently target this item."
                            },
                            color = OpalColors.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(22.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val cardMod = Modifier.width(182.dp)
                        if (matchingRunningSession != null) {
                            OpalSessionBoxCard(
                                session = matchingRunningSession,
                                now = now,
                                onClick = { onInspectSession(matchingRunningSession) },
                                modifier = cardMod
                            )
                        }
                        matchingSchedules.forEach { rule ->
                            OpalScheduleBoxCard(
                                rule = rule,
                                now = now,
                                onClick = { onInspectSchedule(rule) },
                                modifier = cardMod
                            )
                        }
                        matchingLimits.forEach { lim ->
                            val isOpen = lim.dailyOpenLimit > 0 && lim.dailyTimeLimitMinutes == 0
                            val usedOpens = if (isOpen && packageName != null) {
                                if (lim.openBaselineMillis > 0L) usageHelper.getOpenCountSince(packageName, lim.openBaselineMillis, 0L)
                                else usageHelper.getTodayOpenCount(packageName)
                            } else 0
                            OpalLimitBoxCard(
                                limit = lim,
                                isArabic = isArabic,
                                opensUsedSinceBaseline = usedOpens,
                                onClick = { onInspectLimit(lim, if (isOpen) "OPEN" else "TIME") },
                                modifier = cardMod
                            )
                        }
                        matchingSaved.forEach { saved ->
                            OpalSavedSessionBoxCard(
                                saved = saved,
                                isArabic = isArabic,
                                onClick = { onInspectSavedSession(saved) },
                                modifier = cardMod
                            )
                        }
                    }
                }

                Spacer(Modifier.height(92.dp))
            }

            if (isCurrentlyBlocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    if (isLockedHardMode) {
                        OpalCapsuleButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isArabic) "مقفل بالوضع الصارم" else "Locked by Hard Mode", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OpalCapsuleButton(
                            onClick = { showBreathingUnblock = true },
                            containerColor = Color.White,
                            contentColor = Color(0xFF0A0A0A),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isArabic) "فك الحظر مؤقتاً" else "Unblock", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showBreathingUnblock) {
        OpalBreathingUnblockDialog(
            ruleName = targetTitle,
            isArabic = isArabic,
            onDismiss = { showBreathingUnblock = false },
            onConfirmMinutes = { mins ->
                showBreathingUnblock = false
                onUnblockWithMinutes(mins)
            }
        )
    }
}

@Composable
private fun MetricStatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = OpalColors.RuleDetailGrey, fontSize = 12.sp)
    }
}
