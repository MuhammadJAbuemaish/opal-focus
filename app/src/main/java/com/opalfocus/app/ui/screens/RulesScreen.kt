package com.opalfocus.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import com.opalfocus.app.ui.components.OpalSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.SavedSessionRule
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppIconCluster
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalEditRuleSheet
import com.opalfocus.app.ui.components.OpalHardModeConfirmSheet
import com.opalfocus.app.ui.components.OpalHoldToConfirmButton
import com.opalfocus.app.ui.components.OpalLimitBoxCard
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.OpalProgressCountdownPill
import com.opalfocus.app.ui.components.OpalRuleDetailSheet
import com.opalfocus.app.ui.components.OpalRuleTypeBadge
import com.opalfocus.app.ui.components.OpalSavedSessionBoxCard
import com.opalfocus.app.ui.components.OpalSavedSessionDetailSheet
import com.opalfocus.app.ui.components.OpalScheduleBoxCard
import com.opalfocus.app.ui.components.OpalSessionBoxCard
import com.opalfocus.app.ui.components.OpalSessionDetailSheet
import com.opalfocus.app.ui.components.PinVerifyDialog
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import kotlinx.coroutines.delay
import java.util.Calendar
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
    val savedSessionRules by viewModel.savedSessionRules.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val config by viewModel.protectionConfig.collectAsState()

    var inspectingSession by remember { mutableStateOf<FocusSession?>(null) }
    var inspectingSavedSession by remember { mutableStateOf<SavedSessionRule?>(null) }
    var editingSavedSession by remember { mutableStateOf<SavedSessionRule?>(null) }
    var inspectingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var editingRulePair by remember { mutableStateOf<Pair<ScheduleRule, Boolean>?>(null) }
    var showRuleTypeChooser by remember { mutableStateOf(false) }
    var showSessionCreatorSheet by remember { mutableStateOf(false) }
    var editingLimitPair by remember { mutableStateOf<Pair<AppLimitRule?, String>?>(null) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }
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
                        .clickable { showRuleTypeChooser = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(22.dp))
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Unified 2-Column Opal Rule Grid (Schedules + Time Limits + Open Limits).
            // Rule types chooser only opens when user taps the '+' button.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val combinedCards = RuleEvaluator.collectVisibleRules(
                    nowMillis = now,
                    activeSession = activeSession,
                    schedules = schedules,
                    appLimits = appLimits,
                    savedSessions = savedSessionRules
                )
                if (combinedCards.isEmpty()) {
                    OpalCard {
                        Text(
                            text = if (s.isArabic) "اضغط + لإضافة أول قاعدة أو جلسة أو حد يومي." else "Tap + to add your first Session, Schedule, Time limit, or Open limit.",
                            color = OpalColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    combinedCards.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { entry ->
                                when (entry) {
                                    is RuleEvaluator.VisibleRuleEntry.SessionEntry -> {
                                        OpalSessionBoxCard(
                                            session = entry.session,
                                            now = now,
                                            onClick = { inspectingSession = entry.session },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    is RuleEvaluator.VisibleRuleEntry.SavedSessionEntry -> {
                                        OpalSavedSessionBoxCard(
                                            saved = entry.saved,
                                            isArabic = s.isArabic,
                                            onClick = { inspectingSavedSession = entry.saved },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    is RuleEvaluator.VisibleRuleEntry.ScheduleEntry -> {
                                        OpalScheduleBoxCard(
                                            rule = entry.schedule,
                                            now = now,
                                            onClick = { inspectingRule = entry.schedule },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    is RuleEvaluator.VisibleRuleEntry.LimitEntry -> {
                                        val isOpenType = entry.limit.dailyOpenLimit > 0 && entry.limit.dailyTimeLimitMinutes == 0
                                        val usedOpens = if (isOpenType) {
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
                                            onClick = { editingLimitPair = entry.limit to (if (isOpenType) "OPEN" else "TIME") },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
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
                    name = "Focus Rule",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OpalRuleTypeChooserSheet(
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onPickSession: () -> Unit,
    onPickSchedule: () -> Unit,
    onPickTimeLimit: () -> Unit,
    onPickOpenLimit: () -> Unit
) {
    com.opalfocus.app.ui.components.OpalSafeBottomSheet(
        onBackPressed = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = if (isArabic) "قاعدة جديدة" else "New rule",
                    color = OpalColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.size(34.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RuleTypeSquareCard(
                    icon = Icons.Default.Timer,
                    title = if (isArabic) "جلسة تركيز" else "Session",
                    subtitle = if (isArabic) "مثال: 30د أو دائماً" else "e.g. 30m or Always On",
                    onClick = onPickSession
                )
                RuleTypeSquareCard(
                    icon = Icons.Default.CalendarMonth,
                    title = if (isArabic) "جدول زمني" else "Schedule",
                    subtitle = if (isArabic) "مثال: 9–5 يومياً" else "e.g 9–5, Daily",
                    onClick = onPickSchedule
                )
                RuleTypeSquareCard(
                    icon = Icons.Default.HourglassTop,
                    title = if (isArabic) "حد الوقت" else "Time limit",
                    subtitle = if (isArabic) "مثال: 45د/يوم" else "e.g. 45m/day",
                    onClick = onPickTimeLimit
                )
                RuleTypeSquareCard(
                    icon = Icons.Default.Lock,
                    title = if (isArabic) "حد الفتح" else "Open limit",
                    subtitle = if (isArabic) "مثال: 5 مرات" else "e.g. 5 opens",
                    onClick = onPickOpenLimit
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun RuleTypeSquareCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF191C1A),
        border = BorderStroke(1.dp, OpalColors.CardBorder),
        modifier = Modifier
            .width(142.dp)
            .height(106.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
            Column {
                Text(title, color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = OpalColors.TextSecondary, fontSize = 11.sp, maxLines = 2)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun OpalSessionRuleSheet(
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    appGroups: List<AppGroup>,
    onDismiss: () -> Unit,
    onCommit: (name: String, durationMinutes: Int, packages: Set<String>, domains: Set<String>, hardMode: Boolean) -> Unit,
    initialSaved: SavedSessionRule? = null,
    onDelete: (() -> Unit)? = null
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf(initialSaved?.name ?: "Focus Rule") }
    var durationMinutes by remember { mutableIntStateOf(initialSaved?.durationMinutes ?: 20) }
    var hardMode by remember { mutableStateOf((initialSaved?.difficulty ?: DifficultyLevel.NORMAL) == DifficultyLevel.DEEP_FOCUS) }
    var packages by remember { mutableStateOf(initialSaved?.targetPackages ?: emptySet()) }
    var domains by remember { mutableStateOf(initialSaved?.targetDomains ?: emptySet()) }
    var editingTitle by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showDurationPicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showSessionHardModeConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    com.opalfocus.app.ui.components.OpalSafeBottomSheet(
        onBackPressed = { showDiscardDialog = true },
        fillHeightFraction = 0.89f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable {
                        showDiscardDialog = true
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = s.cancel, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                Text(name, color = OpalColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier.size(36.dp).clip(CircleShape)
                        .alpha(if (isHardLocked) 0.4f else 1f)
                        .clickable(enabled = !isHardLocked) { editingTitle = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                OpalRuleTypeBadge(
                    label = if (s.isArabic) "النوع: جلسة (Session)" else "Rule type: Session"
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth().clickable { showAppPicker = true }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (s.isArabic) "التطبيقات المحظورة" else "Apps Blocked", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppIconCluster(packages = packages, maxVisible = 3)
                        Text("${packages.size} apps", color = OpalColors.TextSecondary, fontSize = 13.sp)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth().clickable { showDurationPicker = true }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (s.isArabic) "لهذه المدة" else "For this long", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Surface(shape = CircleShape, color = Color(0xFF282B2A)) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(RuleEvaluator.formatDurationLabel(durationMinutes, s.isArabic), color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (s.isArabic) "الوضع الصارم" else "Hard mode", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(16.dp))
                        }
                        Text(if (s.isArabic) "لا يمكن فك الحظر قبل انتهاء الوقت" else "No unblocks allowed", color = OpalColors.TextSecondary, fontSize = 12.sp)
                    }
                    OpalSwitch(
                        checked = hardMode,
                        onCheckedChange = { next ->
                            if (next && !hardMode) {
                                showSessionHardModeConfirm = true
                            } else {
                                hardMode = next
                            }
                        }
                    )
                }
            }

            OpalHoldToConfirmButton(
                idleText = if (s.isArabic) "اضغط مطولاً للتأكيد" else "Hold to commit",
                holdingText = if (s.isArabic) "استمر بالضغط..." else "Keep holding...",
                doneText = if (s.isArabic) "تم" else "Done",
                accentColor = OpalColors.MintSage,
                baseColor = Color(0xFF2B352D),
                textColor = OpalColors.PrimaryWhite,
                holdDurationMs = 1300,
                enabled = packages.isNotEmpty() || domains.isNotEmpty(),
                onConfirmed = {
                    onCommit(name.ifBlank { "Focus Rule" }, durationMinutes, packages, domains, hardMode)
                }
            )
            if (onDelete != null) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (s.isArabic) "حذف القاعدة" else "Delete rule", color = OpalColors.Crimson)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showSessionHardModeConfirm) {
        OpalHardModeConfirmSheet(
            title = if (s.isArabic) "تفعيل الوضع الصارم للجلسة؟" else "Hard mode — No way out",
            subtitle = if (s.isArabic) {
                "عند بدء الجلسة في الوضع الصارم، يغلق التطبيق كل طرق الإيقاف المبكر حتى ينتهي العداد بالكامل."
            } else {
                "You can't turn this off. Once the session starts, there is no early exit until the timer reaches zero."
            },
            bullets = if (s.isArabic) {
                listOf(
                    "لا يُسمح بأي استراحة أو فك حظر للتطبيقات والمواقع المحددة.",
                    "لا يمكنك إنهاء الجلسة أو حذف هذه القاعدة أثناء تشغيلها.",
                    "يدخل الجهاز في وضع التركيز الصارم حتى انتهاء المدة المحددة."
                )
            } else {
                listOf(
                    "No breaks or temporary unblocks are allowed for blocked apps or sites.",
                    "You cannot cancel the session, edit limits, or delete the rule while active.",
                    "Protection shields stay locked until the focus countdown completes."
                )
            },
            isArabic = s.isArabic,
            onConfirm = {
                hardMode = true
                showSessionHardModeConfirm = false
            },
            onDismiss = { showSessionHardModeConfirm = false }
        )
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = OpalColors.Surface,
            title = { Text(if (s.isArabic) "حذف الجلسة؟" else "Delete session rule?", color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(if (s.isArabic) "هل تريد حذف \"$name\"؟" else "Delete \"$name\"?", color = OpalColors.TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = { showDeleteConfirm = false; onDelete() },
                    containerColor = OpalColors.Crimson,
                    contentColor = Color.White,
                    modifier = Modifier.height(40.dp)
                ) { Text(if (s.isArabic) "حذف" else "Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(s.cancel) } }
        )
    }

    if (editingTitle) {
        AlertDialog(
            onDismissRequest = { editingTitle = false },
            containerColor = OpalColors.Surface,
            title = { Text(s.sessionNameLabel, color = OpalColors.TextPrimary) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                OpalCapsuleButton(onClick = { editingTitle = false }, modifier = Modifier.height(40.dp)) {
                    Text(s.save, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = name,
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = packages,
            initialDomains = domains,
            onDismiss = { showAppPicker = false },
            onConfirm = { showAppPicker = false },
            onConfirmWithDomains = { pkgs, doms ->
                packages = pkgs
                domains = doms
                showAppPicker = false
            }
        )
    }

    if (showDurationPicker) {
        com.opalfocus.app.ui.components.OpalDurationWheelDialog(
            title = if (s.isArabic) "لهذه المدة" else "For this long",
            durationsMinutes = RuleEvaluator.SESSION_DURATIONS_MINUTES,
            selectedMinutes = durationMinutes,
            isArabic = s.isArabic,
            confirmLabel = s.save,
            cancelLabel = s.cancel,
            onDismiss = { showDurationPicker = false },
            onConfirm = { picked ->
                durationMinutes = picked
                showDurationPicker = false
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = OpalColors.Surface,
            title = { Text(if (s.isArabic) "مغادرة هذه الشاشة؟" else "Leave this flow?", color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(if (s.isArabic) "سيتم فقدان التغييرات غير المحفوظة." else "Your progress will be lost.", color = OpalColors.TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false; onDismiss() }) {
                    Text(if (s.isArabic) "مغادرة" else "Leave", color = OpalColors.Crimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(if (s.isArabic) "إلغاء" else "Cancel", color = OpalColors.TextPrimary)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun OpalLimitRuleSheet(
    initialLimit: AppLimitRule?,
    initialFocusMode: String,
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    appGroups: List<AppGroup>,
    onDismiss: () -> Unit,
    onSave: (AppLimitRule) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val s = LocalStrings.current
    val isOpenMode = initialFocusMode == "OPEN"
    var name by remember { mutableStateOf(initialLimit?.name ?: if (isOpenMode) "Stop By" else "Time Limit") }
    var timeLimitMin by remember { mutableIntStateOf(initialLimit?.dailyTimeLimitMinutes ?: if (isOpenMode) 0 else 45) }
    var openLimit by remember { mutableIntStateOf((initialLimit?.dailyOpenLimit ?: if (isOpenMode) 10 else 0).let { if (isOpenMode) it.coerceIn(1, 10) else it }) }
    var perOpenMin by remember { mutableIntStateOf(initialLimit?.perOpenLimitMinutes?.takeIf { it > 0 } ?: 5) }
    var days by remember { mutableStateOf(initialLimit?.daysOfWeek ?: setOf(1, 2, 3, 4, 5, 6, 7)) }
    var hardMode by remember { mutableStateOf((initialLimit?.difficulty ?: DifficultyLevel.DEEP_FOCUS) == DifficultyLevel.DEEP_FOCUS) }
    var packages by remember { mutableStateOf(initialLimit?.targetPackages ?: emptySet()) }
    var domains by remember { mutableStateOf(initialLimit?.targetDomains ?: emptySet()) }
    var isEnabled by remember { mutableStateOf(initialLimit?.isEnabled ?: true) }
    var editingTitle by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var showTimeWheel by remember { mutableStateOf(false) }
    var showPerOpenWheel by remember { mutableStateOf(false) }
    var showUntilWheel by remember { mutableStateOf(false) }
    var untilMinutes by remember { mutableIntStateOf(if (!isOpenMode) (initialLimit?.perOpenLimitMinutes ?: 0) else 0) } // 0 = Tomorrow (default), or 5..720 mins
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showLimitHardModeConfirm by remember { mutableStateOf(false) }
    val isHardLocked = initialLimit != null && RuleEvaluator.isLimitHardModeLocked(initialLimit, System.currentTimeMillis())
    val hasChanges = packages != (initialLimit?.targetPackages ?: emptySet<String>()) ||
        name != (initialLimit?.name ?: if (isOpenMode) "Stop By" else "Time Limit") ||
        timeLimitMin != (initialLimit?.dailyTimeLimitMinutes ?: if (isOpenMode) 0 else 45) ||
        openLimit != (initialLimit?.dailyOpenLimit ?: if (isOpenMode) 10 else 0) ||
        perOpenMin != (initialLimit?.perOpenLimitMinutes ?: 5) ||
        days != (initialLimit?.daysOfWeek ?: setOf(1, 2, 3, 4, 5, 6, 7)) ||
        hardMode != ((initialLimit?.difficulty ?: DifficultyLevel.DEEP_FOCUS) == DifficultyLevel.DEEP_FOCUS)

    com.opalfocus.app.ui.components.OpalSafeBottomSheet(
        onBackPressed = { showDiscardDialog = true },
        fillHeightFraction = 0.89f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable {
                        showDiscardDialog = true
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = s.cancel, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                Text(name, color = OpalColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier.size(36.dp).clip(CircleShape)
                        .alpha(if (isHardLocked) 0.4f else 1f)
                        .clickable(enabled = !isHardLocked) { editingTitle = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                OpalRuleTypeBadge(
                    label = when {
                        isOpenMode && s.isArabic -> "النوع: حد الفتح (Open limit)"
                        isOpenMode -> "Rule type: Open limit"
                        s.isArabic -> "النوع: حد الوقت (Time limit)"
                        else -> "Rule type: Time limit"
                    }
                )
            }

            if (isHardLocked) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF221417),
                    border = BorderStroke(1.dp, OpalColors.Crimson.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (s.isArabic) {
                                "هذه القاعدة مقفولة بالوضع الصارم اليوم — لا يمكن تعطيلها أو حذفها."
                            } else {
                                "Locked by Hard Mode today — cannot be paused, weakened, or deleted."
                            },
                            color = OpalColors.TextPrimary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Apps selector box
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
                    .alpha(if (isHardLocked) 0.55f else 1f)
                    .clickable(enabled = !isHardLocked) { showPicker = true }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (s.isArabic) "التطبيقات" else "Apps", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppIconCluster(packages = packages, maxVisible = 3)
                        Text("${packages.size} apps", color = OpalColors.TextSecondary, fontSize = 13.sp)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (isOpenMode) {
                // Opal Open Limit Box: App opens Daily (- 10 +) + For up to Per open (5m v)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF191B1A),
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(if (s.isArabic) "مرات فتح التطبيق" else "App opens", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (s.isArabic) "يومياً" else "Daily", color = OpalColors.TextSecondary, fontSize = 12.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF282B2A),
                                    modifier = Modifier.size(34.dp).clip(CircleShape)
                                        .alpha(if (isHardLocked) 0.4f else 1f)
                                        .clickable(enabled = !isHardLocked) { openLimit = (openLimit - 1).coerceAtLeast(1) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Remove, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Surface(shape = RoundedCornerShape(10.dp), color = OpalColors.PrimaryWhite) {
                                    Text(
                                        text = "$openLimit",
                                        color = Color.Black,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF282B2A),
                                    modifier = Modifier.size(34.dp).clip(CircleShape)
                                        .alpha(if (isHardLocked) 0.4f else 1f)
                                        .clickable(enabled = !isHardLocked) { openLimit = (openLimit + 1).coerceAtMost(10) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isHardLocked) 0.55f else 1f)
                                .clickable(enabled = !isHardLocked) { showPerOpenWheel = true },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(if (s.isArabic) "بحد أقصى" else "For up to", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (s.isArabic) "لكل مرة فتح (حتى 1 ساعة)" else "Per open (up to 1 hr)", color = OpalColors.TextSecondary, fontSize = 12.sp)
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF282B2A)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = RuleEvaluator.formatDurationLabel(perOpenMin.coerceIn(1, 60), s.isArabic),
                                        color = OpalColors.MintSage,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                // Opal Time Limit Box: Time Allowed + Until dropdown ("Tomorrow", 5m .. 12h)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF191B1A),
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isHardLocked) 0.55f else 1f)
                                .clickable(enabled = !isHardLocked) { showTimeWheel = true },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (s.isArabic) "الوقت المسموح" else "Time Allowed", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Surface(shape = CircleShape, color = Color(0xFF282B2A)) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = RuleEvaluator.formatDurationLabel(timeLimitMin.coerceAtLeast(5), s.isArabic),
                                        color = OpalColors.MintSage,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        androidx.compose.material3.HorizontalDivider(color = OpalColors.CardBorder)

                        val untilOptions = remember { listOf(0, 5, 15, 30, 45, 60, 120, 180, 360, 720) }
                        val formatUntil: (Int, Boolean) -> String = { v, ar ->
                            if (v == 0) (if (ar) "غداً" else "Tomorrow")
                            else RuleEvaluator.formatDurationLabel(v, ar)
                        }
                        val untilLabel = formatUntil(untilMinutes, s.isArabic)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isHardLocked) 0.55f else 1f)
                                .clickable(enabled = !isHardLocked) { showUntilWheel = true },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (s.isArabic) "حتى" else "Until", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Surface(shape = CircleShape, color = Color(0xFF282B2A)) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(untilLabel, color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            // On these days M T W T F S S
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(if (s.isArabic) "في هذه الأيام:" else "On these days:", color = OpalColors.TextPrimary, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val dayPairs = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
                        dayPairs.forEach { (iso, lbl) ->
                            val selected = iso in days
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .alpha(if (isHardLocked) 0.55f else 1f)
                                    .background(if (selected) OpalColors.PrimaryWhite else Color(0xFF232624))
                                    .clickable(enabled = !isHardLocked) { days = if (selected && days.size > 1) days - iso else days + iso },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (selected) Color.Black else OpalColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Hard mode switch
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (s.isArabic) "الوضع الصارم" else "Hard mode", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = if (isOpenMode) {
                                if (s.isArabic) "ممنوع إعادة التعيين" else "No resets allowed"
                            } else {
                                if (s.isArabic) "ممنوع فك الحظر" else "No unblocks allowed"
                            },
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    OpalSwitch(
                        checked = hardMode,
                        enabled = !isHardLocked,
                        onCheckedChange = { next ->
                            if (isHardLocked) return@OpalSwitch
                            if (next && !hardMode) {
                                showLimitHardModeConfirm = true
                            } else {
                                hardMode = next
                            }
                        }
                    )
                }
            }

            if (!isHardLocked) {
                OpalHoldToConfirmButton(
                    idleText = if (s.isArabic) "اضغط مطولاً للحفظ والالتزام" else "Hold to commit",
                    holdingText = if (s.isArabic) "استمر بالضغط..." else "Keep holding...",
                    accentColor = OpalColors.MintSage,
                    baseColor = Color(0xFF2B352D),
                    textColor = OpalColors.PrimaryWhite,
                    holdDurationMs = 1200,
                    enabled = (packages.isNotEmpty() || domains.isNotEmpty()) && (timeLimitMin > 0 || openLimit > 0),
                    onConfirmed = {
                        val baseline = if (isOpenMode) {
                            if (initialLimit == null ||
                                initialLimit.dailyOpenLimit != openLimit ||
                                initialLimit.targetPackages != packages ||
                                !initialLimit.isEnabled
                            ) {
                                System.currentTimeMillis()
                            } else {
                                initialLimit.openBaselineMillis
                            }
                        } else {
                            0L
                        }
                        onSave(
                            AppLimitRule(
                                id = initialLimit?.id ?: UUID.randomUUID().toString(),
                                name = name.ifBlank { if (isOpenMode) "Stop By" else "Time Limit" },
                                targetPackages = packages,
                                dailyTimeLimitMinutes = if (isOpenMode) 0 else timeLimitMin.coerceAtLeast(5),
                                dailyOpenLimit = if (isOpenMode) openLimit.coerceAtLeast(1) else 0,
                                difficulty = if (hardMode) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL,
                                isEnabled = true,
                                perOpenLimitMinutes = if (isOpenMode) perOpenMin else untilMinutes,
                                daysOfWeek = days,
                                snoozedUntilMillis = 0L,
                                targetDomains = domains,
                                openBaselineMillis = baseline
                            )
                        )
                    }
                )
            } else {
                OpalCapsuleButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (s.isArabic) "مقفل بالوضع الصارم" else "Locked by Hard Mode",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (initialLimit != null && onDelete != null && !isHardLocked) {
                var showLimitDeleteConfirm by remember { mutableStateOf(false) }
                var showLimitEnableConfirm by remember { mutableStateOf(false) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = {
                        if (isEnabled) {
                            isEnabled = false
                            onSave(initialLimit.copy(isEnabled = false))
                        } else {
                            showLimitEnableConfirm = true
                        }
                    }) {
                        Text(
                            text = if (isEnabled) (if (s.isArabic) "إيقاف القاعدة" else "Pause rule") else (if (s.isArabic) "تشغيل القاعدة" else "Resume rule"),
                            color = OpalColors.Amber
                        )
                    }
                    TextButton(onClick = { showLimitDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (s.isArabic) "حذف القاعدة" else "Delete rule", color = OpalColors.Crimson)
                    }
                }
                if (showLimitDeleteConfirm) {
                    AlertDialog(
                        onDismissRequest = { showLimitDeleteConfirm = false },
                        containerColor = OpalColors.Surface,
                        title = { Text(if (s.isArabic) "حذف الحد اليومي؟" else "Delete daily limit?", color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold) },
                        text = { Text(if (s.isArabic) "هل أنت متأكد من حذف \"$name\"؟" else "Are you sure you want to delete \"$name\"?", color = OpalColors.TextSecondary, fontSize = 13.sp) },
                        confirmButton = {
                            OpalCapsuleButton(
                                onClick = { showLimitDeleteConfirm = false; onDelete() },
                                containerColor = OpalColors.Crimson,
                                contentColor = Color.White,
                                modifier = Modifier.height(40.dp)
                            ) { Text(if (s.isArabic) "حذف" else "Delete", fontWeight = FontWeight.Bold) }
                        },
                        dismissButton = { TextButton(onClick = { showLimitDeleteConfirm = false }) { Text(s.cancel) } }
                    )
                }
                if (showLimitEnableConfirm) {
                    AlertDialog(
                        onDismissRequest = { showLimitEnableConfirm = false },
                        containerColor = OpalColors.Surface,
                        title = { Text(if (s.isArabic) "تفعيل الحد اليومي؟" else "Enable daily limit?", color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold) },
                        text = { Text(if (s.isArabic) "سيتم تفعيل \"$name\" ومراقبة الحد اليومي فوراً." else "Turn \"$name\" on now?", color = OpalColors.TextSecondary, fontSize = 13.sp) },
                        confirmButton = {
                            OpalCapsuleButton(
                                onClick = {
                                    showLimitEnableConfirm = false
                                    isEnabled = true
                                    onSave(initialLimit.copy(isEnabled = true))
                                },
                                modifier = Modifier.height(40.dp)
                            ) { Text(if (s.isArabic) "تفعيل" else "Enable", fontWeight = FontWeight.Bold) }
                        },
                        dismissButton = { TextButton(onClick = { showLimitEnableConfirm = false }) { Text(s.cancel) } }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (editingTitle) {
        AlertDialog(
            onDismissRequest = { editingTitle = false },
            containerColor = OpalColors.Surface,
            title = { Text(s.sessionNameLabel, color = OpalColors.TextPrimary) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                OpalCapsuleButton(onClick = { editingTitle = false }, modifier = Modifier.height(40.dp)) {
                    Text(s.save, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showPicker) {
        AppPickerDialog(
            title = name,
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = packages,
            initialDomains = domains,
            onDismiss = { showPicker = false },
            onConfirm = { showPicker = false },
            onConfirmWithDomains = { pkgs, doms ->
                packages = pkgs
                domains = doms
                showPicker = false
            }
        )
    }

    if (showPerOpenWheel) {
        val perOpenRange = remember { (1..60).toList() }
        com.opalfocus.app.ui.components.OpalDurationWheelDialog(
            title = if (s.isArabic) "بحد أقصى لكل فتح" else "For up to",
            durationsMinutes = perOpenRange,
            selectedMinutes = perOpenMin.coerceIn(1, 60),
            isArabic = s.isArabic,
            confirmLabel = s.save,
            cancelLabel = s.cancel,
            onDismiss = { showPerOpenWheel = false },
            onConfirm = { picked ->
                perOpenMin = picked
                showPerOpenWheel = false
            }
        )
    }

    if (showUntilWheel) {
        val untilOptions = remember { listOf(0, 5, 15, 30, 45, 60, 120, 180, 360, 720) }
        com.opalfocus.app.ui.components.OpalDurationWheelDialog(
            title = if (s.isArabic) "حتى" else "Until",
            durationsMinutes = untilOptions,
            selectedMinutes = untilMinutes,
            isArabic = s.isArabic,
            confirmLabel = s.save,
            cancelLabel = s.cancel,
            onDismiss = { showUntilWheel = false },
            onConfirm = { picked ->
                untilMinutes = picked
                showUntilWheel = false
            },
            labelFormatter = { v, ar ->
                if (v == 0) (if (ar) "غداً" else "Tomorrow")
                else RuleEvaluator.formatDurationLabel(v, ar)
            }
        )
    }

    if (showTimeWheel) {
        com.opalfocus.app.ui.components.OpalDurationWheelDialog(
            title = if (s.isArabic) "الوقت المسموح يومياً" else "Time Allowed",
            durationsMinutes = RuleEvaluator.TIME_LIMIT_MINUTES,
            selectedMinutes = timeLimitMin.coerceAtLeast(5),
            isArabic = s.isArabic,
            confirmLabel = s.save,
            cancelLabel = s.cancel,
            onDismiss = { showTimeWheel = false },
            onConfirm = { picked ->
                timeLimitMin = picked
                showTimeWheel = false
            }
        )
    }

    if (showLimitHardModeConfirm) {
        OpalHardModeConfirmSheet(
            title = if (s.isArabic) "تفعيل الوضع الصارم للحد اليومي؟" else "Hard mode — No resets allowed",
            subtitle = if (s.isArabic) {
                "في الوضع الصارم، بمجرد استهلاك حدك اليومي أو فتح التطبيقات المسموحة لا يمكن تمديد الوقت أو إلغاء القاعدة."
            } else {
                "No resets allowed. Once your daily time or open limit triggers, you cannot bypass or delete this rule until midnight."
            },
            bullets = if (s.isArabic) {
                listOf(
                    "لا يمكن تمديد الوقت أو أخذ استراحات إضافية بعد انتهاء الحد.",
                    "لا يمكنك حذف القاعدة أو إيقافها في أيام التفعيل النشطة حتى منتصف الليل.",
                    "تلتزم بالحد اليومي بدقة دون أي استثناءات."
                )
            } else {
                listOf(
                    "No breaks or time extensions once the limit is reached.",
                    "Cannot be paused, weakened, or deleted on active days until midnight reset.",
                    "Protection remains enforced across every launch attempt."
                )
            },
            isArabic = s.isArabic,
            onConfirm = {
                hardMode = true
                showLimitHardModeConfirm = false
            },
            onDismiss = { showLimitHardModeConfirm = false }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = OpalColors.Surface,
            title = { Text(if (s.isArabic) "مغادرة هذه الشاشة؟" else "Leave this flow?", color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(if (s.isArabic) "سيتم فقدان التغييرات غير المحفوظة." else "Your progress will be lost.", color = OpalColors.TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false; onDismiss() }) {
                    Text(if (s.isArabic) "مغادرة" else "Leave", color = OpalColors.Crimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(if (s.isArabic) "إلغاء" else "Cancel", color = OpalColors.TextPrimary)
                }
            }
        )
    }
}
