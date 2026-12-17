package com.opalfocus.app.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.AlertDialog
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.ProtectionConfig
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppCategoryBox
import com.opalfocus.app.ui.components.AppIconCluster
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.LockedAppBadge
import com.opalfocus.app.ui.components.OpalAppPickerRow
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalEditRuleSheet
import com.opalfocus.app.ui.components.OpalHoldToConfirmButton
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.OpalProgressCountdownPill
import com.opalfocus.app.ui.components.OpalRuleDetailSheet
import com.opalfocus.app.ui.components.OpalSafeBottomSheet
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
    val context = LocalContext.current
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
    var showNeverAllowedSheet by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun runGuarded(action: () -> Unit) {
        if (!protectionConfig.pinCode.isNullOrBlank()) {
            pendingPinAction = action
        } else {
            action()
        }
    }

    val biometricLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            showNeverAllowedSheet = true
        }
    }

    fun openNeverAllowedGuarded() {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        @Suppress("DEPRECATION")
        val authIntent = keyguard?.createConfirmDeviceCredentialIntent(
            if (s.isArabic) "التحقق لفتح الممنوع دائماً" else "Unlock Never allowed",
            if (s.isArabic) "استخدم البصمة أو رمز قفل الهاتف للمتابعة" else "Verify fingerprint or screen lock to manage permanently blocked apps & websites"
        )
        when {
            !protectionConfig.pinCode.isNullOrBlank() -> runGuarded { showNeverAllowedSheet = true }
            authIntent != null -> biometricLauncher.launch(authIntent)
            else -> showNeverAllowedSheet = true
        }
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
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

                    NeverAllowedHiddenBox(
                        isArabic = s.isArabic,
                        itemCount = protectionConfig.neverAllowedPackages.size +
                            protectionConfig.blockedDomains.size +
                            (if (protectionConfig.blockAdultWebsites) 1 else 0),
                        onClick = ::openNeverAllowedGuarded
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

    if (showNeverAllowedSheet) {
        NeverAllowedSheet(
            config = protectionConfig,
            installedApps = installedApps,
            appGroups = appGroups,
            isArabic = s.isArabic,
            onDismiss = { showNeverAllowedSheet = false },
            onSaveConfig = { updated ->
                viewModel.updateProtectionConfig(updated)
            }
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
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onRemovePackage: (String) -> Unit,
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
                if (appsInBox.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isArabic) "لم تُضف تطبيقات في هذه القائمة بعد" else "No apps added to this box yet",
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
                    text = if (isArabic) "الحدود اليومية (الوقت وعدد الفتح)" else "Daily Limits",
                    color = OpalColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isArabic) "يتم حظر التطبيق تلقائياً بمجرد استهلاك المدة المسموحة أو عدد مرات الفتح اليومية." else "Apps lock automatically once daily allowed time or open limit is reached.",
                color = OpalColors.TextSecondary,
                fontSize = 13.sp
            )
            if (limits.isEmpty()) {
                Text(
                    text = if (isArabic) "لا توجد حدود يومية مضافة بعد." else "No daily limits added yet.",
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
                                        if (isNotEmpty()) append(" • ")
                                        append(if (isArabic) "${rule.dailyOpenLimit} فتحات" else "${rule.dailyOpenLimit} opens")
                                    }
                                }
                                Text(summary, color = OpalColors.TextSecondary, fontSize = 12.sp)
                            }
                            Switch(
                                checked = rule.isEnabled,
                                onCheckedChange = { onToggleLimit(rule.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.Black,
                                    checkedTrackColor = OpalColors.MintSage
                                )
                            )
                        }
                    }
                }
            }
            OpalCapsuleButton(onClick = onOpenRulesManager, modifier = Modifier.fillMaxWidth()) {
                Text(if (isArabic) "إدارة أو إضافة حد يومي" else "Manage / Add Daily Limit", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun NeverAllowedHiddenBox(
    isArabic: Boolean,
    itemCount: Int,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(172.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(34.dp),
            color = Color(0xFF141414),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
            modifier = Modifier.size(172.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Full edge-to-edge blurred frosted glass layer: Modifier.blur on API 31+, layered radialGradients below API 31
                val glassModifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF17181A))
                    .let { base ->
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            base.blur(20.dp)
                        } else {
                            base
                        }
                    }
                Box(modifier = glassModifier) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        val blobs = listOf(
                            androidx.compose.ui.geometry.Offset(size.width * 0.28f, size.height * 0.28f) to size.width * 0.44f,
                            androidx.compose.ui.geometry.Offset(size.width * 0.74f, size.height * 0.30f) to size.width * 0.38f,
                            androidx.compose.ui.geometry.Offset(size.width * 0.32f, size.height * 0.74f) to size.width * 0.40f,
                            androidx.compose.ui.geometry.Offset(size.width * 0.76f, size.height * 0.72f) to size.width * 0.36f
                        )
                        blobs.forEach { (centerPt, rad) ->
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.11f), Color.Transparent),
                                    center = centerPt,
                                    radius = rad
                                ),
                                radius = rad,
                                center = centerPt
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = Color(0xFFE5E7EB),
                        modifier = Modifier.size(34.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color(0xFFD1D5DB),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (isArabic) "ممنوع دائماً" else "Never allowed",
            color = OpalColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = when {
                isArabic && itemCount > 0 -> "مخفي ($itemCount)"
                isArabic -> "مخفي"
                itemCount > 0 -> "Hidden • $itemCount"
                else -> "Hidden"
            },
            color = OpalColors.TextSecondary,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NeverAllowedSheet(
    config: ProtectionConfig,
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    appGroups: List<AppGroup>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSaveConfig: (ProtectionConfig) -> Unit
) {
    var showAddAppOrWebsiteSheet by remember { mutableStateOf(false) }
    var pendingDisableAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    OpalSafeBottomSheet(
        onBackPressed = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(22.dp))
                Text(
                    text = if (isArabic) "ممنوع دائماً" else "Never allowed",
                    color = OpalColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isArabic) "حظر نهائي 24/7 للتطبيقات والمواقع المحددة ومواقع حرام عبر المتصفحات." else "Permanently blocks selected apps, websites, and explicit content 24/7.",
                color = OpalColors.TextSecondary,
                fontSize = 13.sp
            )

            // Control 1: Toggle switch ("Block explicit websites" / "حجب مواقع حرام")
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1A1B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isArabic) "حجب مواقع حرام" else "Block explicit websites",
                                color = OpalColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isArabic) "حظر تلقائي للمواقع والبحث المخالف في المتصفحات وبحث جوجل" else "Instant browser & Google Search filtering",
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = config.blockAdultWebsites,
                        onCheckedChange = { checked ->
                            if (checked) {
                                onSaveConfig(config.copy(blockAdultWebsites = true))
                            } else {
                                pendingDisableAction = { onSaveConfig(config.copy(blockAdultWebsites = false)) }
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = OpalColors.MintSage
                        )
                    )
                }
            }

            // Control 2: "Add app or website" button opening Opal's 2-Tab Apps | Websites sheet
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1A1B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showAddAppOrWebsiteSheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "إضافة تطبيق أو موقع" else "Add app or website",
                            color = OpalColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isArabic) {
                                "${config.neverAllowedPackages.size} تطبيق • ${config.blockedDomains.size} موقع محظور"
                            } else {
                                "${config.neverAllowedPackages.size} apps • ${config.blockedDomains.size} websites blocked"
                            },
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppIconCluster(packages = config.neverAllowedPackages, maxVisible = 3)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(OpalColors.MintSage),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (config.blockedDomains.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    config.blockedDomains.sorted().forEach { domain ->
                        FilterChip(
                            selected = true,
                            onClick = {
                                pendingDisableAction = { onSaveConfig(config.copy(blockedDomains = config.blockedDomains - domain)) }
                            },
                            label = { Text(domain, fontSize = 12.sp) },
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }
            }

            OpalCapsuleButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isArabic) "تم" else "Done", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showAddAppOrWebsiteSheet) {
        AddAppOrWebsiteSheet(
            config = config,
            installedApps = installedApps,
            isArabic = isArabic,
            onDismiss = { showAddAppOrWebsiteSheet = false },
            onSaveConfig = onSaveConfig
        )
    }

    pendingDisableAction?.let { disableAction ->
        AlertDialog(
            onDismissRequest = { pendingDisableAction = null },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (isArabic) "تأكيد إزالة الحماية" else "Confirm Unlock",
                    color = OpalColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isArabic) {
                            "لمنع الإلغاء المتسرع لحجب المواقع المحظورة، اضغط مطولاً للتأكيد."
                        } else {
                            "To prevent impulsive disabling of Never Allowed locks, hold below to confirm."
                        },
                        color = OpalColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    OpalHoldToConfirmButton(
                        idleText = if (isArabic) "اضغط مطولاً لتعطيل الحظر" else "Hold to disable lock",
                        holdingText = if (isArabic) "استمر بالضغط..." else "Keep holding...",
                        doneText = if (isArabic) "تم" else "Done",
                        accentColor = OpalColors.Crimson,
                        baseColor = Color(0xFF1F242D),
                        holdDurationMs = 1500,
                        onConfirmed = {
                            pendingDisableAction = null
                            disableAction()
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingDisableAction = null }) {
                    Text(if (isArabic) "تراجع" else "Never mind", color = OpalColors.TextSecondary)
                }
            }
        )
    }
}

