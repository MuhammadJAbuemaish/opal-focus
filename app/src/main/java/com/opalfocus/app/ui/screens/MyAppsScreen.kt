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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.ProtectionConfig
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppCategoryBox
import com.opalfocus.app.ui.components.AppIconCluster
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.LockedAppBadge
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalEditRuleSheet
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.OpalProgressCountdownPill
import com.opalfocus.app.ui.components.OpalRuleDetailSheet
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import kotlinx.coroutines.delay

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

    var editingGroup by remember { mutableStateOf<AppGroup?>(null) }
    var inspectingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var editingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var showNeverAllowedSheet by remember { mutableStateOf(false) }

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
        if (authIntent != null) {
            biometricLauncher.launch(authIntent)
        } else {
            showNeverAllowedSheet = true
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
            onSnoozeMinutes = { mins ->
                viewModel.repo.snoozeSchedule(rule.name, mins)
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
}

@Composable
private fun NeverAllowedHiddenBox(
    isArabic: Boolean,
    itemCount: Int,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF171315),
        border = BorderStroke(1.dp, OpalColors.Crimson.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(154.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF28191D)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = OpalColors.Crimson,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = OpalColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (isArabic) "ممنوع دائماً" else "Never allowed",
                color = OpalColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (isArabic) "مخفي ($itemCount) • بصمة" else "Hidden • $itemCount items",
                color = OpalColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NeverAllowedSheet(
    config: ProtectionConfig,
    installedApps: List<com.opalfocus.app.domain.model.InstalledAppInfo>,
    appGroups: List<AppGroup>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSaveConfig: (ProtectionConfig) -> Unit
) {
    var domainInput by remember { mutableStateOf("") }
    var showAppPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF121413)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(22.dp))
                Text(
                    text = if (isArabic) "ممنوع دائماً (مقفل بالبصمة)" else "Never allowed",
                    color = OpalColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isArabic) "يتم حظر هذه المواقع والتطبيقات نهائياً طوال الوقت حتى بدون جدول أو مؤقت." else "Always blocked 24/7 across your device & browsers, hidden behind biometrics.",
                color = OpalColors.TextSecondary,
                fontSize = 13.sp
            )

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
                                text = if (isArabic) "حجب المواقع الإباحية" else "Block adult websites",
                                color = OpalColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isArabic) "حظر تلقائي فوري في جميع المتصفحات" else "Instant browser-level adult content protection",
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = config.blockAdultWebsites,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(blockAdultWebsites = checked))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = OpalColors.MintSage
                        )
                    )
                }
            }

            // Custom domains
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1A1B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) "مواقع محظورة دائماً" else "Blocked websites & domains",
                        color = OpalColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = domainInput,
                            onValueChange = { domainInput = it },
                            placeholder = { Text("example.com", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = CircleShape,
                            color = OpalColors.MintSage,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val clean = domainInput.trim().lowercase()
                                        .removePrefix("https://").removePrefix("http://").substringBefore("/")
                                    if (clean.contains(".")) {
                                        onSaveConfig(config.copy(blockedDomains = config.blockedDomains + clean))
                                        domainInput = ""
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black)
                            }
                        }
                    }

                    if (config.blockedDomains.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            config.blockedDomains.sorted().forEach { domain ->
                                FilterChip(
                                    selected = true,
                                    onClick = { onSaveConfig(config.copy(blockedDomains = config.blockedDomains - domain)) },
                                    label = { Text(domain, fontSize = 12.sp) },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                )
                            }
                        }
                    }
                }
            }

            // Never-allowed apps
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1A1B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAppPicker = true }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "تطبيقات ممنوعة نهائياً" else "Permanently blocked apps",
                            color = OpalColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${config.neverAllowedPackages.size} apps",
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    AppIconCluster(packages = config.neverAllowedPackages, maxVisible = 3)
                }
            }

            OpalCapsuleButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(if (isArabic) "تم" else "Done", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = if (isArabic) "تطبيقات ممنوعة دائماً" else "Never allowed apps",
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = config.neverAllowedPackages,
            onDismiss = { showAppPicker = false },
            onConfirm = { picked ->
                onSaveConfig(config.copy(neverAllowedPackages = picked))
                showAppPicker = false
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
    val (pillText, pillProgress) = RuleEvaluator.computeSchedulePillProgress(now, rule)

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
