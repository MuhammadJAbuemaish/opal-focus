package com.opalfocus.app.ui.components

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
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.engine.DomainMatcher
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.InstalledAppInfo
import com.opalfocus.app.domain.model.SavedSessionRule
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import java.util.Locale

@Composable
internal fun OpalRuleTypeBadge(label: String, tint: Color = OpalColors.MintSage) {
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.42f))
    ) {
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

/**
 * Opal-exact Rule Detail Bottom Sheet (Image 1):
 * Shows [Calendar > Shield], Rule Title, Block + icon cluster, remaining time pill,
 * During this time / On these days / Unblocks allowed / Block rows,
 * White capsule "Unblock all apps" (or "Enable rule"), and "Edit rule".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpalRuleDetailSheet(
    rule: ScheduleRule,
    onDismiss: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSnoozeMinutes: (Int) -> Unit,
    onEditClick: () -> Unit
) {
    val s = LocalStrings.current
    val now = System.currentTimeMillis()
    val isActiveNow = rule.isEnabled && RuleEvaluator.hasAnyActiveRule(now, null, listOf(rule))
    val isHardMode = rule.difficulty == DifficultyLevel.DEEP_FOCUS
    var showBreathingUnblock by remember { mutableStateOf(false) }
    var showEnableConfirm by remember { mutableStateOf(false) }

    val (statusPill, pillProgress) = RuleEvaluator.computeSchedulePillProgress(now, rule)

    OpalSafeBottomSheet(
        onBackPressed = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top close button
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // [ Calendar > Shield ] pill
            Surface(
                shape = CircleShape,
                color = Color(0xFF191C1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(">", color = OpalColors.TextMuted, fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.Default.Shield, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
            OpalRuleTypeBadge(label = if (s.isArabic) "النوع: جدول (Schedule)" else "Type: Schedule")
            Spacer(Modifier.height(8.dp))
            Text(rule.name, color = OpalColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = when {
                        rule.blockMode == BlockMode.ALLOW_ONLY -> s.allowOnlyMode
                        s.isArabic -> "حظر"
                        else -> "Block"
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
                AppIconCluster(packages = rule.targetPackages, maxVisible = 3)
            }

            Spacer(Modifier.height(12.dp))
            OpalProgressCountdownPill(
                text = if (!rule.isEnabled && s.isArabic) "متوقف مؤقتاً" else statusPill,
                progress = pillProgress,
                isActive = isActiveNow,
                modifier = Modifier.fillMaxWidth(0.55f)
            )

            Spacer(Modifier.height(22.dp))
            DetailRow(
                label = if (s.isArabic) "في هذا الوقت" else "During this time",
                value = "${formatAmPm(rule.startMinuteOfDay)} – ${formatAmPm(rule.endMinuteOfDay)}"
            )
            DetailRow(
                label = if (s.isArabic) "في هذه الأيام" else "On these days",
                value = formatDaysPresetLabel(rule.daysOfWeek, s.isArabic)
            )
            DetailRow(
                label = if (s.isArabic) "السماح بفك الحظر" else "Unblocks allowed",
                value = if (isHardMode) {
                    if (s.isArabic) "لا (وضع صارم)" else "No (Hard mode)"
                } else {
                    if (s.isArabic) "نعم" else "Yes"
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (s.isArabic) "المحظور" else "Block",
                    color = OpalColors.TextSecondary,
                    fontSize = 14.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppIconCluster(packages = rule.targetPackages, maxVisible = 3)
                    Text(
                        text = formatRuleTargetSummary(
                            appCount = rule.targetPackages.size,
                            domainCount = if (rule.blockMode == BlockMode.ALLOW_ONLY) {
                                rule.targetDomains.size
                            } else {
                                DomainMatcher.effectiveDomains(rule.targetPackages, rule.targetDomains).size
                            },
                            isArabic = s.isArabic
                        ),
                        color = OpalColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            if (isActiveNow) {
                OpalCapsuleButton(
                    onClick = { if (!isHardMode) showBreathingUnblock = true },
                    enabled = !isHardMode,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isHardMode) {
                            if (s.isArabic) "مقفل بالوضع الصارم" else "Locked by Hard Mode"
                        } else {
                            if (s.isArabic) "فك حظر التطبيقات مؤقتاً" else "Unblock all apps"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                OpalCapsuleButton(
                    onClick = {
                        if (rule.isEnabled) onToggleEnabled(false) else showEnableConfirm = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (rule.isEnabled) {
                            if (s.isArabic) "إيقاف القاعدة" else "Disable rule"
                        } else {
                            if (s.isArabic) "تفعيل القاعدة" else "Enable rule"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!(isActiveNow && isHardMode)) {
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onEditClick) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (s.isArabic) "تعديل القاعدة" else "Edit rule",
                        color = OpalColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showEnableConfirm) {
        AlertDialog(
            onDismissRequest = { showEnableConfirm = false },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (s.isArabic) "تفعيل القاعدة؟" else "Enable rule?",
                    color = OpalColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (s.isArabic) {
                        "سيتم تفعيل \"${rule.name}\" وحظر ${rule.targetPackages.size} تطبيق في الأوقات المحددة."
                    } else {
                        "Enable \"${rule.name}\" to block ${rule.targetPackages.size} apps during its schedule?"
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = {
                        showEnableConfirm = false
                        onToggleEnabled(true)
                    },
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(if (s.isArabic) "تفعيل" else "Enable", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnableConfirm = false }) {
                    Text(s.cancel, color = OpalColors.TextSecondary)
                }
            }
        )
    }

    if (showBreathingUnblock) {
        OpalBreathingUnblockDialog(
            ruleName = rule.name,
            isArabic = s.isArabic,
            onDismiss = { showBreathingUnblock = false },
            onConfirmMinutes = { mins ->
                showBreathingUnblock = false
                onSnoozeMinutes(mins)
            }
        )
    }
}

/**
 * Opal-exact Edit / Create Rule Bottom Sheet (Image 2):
 * - Header: Back arrow | Title | Edit Title pen
 * - Apps Blocked box with overlapping icons + arrow
 * - From / To card with dotted vertical line + dropdown time pills
 * - On these days: M T W T F S S white circular toggles + "Weekdays / Weekends"
 * - Hard mode [PRO] toggle switch
 * - Pastel mint-cyan gradient "Save" capsule button + red "Pause rule" / "Delete rule"
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpalEditRuleSheet(
    initialRule: ScheduleRule,
    isNewRule: Boolean,
    installedApps: List<InstalledAppInfo>,
    appGroups: List<AppGroup>,
    onDismiss: () -> Unit,
    onSave: (ScheduleRule) -> Unit,
    onPauseOrDelete: (() -> Unit)? = null
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf(initialRule.name) }
    var startMinOfDay by remember { mutableIntStateOf(initialRule.startMinuteOfDay) }
    var endMinOfDay by remember { mutableIntStateOf(initialRule.endMinuteOfDay) }
    var days by remember { mutableStateOf(initialRule.daysOfWeek) }
    var packages by remember { mutableStateOf(initialRule.targetPackages) }
    var domains by remember { mutableStateOf(initialRule.targetDomains) }
    var blockMode by remember { mutableStateOf(initialRule.blockMode) }
    var hardMode by remember { mutableStateOf(initialRule.difficulty == DifficultyLevel.DEEP_FOCUS) }
    var isEnabled by remember { mutableStateOf(initialRule.isEnabled) }

    var editingTitle by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showResumeConfirm by remember { mutableStateOf(false) }
    var showPauseDurationSheet by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showHardModeConfirm by remember { mutableStateOf(false) }
    var pickingStartTime by remember { mutableStateOf<Boolean?>(null) }

    val isLockedByHardMode = !isNewRule &&
        initialRule.isEnabled &&
        initialRule.difficulty == DifficultyLevel.DEEP_FOCUS &&
        RuleEvaluator.hasAnyActiveRule(System.currentTimeMillis(), null, listOf(initialRule))

    val hasChanges = name != initialRule.name ||
        startMinOfDay != initialRule.startMinuteOfDay ||
        endMinOfDay != initialRule.endMinuteOfDay ||
        days != initialRule.daysOfWeek ||
        packages != initialRule.targetPackages ||
        domains != initialRule.targetDomains ||
        hardMode != (initialRule.difficulty == DifficultyLevel.DEEP_FOCUS)

    OpalSafeBottomSheet(
        onBackPressed = { showDiscardDialog = true },
        fillHeightFraction = 0.89f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: <- | Title | Pencil
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { showDiscardDialog = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = s.cancel, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }

                Text(
                    text = name,
                    color = OpalColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { editingTitle = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(17.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OpalRuleTypeBadge(
                    label = if (s.isArabic) "النوع: جدول (Schedule)" else "Rule type: Schedule"
                )
            }

            if (isLockedByHardMode) {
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
                                "الوضع الصارم نشط حالياً — لا يمكن تعطيل أو حذف القاعدة حتى ينتهي وقتها."
                            } else {
                                "Hard Mode active — pausing or deleting is locked until this window ends."
                            },
                            color = OpalColors.TextPrimary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Apps Blocked Box
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAppPicker = true }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            blockMode == BlockMode.ALLOW_ONLY -> s.allowOnlyMode
                            s.isArabic -> "التطبيقات\nالمحظورة"
                            else -> "Apps\nBlocked"
                        },
                        color = OpalColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppIconCluster(packages = packages, maxVisible = 3)
                        Text(
                            text = when {
                                domains.isNotEmpty() && s.isArabic -> "${packages.size} تطبيق • ${domains.size} موقع"
                                domains.isNotEmpty() -> "${packages.size} apps • ${domains.size} sites"
                                s.isArabic -> "${packages.size} تطبيق"
                                else -> "${packages.size} apps"
                            },
                            color = OpalColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        Surface(shape = CircleShape, color = Color(0xFF262927), modifier = Modifier.size(32.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Block / Allow-Only quick chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = blockMode == BlockMode.BLOCK_LIST,
                    onClick = { blockMode = BlockMode.BLOCK_LIST },
                    label = { Text(s.blockSelectedMode, fontSize = 12.sp) }
                )
                FilterChip(
                    selected = blockMode == BlockMode.ALLOW_ONLY,
                    onClick = { blockMode = BlockMode.ALLOW_ONLY },
                    label = { Text(s.allowOnlyMode, fontSize = 12.sp) }
                )
            }

            // From / To Time Card with vertical dotted connector
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Dotted vertical line • --- ○
                    Canvas(
                        modifier = Modifier
                            .width(14.dp)
                            .height(64.dp)
                    ) {
                        val cx = size.width / 2f
                        drawCircle(color = OpalColors.TextMuted, radius = 3.5.dp.toPx(), center = Offset(cx, 6.dp.toPx()))
                        drawLine(
                            color = OpalColors.TextMuted,
                            start = Offset(cx, 12.dp.toPx()),
                            end = Offset(cx, size.height - 12.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                        drawCircle(
                            color = OpalColors.TextMuted,
                            radius = 3.5.dp.toPx(),
                            center = Offset(cx, size.height - 6.dp.toPx())
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (s.isArabic) "من" else "From", color = OpalColors.TextPrimary, fontSize = 15.sp)
                            TimeDropdownPill(formatAmPm(startMinOfDay)) { pickingStartTime = true }
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = OpalColors.CardBorder)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (s.isArabic) "إلى" else "To", color = OpalColors.TextPrimary, fontSize = 15.sp)
                            TimeDropdownPill(formatAmPm(endMinOfDay)) { pickingStartTime = false }
                        }
                    }
                }
            }

            // On these days: M T W T F S S circular buttons
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF191B1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(if (s.isArabic) "في هذه الأيام:" else "On these days:", color = OpalColors.TextPrimary, fontSize = 14.sp)
                        Text(formatDaysPresetLabel(days, s.isArabic), color = OpalColors.TextSecondary, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val dayPairs = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
                        dayPairs.forEach { (iso, lbl) ->
                            val selected = iso in days
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) OpalColors.PrimaryWhite else Color(0xFF232624))
                                    .clickable {
                                        days = if (selected && days.size > 1) days - iso else days + iso
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (selected) Color.Black else OpalColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Hard mode [ ⚡ PRO ] toggle card
            Surface(
                shape = RoundedCornerShape(20.dp),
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
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (s.isArabic) "ممنوع فك الحظر حتى ينتهي الوقت" else "No unblocks allowed",
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    OpalSwitch(
                        checked = hardMode,
                        enabled = !isLockedByHardMode,
                        onCheckedChange = { next ->
                            if (isLockedByHardMode) return@OpalSwitch
                            if (next && !hardMode) {
                                showHardModeConfirm = true
                            } else {
                                hardMode = next
                            }
                        }
                    )
                }
            }

            if (startMinOfDay == endMinOfDay) {
                Text(
                    text = if (s.isArabic) "لا يمكن أن يتطابق وقت البداية والنهاية." else "Start and end time must be different.",
                    color = OpalColors.Crimson,
                    fontSize = 12.sp
                )
            }

            // Signature Opal Iridescent Mint-Cyan Gradient Save Button
            val canSaveRule = (packages.isNotEmpty() || domains.isNotEmpty()) && startMinOfDay != endMinOfDay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (canSaveRule) {
                            Brush.horizontalGradient(OpalColors.PearlGradientColors)
                        } else {
                            Brush.horizontalGradient(listOf(Color(0xFF333635), Color(0xFF333635)))
                        }
                    )
                    .clickable(enabled = canSaveRule) {
                        // Saving a rule in Opal activates it immediately unless Pause rule is tapped
                        onSave(
                            initialRule.copy(
                                name = name.ifBlank { "Custom Rule" },
                                blockMode = blockMode,
                                targetPackages = packages,
                                targetDomains = domains,
                                difficulty = if (hardMode) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL,
                                startMinuteOfDay = startMinOfDay,
                                endMinuteOfDay = endMinOfDay,
                                daysOfWeek = days,
                                isEnabled = true,
                                snoozedUntilMillis = 0L
                            )
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = s.save,
                    color = Color.Black,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!isNewRule && onPauseOrDelete != null && !isLockedByHardMode) {
                if (isEnabled) {
                    OpalOutlinedCapsuleButton(
                        onClick = { showPauseDurationSheet = true },
                        borderColor = Color(0x38FFFFFF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (s.isArabic) "إيقاف القاعدة مؤقتاً" else "Pause rule", color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = OpalColors.TextMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (s.isArabic) "حذف القاعدة" else "Delete rule", color = OpalColors.TextMuted, fontSize = 14.sp)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(onClick = { showResumeConfirm = true }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (s.isArabic) "تشغيل القاعدة" else "Resume rule", color = OpalColors.MintSage, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }

                        TextButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = OpalColors.TextMuted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (s.isArabic) "حذف القاعدة" else "Delete rule", color = OpalColors.TextMuted, fontSize = 14.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showPauseDurationSheet && onPauseOrDelete != null) {
        OpalSetPauseDurationSheet(
            isArabic = s.isArabic,
            onDismiss = { showPauseDurationSheet = false },
            onPauseSelected = { daysMode ->
                showPauseDurationSheet = false
                val now = System.currentTimeMillis()
                val updated = when (daysMode) {
                    -1 -> initialRule.copy(
                        name = name.ifBlank { "Custom Rule" },
                        blockMode = blockMode,
                        targetPackages = packages,
                        difficulty = if (hardMode) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL,
                        startMinuteOfDay = startMinOfDay,
                        endMinuteOfDay = endMinOfDay,
                        daysOfWeek = days,
                        isEnabled = false,
                        snoozedUntilMillis = 0L
                    )
                    0 -> initialRule.copy(
                        name = name.ifBlank { "Custom Rule" },
                        blockMode = blockMode,
                        targetPackages = packages,
                        difficulty = if (hardMode) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL,
                        startMinuteOfDay = startMinOfDay,
                        endMinuteOfDay = endMinOfDay,
                        daysOfWeek = days,
                        isEnabled = true,
                        snoozedUntilMillis = com.opalfocus.app.domain.engine.RuleEvaluator.nextMidnightMillis(now)
                    )
                    else -> initialRule.copy(
                        name = name.ifBlank { "Custom Rule" },
                        blockMode = blockMode,
                        targetPackages = packages,
                        difficulty = if (hardMode) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL,
                        startMinuteOfDay = startMinOfDay,
                        endMinuteOfDay = endMinOfDay,
                        daysOfWeek = days,
                        isEnabled = true,
                        snoozedUntilMillis = now + daysMode.toLong() * 86_400_000L
                    )
                }
                isEnabled = false
                onSave(updated)
            },
            onDeleteRule = {
                showPauseDurationSheet = false
                showDeleteConfirm = true
            }
        )
    }

    if (showDeleteConfirm && onPauseOrDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (s.isArabic) "حذف القاعدة؟" else "Delete rule?",
                    color = OpalColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (s.isArabic) "هل أنت متأكد من حذف \"$name\" نهائياً؟" else "Are you sure you want to delete \"$name\"?",
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = {
                        showDeleteConfirm = false
                        onPauseOrDelete()
                    },
                    containerColor = OpalColors.Crimson,
                    contentColor = Color.White,
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(if (s.isArabic) "حذف" else "Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(s.cancel, color = OpalColors.TextSecondary)
                }
            }
        )
    }

    if (showResumeConfirm) {
        AlertDialog(
            onDismissRequest = { showResumeConfirm = false },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (s.isArabic) "تفعيل القاعدة؟" else "Enable rule?",
                    color = OpalColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (s.isArabic) "سيتم تشغيل قاعدة \"$name\" وتفعيل الحظر وفق الجدول." else "Turn \"$name\" on now and enforce its schedule?",
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = {
                        showResumeConfirm = false
                        isEnabled = true
                        onSave(
                            initialRule.copy(
                                name = name.ifBlank { "Custom Rule" },
                                blockMode = blockMode,
                                targetPackages = packages,
                                difficulty = if (hardMode) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL,
                                startMinuteOfDay = startMinOfDay,
                                endMinuteOfDay = endMinOfDay,
                                daysOfWeek = days,
                                isEnabled = true,
                                snoozedUntilMillis = 0L
                            )
                        )
                    },
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(if (s.isArabic) "تفعيل" else "Enable", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResumeConfirm = false }) {
                    Text(s.cancel, color = OpalColors.TextSecondary)
                }
            }
        )
    }

    if (editingTitle) {
        AlertDialog(
            onDismissRequest = { editingTitle = false },
            containerColor = OpalColors.Surface,
            title = { Text(s.sessionNameLabel, color = OpalColors.TextPrimary) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
            },
            confirmButton = {
                OpalCapsuleButton(onClick = { editingTitle = false }, modifier = Modifier.height(40.dp)) {
                    Text(if (s.isArabic) "موافق" else "OK", fontWeight = FontWeight.Bold)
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

    pickingStartTime?.let { isStart ->
        val currentMins = if (isStart) startMinOfDay else endMinOfDay
        val pickerState = rememberTimePickerState(
            initialHour = (currentMins / 60) % 24,
            initialMinute = currentMins % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { pickingStartTime = null },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (isStart) {
                        if (s.isArabic) "وقت البداية" else "Start time"
                    } else {
                        if (s.isArabic) "وقت النهاية" else "End time"
                    },
                    color = OpalColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = OpalColors.SurfaceElevated,
                            selectorColor = OpalColors.MintSage,
                            clockDialSelectedContentColor = Color.Black,
                            clockDialUnselectedContentColor = OpalColors.TextPrimary,
                            periodSelectorSelectedContainerColor = OpalColors.MintPillBg,
                            periodSelectorSelectedContentColor = OpalColors.MintSage,
                            periodSelectorUnselectedContainerColor = OpalColors.SurfaceElevated,
                            periodSelectorUnselectedContentColor = OpalColors.TextSecondary,
                            timeSelectorSelectedContainerColor = OpalColors.MintPillBg,
                            timeSelectorSelectedContentColor = OpalColors.MintSage,
                            timeSelectorUnselectedContainerColor = OpalColors.SurfaceElevated,
                            timeSelectorUnselectedContentColor = OpalColors.TextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = {
                        val chosen = pickerState.hour * 60 + pickerState.minute
                        if (isStart) startMinOfDay = chosen else endMinOfDay = chosen
                        pickingStartTime = null
                    },
                    modifier = Modifier.height(42.dp)
                ) {
                    Text(if (s.isArabic) "موافق" else "OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartTime = null }) {
                    Text(s.cancel, color = OpalColors.TextSecondary)
                }
            }
        )
    }

    if (showHardModeConfirm) {
        OpalHardModeConfirmSheet(
            title = if (s.isArabic) "تفعيل الوضع الصارم؟" else "Hard mode — No way out",
            subtitle = if (s.isArabic) {
                "تنبيه: عند تفعيل الوضع الصارم ستدخل هذه القاعدة في قفل محكم لا يمكن التراجع عنه أثناء تشغيلها."
            } else {
                "You can't turn this off. Once active, strict locking removes all escape routes until the schedule window ends."
            },
            bullets = if (s.isArabic) {
                listOf(
                    "لا يُسمح بأخذ استراحات أو فك حظر التطبيقات أو المواقع أثناء القفل.",
                    "لا يمكنك إيقاف القاعدة مؤقتاً أو تعديلها أو حذفها طوال وقت تفعيلها.",
                    "إذا كانت دروع الحماية مفعلة، تظل الإعدادات وإلغاء التثبيت محمية حتى انتهاء الجدول."
                )
            } else {
                listOf(
                    "No unblocks or breaks are allowed while this schedule is active.",
                    "You cannot pause, weaken, edit, or delete this rule until its window finishes.",
                    "If protection shields are on, settings and app uninstall stay guarded."
                )
            },
            isArabic = s.isArabic,
            onConfirm = {
                hardMode = true
                showHardModeConfirm = false
            },
            onDismiss = { showHardModeConfirm = false }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (s.isArabic) "مغادرة هذه الخطوة؟" else "Leave this flow?",
                    color = OpalColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (s.isArabic) "سيتم فقدان التعديلات غير المحفوظة." else "Your progress will be lost.",
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onDismiss()
                }) {
                    Text(if (s.isArabic) "مغادرة" else "Leave", color = OpalColors.Crimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(if (s.isArabic) "إلغاء" else "Cancel", color = OpalColors.MintSage)
                }
            }
        )
    }
}

@Composable
private fun TimeDropdownPill(text: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF282B2A),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun OpalSetPauseDurationSheet(
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onPauseSelected: (Int) -> Unit,
    onDeleteRule: () -> Unit
) {
    // -1 = Indefinitely, 0 = For today, 1..90 = N days (vertical snap-wheel matching Opal screenshot)
    val options = remember { listOf(-1, 0) + (1..90).toList() }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = 1)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val selectedCode by remember {
        androidx.compose.runtime.derivedStateOf {
            options[listState.firstVisibleItemIndex.coerceIn(0, options.lastIndex)]
        }
    }

    OpalSafeBottomSheet(onBackPressed = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1F242D)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Pause, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(26.dp))
            }

            Text(
                text = if (isArabic) "تحديد مدة الإيقاف" else "Set pause duration",
                color = OpalColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isArabic) {
                    "اختر مدة إيقاف هذه القاعدة مؤقتاً. ستعود للعمل تلقائياً بعدها."
                } else {
                    "Choose how long you want this rule paused. It will turn back on automatically."
                },
                color = OpalColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF111314),
                border = BorderStroke(1.dp, OpalColors.CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF232625))
                    )
                    LazyColumn(
                        state = listState,
                        flingBehavior = flingBehavior,
                        contentPadding = PaddingValues(vertical = 62.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(options) { _, code ->
                            val isSel = code == selectedCode
                            val label = when (code) {
                                -1 -> if (isArabic) "لأجل غير مسمى" else "Indefinitely"
                                0 -> if (isArabic) "لليوم فقط" else "For today"
                                1 -> if (isArabic) "يوم واحد" else "1 day"
                                else -> if (isArabic) "$code يوم" else "$code days"
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSel) OpalColors.TextPrimary else OpalColors.TextMuted,
                                    fontSize = if (isSel) 17.sp else 15.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            OpalCapsuleButton(
                onClick = { onPauseSelected(selectedCode) },
                containerColor = OpalColors.PrimaryWhite,
                contentColor = Color.Black,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isArabic) "إيقاف القاعدة" else "Pause", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            TextButton(onClick = onDeleteRule) {
                Text(if (isArabic) "حذف القاعدة" else "Delete rule", color = OpalColors.Crimson, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = OpalColors.TextSecondary, fontSize = 14.sp)
        Text(value, color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private fun formatAmPm(minuteOfDay: Int): String {
    val h24 = (minuteOfDay / 60) % 24
    val m = minuteOfDay % 60
    val amPm = if (h24 < 12) "AM" else "PM"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
}

private fun formatDaysPresetLabel(days: Set<Int>, isArabic: Boolean): String = when {
    days.size == 7 -> if (isArabic) "كل يوم" else "Every day"
    days == setOf(1, 2, 3, 4, 5) -> if (isArabic) "أيام العمل" else "Weekdays"
    days == setOf(6, 7) -> if (isArabic) "عطلة نهاية الأسبوع" else "Weekends"
    else -> {
        val names = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
        days.sorted().mapNotNull { names[it] }.joinToString(", ")
    }
}

internal fun formatRuleTargetSummary(
    pkgCount: Int,
    domainCount: Int,
    isArabic: Boolean
): String {
    val parts = buildList {
        if (pkgCount > 0) add(if (isArabic) "$pkgCount تطبيق" else "$pkgCount apps")
        if (domainCount > 0) add(if (isArabic) "$domainCount موقع" else "$domainCount sites")
    }
    return if (parts.isEmpty()) {
        if (isArabic) "0 تطبيق محظور" else "0 apps blocked"
    } else {
        val suffix = if (isArabic) " محظور" else " blocked"
        parts.joinToString(", ") + suffix
    }
}

@Composable
internal fun OpalSessionBoxCard(
    session: FocusSession,
    now: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val onBreak = now < session.breakEndMillis
    val totalMs = (session.endTimeMillis - session.startTimeMillis).coerceAtLeast(60_000L)
    val leftMs = (session.endTimeMillis - now).coerceAtLeast(0L)
    val progress = (leftMs.toFloat() / totalMs.toFloat()).coerceIn(0.08f, 1f)
    val statusText = if (onBreak) {
        val brMins = ((session.breakEndMillis - now) / 60_000L).coerceAtLeast(1L)
        if (s.isArabic) "استراحة ${brMins}د" else "Break ${brMins}m"
    } else {
        val leftMins = (leftMs / 60_000L).coerceAtLeast(1L).toInt()
        val label = RuleEvaluator.formatDurationLabel(leftMins, s.isArabic)
        if (s.isArabic) "متبقي $label" else "$label left"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0E1010),
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF2B3A3B),
                                Color(0xFF171C1C),
                                Color(0xFF0D0E0E)
                            ),
                            center = Offset(size.width * 0.86f, size.height * 0.10f),
                            radius = size.maxDimension * 0.92f
                        )
                    )
                }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = Color(0xFFC2E3C5), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color(0xFF7A7F7D), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFFBBE8C1), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(14.dp))
            OpalProgressCountdownPill(
                text = statusText,
                progress = progress,
                isActive = !onBreak
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = session.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (session.blockMode == BlockMode.ALLOW_ONLY) {
                    s.selectAppsToAllow(session.targetPackages.size)
                } else {
                    formatRuleTargetSummary(
                        appCount = session.targetPackages.size,
                        domainCount = DomainMatcher.effectiveDomains(session.targetPackages, session.targetDomains).size,
                        isArabic = s.isArabic
                    )
                },
                color = Color(0xFF8E8E93),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun OpalScheduleBoxCard(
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
        color = Color(0xFF0E1010),
        shadowElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            if (isActiveNow) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.08f)
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = if (isActiveNow) {
                                listOf(Color(0xFF2B3A3B), Color(0xFF171C1C), Color(0xFF0D0E0E))
                            } else {
                                listOf(Color(0xFF1D1F1F), Color(0xFF131414), Color(0xFF0C0D0D))
                            },
                            center = Offset(size.width * 0.86f, size.height * 0.10f),
                            radius = size.maxDimension * 0.92f
                        )
                    )
                }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = if (rule.isEnabled) Color(0xFFC2E3C5) else Color(0xFF7A7F7D),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color(0xFF6B6F6E),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = if (isActiveNow) Color(0xFFBBE8C1) else Color(0xFF6B6E70),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            OpalProgressCountdownPill(
                text = if (!rule.isEnabled && s.isArabic) "متوقف" else pillText,
                progress = pillProgress,
                isActive = isActiveNow
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = rule.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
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
                    formatRuleTargetSummary(
                        appCount = rule.targetPackages.size,
                        domainCount = DomainMatcher.effectiveDomains(rule.targetPackages, rule.targetDomains).size,
                        isArabic = s.isArabic
                    )
                },
                color = Color(0xFF8E8E93),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun OpalLimitBoxCard(
    limit: AppLimitRule,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOpenType = limit.dailyOpenLimit > 0 && limit.dailyTimeLimitMinutes == 0
    val statusLabel = when {
        !limit.isEnabled -> if (isArabic) "متوقف" else "Paused"
        isOpenType -> if (isArabic) "${limit.dailyOpenLimit} فتحات/يوم" else "${limit.dailyOpenLimit} opens/day"
        else -> "${RuleEvaluator.formatDurationLabel(limit.dailyTimeLimitMinutes, isArabic)}/day"
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0E1010),
        shadowElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            if (limit.isEnabled) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.08f)
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = if (limit.isEnabled) {
                                listOf(Color(0xFF2B3A3B), Color(0xFF171C1C), Color(0xFF0D0E0E))
                            } else {
                                listOf(Color(0xFF1D1F1F), Color(0xFF131414), Color(0xFF0C0D0D))
                            },
                            center = Offset(size.width * 0.86f, size.height * 0.10f),
                            radius = size.maxDimension * 0.92f
                        )
                    )
                }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isOpenType) Icons.Default.Lock else Icons.Default.HourglassTop,
                    contentDescription = null,
                    tint = if (limit.isEnabled) Color(0xFFC2E3C5) else Color(0xFF7A7F7D),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color(0xFF6B6F6E), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = if (limit.isEnabled) Color(0xFFBBE8C1) else Color(0xFF6B6E70),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            OpalProgressCountdownPill(
                text = statusLabel,
                progress = if (limit.isEnabled) 0.55f else 0f,
                isActive = limit.isEnabled
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = limit.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            val targetTxt = formatRuleTargetSummary(
                appCount = limit.targetPackages.size,
                domainCount = DomainMatcher.effectiveDomains(limit.targetPackages, limit.targetDomains).size,
                isArabic = isArabic
            )
            val subTxt = if (isOpenType && limit.perOpenLimitMinutes > 0) {
                val perOpen = RuleEvaluator.formatDurationLabel(limit.perOpenLimitMinutes, isArabic)
                "$targetTxt • $perOpen"
            } else {
                targetTxt
            }
            Text(
                text = subTxt,
                color = Color(0xFF8E8E93),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OpalSessionDetailSheet(
    session: FocusSession,
    onDismiss: () -> Unit,
    onTakeBreak: () -> Unit,
    onEndSession: () -> Unit
) {
    val s = LocalStrings.current
    val now = System.currentTimeMillis()
    val isHardMode = session.difficulty == DifficultyLevel.DEEP_FOCUS
    val onBreak = now < session.breakEndMillis
    val leftMins = ((session.endTimeMillis - now) / 60_000L).coerceAtLeast(1L).toInt()
    val totalMs = (session.endTimeMillis - session.startTimeMillis).coerceAtLeast(60_000L)
    val progress = ((session.endTimeMillis - now).toFloat() / totalMs.toFloat()).coerceIn(0.08f, 1f)

    OpalSafeBottomSheet(onBackPressed = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = Color(0xFF191C1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(">", color = OpalColors.TextMuted, fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.Default.Shield, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
            OpalRuleTypeBadge(label = if (s.isArabic) "النوع: جلسة (Session)" else "Type: Session")
            Spacer(Modifier.height(8.dp))
            Text(session.name, color = OpalColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (session.blockMode == BlockMode.ALLOW_ONLY) s.allowOnlyMode else if (s.isArabic) "جلسة تركيز" else "Session",
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
                AppIconCluster(packages = session.targetPackages, maxVisible = 3)
            }

            Spacer(Modifier.height(12.dp))
            OpalProgressCountdownPill(
                text = if (onBreak) {
                    val b = ((session.breakEndMillis - now) / 60_000L).coerceAtLeast(1L).toInt()
                    if (s.isArabic) "استراحة ${RuleEvaluator.formatDurationLabel(b, true)}" else "Break ${RuleEvaluator.formatDurationLabel(b, false)}"
                } else {
                    val rem = RuleEvaluator.formatDurationLabel(leftMins, s.isArabic)
                    if (s.isArabic) "متبقي $rem" else "$rem left"
                },
                progress = progress,
                isActive = !onBreak,
                modifier = Modifier.fillMaxWidth(0.55f)
            )

            Spacer(Modifier.height(22.dp))
            DetailRow(
                label = if (s.isArabic) "الوقت المتبقي" else "Remaining time",
                value = RuleEvaluator.formatDurationLabel(leftMins, s.isArabic)
            )
            DetailRow(
                label = if (s.isArabic) "السماح بفك الحظر" else "Unblocks allowed",
                value = if (isHardMode) (if (s.isArabic) "لا (وضع صارم)" else "No (Hard mode)") else (if (s.isArabic) "نعم" else "Yes")
            )
            DetailRow(
                label = if (s.isArabic) "المحظور" else "Blocked",
                value = formatRuleTargetSummary(
                    appCount = session.targetPackages.size,
                    domainCount = if (session.blockMode == BlockMode.ALLOW_ONLY) {
                        session.targetDomains.size
                    } else {
                        DomainMatcher.effectiveDomains(session.targetPackages, session.targetDomains).size
                    },
                    isArabic = s.isArabic
                )
            )

            Spacer(Modifier.height(18.dp))
            if (!isHardMode && !onBreak) {
                OpalCapsuleButton(
                    onClick = onTakeBreak,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.takeBreak5m, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
            }
            if (isHardMode) {
                OpalCapsuleButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (s.isArabic) "مقفل بالوضع الصارم" else "Locked by Hard Mode", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(onClick = onEndSession) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (s.isArabic) "إنهاء الجلسة الآن" else "End session",
                        color = OpalColors.Crimson,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
internal fun OpalSavedSessionBoxCard(
    saved: SavedSessionRule,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0E1010),
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1D1F1F), Color(0xFF131414), Color(0xFF0C0D0D)),
                            center = Offset(size.width * 0.86f, size.height * 0.10f),
                            radius = size.maxDimension * 0.92f
                        )
                    )
                }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = Color(0xFF7A7F7D), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color(0xFF6B6F6E), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF6B6E70), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(14.dp))
            OpalProgressCountdownPill(
                text = if (isArabic) "جلسة • ${RuleEvaluator.formatDurationLabel(saved.durationMinutes, true)}"
                else "Session • ${RuleEvaluator.formatDurationLabel(saved.durationMinutes, false)}",
                progress = 0f,
                isActive = false
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = saved.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatRuleTargetSummary(
                    appCount = saved.targetPackages.size,
                    domainCount = if (saved.blockMode == BlockMode.ALLOW_ONLY) {
                        saved.targetDomains.size
                    } else {
                        DomainMatcher.effectiveDomains(saved.targetPackages, saved.targetDomains).size
                    },
                    isArabic = isArabic
                ),
                color = Color(0xFF8E8E93),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OpalSavedSessionDetailSheet(
    saved: SavedSessionRule,
    onDismiss: () -> Unit,
    onStartNow: () -> Unit,
    onEditClick: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val isHardMode = saved.difficulty == DifficultyLevel.DEEP_FOCUS
    var showDeleteConfirm by remember { mutableStateOf(false) }

    OpalSafeBottomSheet(onBackPressed = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFF191C1A),
                border = BorderStroke(1.dp, OpalColors.CardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(">", color = OpalColors.TextMuted, fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.Default.Shield, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            OpalRuleTypeBadge(label = if (s.isArabic) "النوع: جلسة (Session)" else "Type: Session")
            Spacer(Modifier.height(8.dp))
            Text(saved.name, color = OpalColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(18.dp))
            DetailRow(
                label = if (s.isArabic) "المدة" else "Duration",
                value = RuleEvaluator.formatDurationLabel(saved.durationMinutes, s.isArabic)
            )
            DetailRow(
                label = if (s.isArabic) "الوضع الصارم" else "Hard mode",
                value = if (isHardMode) (if (s.isArabic) "مفعّل" else "Yes") else (if (s.isArabic) "لا" else "No")
            )
            DetailRow(
                label = if (s.isArabic) "المحظور" else "Blocked",
                value = formatRuleTargetSummary(
                    appCount = saved.targetPackages.size,
                    domainCount = if (saved.blockMode == BlockMode.ALLOW_ONLY) {
                        saved.targetDomains.size
                    } else {
                        DomainMatcher.effectiveDomains(saved.targetPackages, saved.targetDomains).size
                    },
                    isArabic = s.isArabic
                )
            )
            Spacer(Modifier.height(18.dp))
            OpalCapsuleButton(
                onClick = onStartNow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (s.isArabic) "بدء الجلسة الآن" else "Start session now", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = onEditClick) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (s.isArabic) "تعديل" else "Edit rule", color = OpalColors.TextPrimary, fontSize = 14.sp)
                }
                TextButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (s.isArabic) "حذف القاعدة" else "Delete rule", color = OpalColors.Crimson, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = OpalColors.Surface,
            title = { Text(if (s.isArabic) "حذف الجلسة؟" else "Delete session rule?", color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(if (s.isArabic) "هل تريد حذف \"${saved.name}\" من قائمة القواعد؟" else "Delete \"${saved.name}\" from saved rules?", color = OpalColors.TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = { showDeleteConfirm = false; onDelete() },
                    containerColor = OpalColors.Crimson,
                    contentColor = Color.White,
                    modifier = Modifier.height(40.dp)
                ) { Text(if (s.isArabic) "حذف" else "Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(s.cancel, color = OpalColors.TextSecondary) }
            }
        )
    }
}