/**
 * Exact match to Opal's 2-Tab "Add app or website" modal inside Never Allowed:
 * - Tab 0 ("Apps"): Search & permanently lock installed apps
 * - Tab 1 ("Websites"): Blocked domains list + "+ Add manually" manual URL input
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddAppOrWebsiteSheet(
    config: ProtectionConfig,
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSaveConfig: (ProtectionConfig) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Apps, 1 = Websites
    var search by remember { mutableStateOf("") }
    var showManualInput by remember { mutableStateOf(false) }
    var domainInput by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, search, config.neverAllowedPackages) {
        val list = if (search.isBlank()) installedApps else installedApps.filter {
            it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true)
        }
        list.sortedByDescending { it.packageName in config.neverAllowedPackages }
    }

    val commitDomain = {
        val clean = com.opalfocus.app.service.WebBlocker.sanitizeDomain(domainInput)
        if (clean != null && clean.contains(".")) {
            onSaveConfig(config.copy(blockedDomains = config.blockedDomains + clean))
            domainInput = ""
            showManualInput = false
        }
    }

    com.opalfocus.app.ui.components.OpalSafeBottomSheet(
        onBackPressed = {
            if (domainInput.isNotBlank()) commitDomain()
            onDismiss()
        },
        fillHeightFraction = 0.92f
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp),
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

            // Top bar: Circular X left | Centered Title ("Add apps & websites")
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier
                        .size(38.dp)
                        .align(Alignment.CenterStart)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = if (isArabic) "إضافة تطبيقات ومواقع" else "Add apps & websites",
                    color = OpalColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // 2-Tab Segmented Switcher matching screenshot: ✓ Apps | Websites
            Surface(
                shape = CircleShape,
                color = Color(0xFF171A19),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    val tabs = listOf(
                        if (isArabic) "التطبيقات" else "Apps",
                        if (isArabic) "المواقع" else "Websites"
                    )
                    tabs.forEachIndexed { idx, label ->
                        val selected = activeTab == idx
                        Surface(
                            shape = CircleShape,
                            color = if (selected) Color(0xFF292C2B) else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { activeTab = idx }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = OpalColors.TextPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = label,
                                    color = if (selected) OpalColors.TextPrimary else OpalColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            if (activeTab == 0) {
                androidx.compose.material3.OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(if (isArabic) "بحث" else "Search", color = OpalColors.TextSecondary, fontSize = 15.sp) },
                    trailingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(20.dp)) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF191C1B),
                        unfocusedContainerColor = Color(0xFF161918),
                        focusedBorderColor = Color(0x38FFFFFF),
                        unfocusedBorderColor = OpalColors.CardBorder,
                        focusedTextColor = OpalColors.TextPrimary,
                        unfocusedTextColor = OpalColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF141716),
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val blocked = app.packageName in config.neverAllowedPackages
                            OpalAppPickerRow(
                                app = app,
                                isChecked = blocked,
                                isArabic = isArabic,
                                checkColor = OpalColors.Crimson,
                                onToggle = {
                                    val updated = if (blocked) {
                                        config.neverAllowedPackages - app.packageName
                                    } else {
                                        config.neverAllowedPackages + app.packageName
                                    }
                                    onSaveConfig(config.copy(neverAllowedPackages = updated))
                                }
                            )
                        }
                    }
                }
            } else {
                // Websites tab: "+ Add manually" opens dedicated "Add Website" modal matching Opal
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OpalColors.SurfaceElevated,
                    border = BorderStroke(1.dp, OpalColors.MintSage.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showManualInput = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(OpalColors.MintSage),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = if (isArabic) "إضافة موقع يدوياً" else "Add manually",
                            color = OpalColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (showManualInput) {
                    AlertDialog(
                        onDismissRequest = { showManualInput = false },
                        containerColor = Color(0xFF151817),
                        title = {
                            Text(
                                text = if (isArabic) "إضافة موقع" else "Add Website",
                                color = OpalColors.TextPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = domainInput,
                                    onValueChange = { domainInput = it },
                                    placeholder = { Text(if (isArabic) "مثال: e.g. example.com" else "e.g. example.com", fontSize = 14.sp) },
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        imeAction = androidx.compose.ui.text.input.ImeAction.Done
                                    ),
                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                        onDone = { commitDomain() }
                                    ),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            OpalCapsuleButton(
                                onClick = commitDomain,
                                containerColor = OpalColors.PrimaryWhite,
                                contentColor = Color.Black,
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(if (isArabic) "إضافة" else "Add", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showManualInput = false }) {
                                Text(if (isArabic) "إلغاء" else "Cancel", color = OpalColors.TextSecondary)
                            }
                        }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (config.blockedDomains.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            config.blockedDomains.sorted().forEach { domain ->
                                FilterChip(
                                    selected = true,
                                    onClick = { onSaveConfig(config.copy(blockedDomains = config.blockedDomains - domain)) },
                                    label = { Text(domain, fontSize = 12.sp) },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF28171B),
                                        selectedLabelColor = OpalColors.TextPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            OpalCapsuleButton(
                onClick = {
                    if (domainInput.isNotBlank()) commitDomain()
                    onDismiss()
                },
                containerColor = OpalColors.PrimaryWhite,
                contentColor = Color.Black,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isArabic) "تم" else "Done", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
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
                text = if (!rule.isEnabled && s.isArabic) "متوقف" else pillText,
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
                    if (s.isArabic) "متوقف مؤقتاً" else "Paused • Tap to configure"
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
                text = if (isArabic) "إضافة قاعدة" else "Add Rule",
                color = OpalColors.TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
