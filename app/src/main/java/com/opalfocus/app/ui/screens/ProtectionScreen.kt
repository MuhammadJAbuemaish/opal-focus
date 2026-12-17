package com.opalfocus.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import com.opalfocus.app.ui.components.OpalSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.service.PermissionHelper
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.LanguagePillSwitcher
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalHardModeConfirmSheet
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.PillBadge
import com.opalfocus.app.ui.components.PinVerifyDialog
import com.opalfocus.app.ui.theme.LocalOpalThemePalette
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors

@Composable
fun ProtectionScreen(
    viewModel: OpalViewModel,
    onBack: () -> Unit = {}
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val permissions by viewModel.permissionStatus.collectAsState()
    val config by viewModel.protectionConfig.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val schedules by viewModel.schedules.collectAsState()
    val language by viewModel.appLanguage.collectAsState()

    val strictLockNow = RuleEvaluator.hasActiveStrictLock(
        System.currentTimeMillis(),
        activeSession,
        schedules
    )

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissionsAndUsage()
    }

    var showSetPinDialog by remember { mutableStateOf(false) }
    var showPinInfoDialog by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingStrictEnableWarning by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var showStrictLockInfoDialog by remember { mutableStateOf(false) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var showAccessibilityGuide by remember { mutableStateOf(false) }
    val liveConnected by viewModel.accessibilityLiveConnected.collectAsState()

    fun guardMutation(allowDuringStrict: Boolean = false, action: () -> Unit) {
        if (strictLockNow && !allowDuringStrict) {
            showStrictLockInfoDialog = true
            return
        }
        if (!config.pinCode.isNullOrBlank()) {
            pendingPinAction = action
        } else {
            action()
        }
    }

    fun confirmIrreversibleToggle(
        turningOn: Boolean,
        warningTitle: String,
        action: () -> Unit
    ) {
        if (turningOn) {
            pendingStrictEnableWarning = warningTitle to { guardMutation(allowDuringStrict = true, action = action) }
        } else {
            guardMutation(allowDuringStrict = false, action = action)
        }
    }

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = s.back,
                            tint = OpalColors.TextPrimary
                        )
                    }
                    Text(
                        text = s.settingsTitle,
                        color = OpalColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                PillBadge(
                    text = if (permissions.allRecommendedReady) s.enabledBadge else "SETUP",
                    color = if (permissions.allRecommendedReady) OpalColors.CyanEmerald else OpalColors.Amber
                )
            }

            // Language Switcher Card
            OpalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.languageTitle,
                        color = OpalColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LanguagePillSwitcher(
                        current = language,
                        onSelect = { viewModel.setLanguage(it) }
                    )
                }
            }

            // App Theme Card (Gem Milestone Theme switcher + Reset to default)
            val themePalette = LocalOpalThemePalette.current
            val activeThemeStoneId by viewModel.activeThemeStoneId.collectAsState()
            OpalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(themePalette.accent)
                                .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        )
                        Column {
                            Text(
                                text = if (s.isArabic) "ثيم التطبيق" else "App Theme",
                                color = OpalColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (s.isArabic) themePalette.nameAr else themePalette.nameEn,
                                color = themePalette.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (activeThemeStoneId != null) {
                        OpalOutlinedCapsuleButton(
                            onClick = { viewModel.applyMilestoneTheme(null) },
                            borderColor = themePalette.accent.copy(alpha = 0.5f),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                text = if (s.isArabic) "الافتراضي" else "Reset default",
                                color = themePalette.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (activeThemeStoneId == null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (s.isArabic) {
                            "افتح أحجار الإنجازات في صفحة MileStones ثم اضغط «تطبيق الثيم» لتغيير ألوان التطبيق بالكامل."
                        } else {
                            "Reveal Gems in MileStones and tap \"Apply theme\" on any unlocked crystal to customize your app colors."
                        },
                        color = OpalColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            if (strictLockNow) {
                androidx.compose.material3.Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF140B0E),
                    border = androidx.compose.foundation.BorderStroke(1.dp, OpalColors.Crimson.copy(alpha = 0.50f)),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(Color(0xFF1E1015), Color(0xFF120B0E))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(OpalColors.Crimson.copy(alpha = 0.16f))
                                .border(1.dp, OpalColors.Crimson.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = OpalColors.Crimson,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (s.isArabic) "حماية الوضع الصارم نشطة" else "Hard Mode Lock Active",
                                color = OpalColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = s.deepFocusLockedMsg,
                                color = OpalColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // System Permissions Card
            OpalCard {
                Text(
                    text = s.permissionsSection,
                    color = OpalColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))

                PermissionRow(
                    title = s.permUsageTitle,
                    subtitle = s.permUsageSub,
                    granted = permissions.usageStatsGranted,
                    onClick = { PermissionHelper.openUsageAccessSettings(context) }
                )
                PermissionRow(
                    title = s.permOverlayTitle,
                    subtitle = s.permOverlaySub,
                    granted = permissions.overlayGranted,
                    onClick = { PermissionHelper.openOverlaySettings(context) }
                )
                PermissionRow(
                    title = s.permAccessibilityTitle,
                    subtitle = if (permissions.accessibilityEnabled && !liveConnected) {
                        if (s.isArabic) "مفعل في الإعدادات لكن متوقف بالخلفية — اضغط للتفعيل السريع."
                        else "Enabled in Settings, binder asleep — tap for 2-step unlock."
                    } else s.permAccessibilitySub,
                    granted = permissions.accessibilityEnabled && liveConnected,
                    onClick = {
                        if (!config.accessibilityConsentAccepted) {
                            showAccessibilityDisclosure = true
                        } else if (!permissions.accessibilityEnabled || !liveConnected) {
                            showAccessibilityGuide = true
                        } else {
                            PermissionHelper.openAccessibilitySettings(context)
                        }
                    }
                )

                if (!permissions.accessibilityEnabled || !liveConnected) {
                    TextButton(
                        onClick = {
                            if (!config.accessibilityConsentAccepted) {
                                showAccessibilityDisclosure = true
                            } else {
                                showAccessibilityGuide = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (s.isArabic) "هل تواجه صعوبة في التفعيل؟ افتح الدليل السريع (خطوتان)" else "Need help unlocking Accessibility? Open 2-step guide",
                            color = OpalColors.Amber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                PermissionRow(
                    title = s.permDeviceAdminTitle,
                    subtitle = s.permDeviceAdminSub,
                    granted = permissions.deviceAdminActive,
                    onClick = {
                        deviceAdminLauncher.launch(PermissionHelper.createDeviceAdminIntent(context))
                    }
                )
                PermissionRow(
                    title = s.permBatteryTitle,
                    subtitle = s.permBatterySub,
                    granted = permissions.batteryOptimizationIgnored,
                    onClick = {
                        if (PermissionHelper.isXiaomiOrMiui()) {
                            PermissionHelper.openMiuiBatteryNoRestrictions(context)
                        } else {
                            PermissionHelper.requestIgnoreBatteryOptimizations(context)
                        }
                    }
                )
                if (PermissionHelper.isXiaomiOrMiui()) {
                    Spacer(Modifier.height(8.dp))
                    OpalOutlinedCapsuleButton(
                        onClick = { PermissionHelper.openMiuiAutostartSettings(context) },
                        borderColor = OpalColors.Amber.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(s.miuiAutostartBtn, color = OpalColors.Amber, fontSize = 12.sp)
                    }
                }
            }

            // Hardening & Anti-Bypass Settings
            OpalCard {
                Text(
                    text = s.hardeningSection,
                    color = OpalColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))

                ToggleRow(
                    title = s.toggleAlwaysOnGuard,
                    subtitle = s.toggleAlwaysOnGuardSub,
                    checked = config.antiUninstallAlwaysOn,
                    enabled = true,
                    onCheckedChange = { next ->
                        confirmIrreversibleToggle(next, s.toggleAlwaysOnGuard) {
                            viewModel.updateProtectionConfig(config.copy(antiUninstallAlwaysOn = next))
                        }
                    }
                )
                ToggleRow(
                    title = s.toggleSettingsGuard,
                    subtitle = s.toggleSettingsGuardSub,
                    checked = config.blockSettingsDuringActiveRules,
                    enabled = true,
                    onCheckedChange = { next ->
                        confirmIrreversibleToggle(next, s.toggleSettingsGuard) {
                            viewModel.updateProtectionConfig(config.copy(blockSettingsDuringActiveRules = next))
                        }
                    }
                )
                ToggleRow(
                    title = s.toggleClockGuard,
                    subtitle = s.toggleClockGuardSub,
                    checked = config.blockDateTimeTamper,
                    enabled = true,
                    onCheckedChange = { next ->
                        confirmIrreversibleToggle(next, s.toggleClockGuard) {
                            viewModel.updateProtectionConfig(config.copy(blockDateTimeTamper = next))
                        }
                    }
                )
                ToggleRow(
                    title = s.toggleLiveNotif,
                    subtitle = if (s.isArabic) "إشعار صامت في شريط الإشعارات يعرض الوقت المتبقي لجلسة التركيز النشطة" else "Silent countdown in your Android notification bar during an active session.",
                    checked = config.showTimerNotification,
                    enabled = true,
                    onCheckedChange = { next ->
                        viewModel.updateProtectionConfig(config.copy(showTimerNotification = next))
                    }
                )
                ToggleRow(
                    title = if (s.isArabic) "مؤشر التركيز العائم (Autofocus Pill)" else "Autofocus Floating Pill",
                    subtitle = if (s.isArabic) "الكبسولة الصغيرة العائمة فوق التطبيقات المشتتة (اسحبها للأسفل للإخفاء)" else "Draggable floating pill over distracting apps (shows break/limit timer).",
                    checked = config.autofocusOverlayEnabled,
                    enabled = true,
                    onCheckedChange = { next ->
                        viewModel.updateProtectionConfig(config.copy(autofocusOverlayEnabled = next))
                    }
                )
                ToggleRow(
                    title = if (s.isArabic) "حظر المتصفحات غير المدعومة" else "Block unsupported browsers",
                    subtitle = if (s.isArabic) "يحظر المتصفحات غير المعروفة أثناء تفعيل قواعد المواقع لمنع التحايل" else "Block unknown browsers while website rules are active",
                    checked = config.blockUnsupportedBrowsers,
                    enabled = true,
                    onCheckedChange = { next ->
                        confirmIrreversibleToggle(
                            next,
                            if (s.isArabic) "حظر المتصفحات غير المدعومة" else "Block unsupported browsers"
                        ) {
                            viewModel.updateProtectionConfig(config.copy(blockUnsupportedBrowsers = next))
                        }
                    }
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { showPinInfoDialog = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = if (s.isArabic) "معلومات رمز PIN" else "PIN lock info",
                            tint = OpalColors.MintSage,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    OpalOutlinedCapsuleButton(
                        onClick = {
                            val settingFirstPin = config.pinCode.isNullOrBlank()
                            guardMutation(allowDuringStrict = settingFirstPin) { showSetPinDialog = true }
                        },
                        enabled = true,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (config.pinCode.isNullOrBlank()) s.setPinBtn else s.changePinBtn, fontSize = 13.sp)
                    }
                    if (!config.pinCode.isNullOrBlank()) {
                        OpalOutlinedCapsuleButton(
                            onClick = {
                                guardMutation(allowDuringStrict = false) {
                                    viewModel.updateProtectionConfig(config.copy(pinCode = null))
                                }
                            },
                            enabled = true,
                            borderColor = OpalColors.Crimson.copy(alpha = 0.5f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(s.removePinBtn, color = OpalColors.Crimson, fontSize = 13.sp)
                        }
                    }
                }

                if (config.antiUninstallAlwaysOn && !strictLockNow) {
                    Spacer(Modifier.height(10.dp))
                    OpalOutlinedCapsuleButton(
                        onClick = {
                            guardMutation { viewModel.repo.grantMaintenanceWindow(5) }
                        },
                        borderColor = OpalColors.Amber.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(s.maintenanceBtn, color = OpalColors.Amber, fontSize = 12.sp)
                    }
                }
            }

            // About & Creator Attribution Card (sole location for attribution per user request)
            OpalCard {
                Text(
                    text = if (s.isArabic) "حول تطبيق Focus Flow" else "About Focus Flow",
                    color = OpalColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (s.isArabic) {
                        "صُمّم هذا التطبيق لمساعدتك على اغتنام وقتك وتقليل المشتتات الرقمية."
                    } else {
                        "Built to help you make the most of your time and reduce digital distractions."
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (s.isArabic) {
                        "تطوير: محمد جلال"
                    } else {
                        "Developer: Muhammad Jalal"
                    },
                    color = OpalColors.MintSage,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = OpalColors.SurfaceElevated,
                    border = androidx.compose.foundation.BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            runCatching {
                                val mailIntent = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                                    data = android.net.Uri.parse("mailto:muhammadjabuemaish@gmail.com")
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "Focus Flow Feedback")
                                }
                                context.startActivity(mailIntent)
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (s.isArabic) "للتواصل والشكاوى" else "Contact & Support",
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "muhammadjabuemaish@gmail.com",
                            color = OpalColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showSetPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            containerColor = OpalColors.Surface,
            title = { Text(s.setPinBtn, color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (s.isArabic) {
                            "تنبيه: يحمي رمز PIN قواعدك وإعداداتك من التعديل أو الحذف. طالما الوضع الصارم (Hard Mode) نشط، لن يمكنك تغيير الرمز أو إزالته حتى ينتهي القفل."
                        } else {
                            "Notice: PIN Lock protects your rules and shields. While Hard Mode is active, you cannot change or remove the PIN until the session or schedule ends."
                        },
                        color = OpalColors.Amber,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text(if (s.isArabic) "من 4 إلى 6 أرقام" else "4-6 Digits") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                        ),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = {
                        if (newPin.length >= 4) {
                            viewModel.updateProtectionConfig(
                                config.copy(pinCode = com.opalfocus.app.domain.engine.PinSecurity.hashPin(newPin))
                            )
                            showSetPinDialog = false
                        }
                    },
                    enabled = newPin.length >= 4,
                    modifier = Modifier.height(42.dp)
                ) {
                    Text(s.save, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSetPinDialog = false }) { Text(s.cancel) }
            }
        )
    }

    if (showAccessibilityDisclosure) {
        com.opalfocus.app.ui.components.AccessibilityDisclosureDialog(
            isArabic = s.isArabic,
            onAccept = {
                viewModel.updateProtectionConfig(config.copy(accessibilityConsentAccepted = true))
                showAccessibilityDisclosure = false
                showAccessibilityGuide = true
            },
            onDecline = { showAccessibilityDisclosure = false }
        )
    }

    if (showAccessibilityGuide) {
        com.opalfocus.app.ui.components.AccessibilityGuidedSetupSheet(
            isArabic = s.isArabic,
            accessibilityGranted = permissions.accessibilityEnabled,
            batteryUnrestricted = permissions.batteryOptimizationIgnored,
            onDismiss = {
                showAccessibilityGuide = false
                viewModel.refreshPermissionsAndUsage()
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

    pendingStrictEnableWarning?.let { (featureTitle, onConfirmEnable) ->
        OpalHardModeConfirmSheet(
            title = if (s.isArabic) "تفعيل وضع الحماية الصارمة؟" else "Enable Strict Shield?",
            subtitle = if (s.isArabic) {
                "أنت على وشك تفعيل «$featureTitle». يدخل هذا الخيار التطبيق في وضع حماية صارمة لا يمكن التراجع عنه أثناء تشغيل أي جلسة أو قاعدة صارمة."
            } else {
                "You are enabling \"$featureTitle\". In Hard Mode, there is no way out while a strict rule or session is active."
            },
            bullets = if (s.isArabic) {
                listOf(
                    "لن تتمكن من إيقاف هذا الدرع أو إضعاف الحماية أثناء عمل الوضع الصارم (Hard Mode).",
                    "يحمي الجلسات والقواعد النشطة من محاولات الإغلاق أو التحايل عبر إعدادات الهاتف.",
                    "يُعاد السماح بالتعديل فور انتهاء مدة الجلسة أو الجدول الصارم."
                )
            } else {
                listOf(
                    "You won't be able to turn this shield back off while Hard Mode is active.",
                    "Blocks bypass attempts through system settings, uninstall, or clock changes.",
                    "Editing unlocks automatically as soon as your active Hard Mode window ends."
                )
            },
            isArabic = s.isArabic,
            confirmLabel = if (s.isArabic) "تأكيد وتفعيل الحماية" else "Confirm & Enable",
            onConfirm = {
                pendingStrictEnableWarning = null
                onConfirmEnable()
            },
            onDismiss = { pendingStrictEnableWarning = null }
        )
    }

    if (showPinInfoDialog) {
        AlertDialog(
            onDismissRequest = { showPinInfoDialog = false },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (s.isArabic) "كيف يعمل رمز PIN؟" else "What PIN Lock does",
                    color = OpalColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (s.isArabic) {
                        "• يطلب رمز PIN قبل تعديل أو حذف أو إيقاف أي قاعدة أو حد يومي، وقبل إضعاف إعدادات الحماية.\n• مثالي عندما يضع لك شخص موثوق الرمز أو لمنع الإلغاء الاندفاعي.\n• تنبيه هام: أثناء تفعيل الوضع الصارم (Hard Mode)، لا يمكن تغيير أو إزالة رمز PIN حتى تنتهي الجلسة أو القاعدة النشطة."
                    } else {
                        "• Requires your PIN before editing, pausing, or deleting any rule, or weakening protection shields.\n• Ideal for accountability or preventing impulsive unlocks.\n• Important: During active Hard Mode, the PIN cannot be changed or removed until the active lock finishes."
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = { showPinInfoDialog = false },
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(if (s.isArabic) "فهمت" else "Got it", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showStrictLockInfoDialog) {
        AlertDialog(
            onDismissRequest = { showStrictLockInfoDialog = false },
            containerColor = OpalColors.Surface,
            title = {
                Text(
                    text = if (s.isArabic) "الحماية مقفلة مؤقتاً" else "Shields locked",
                    color = OpalColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (s.isArabic) {
                        "لا يمكن إضعاف الحماية أو إزالة رمز PIN أثناء تفعيل جلسة أو جدول بالوضع الصارم (Hard Mode). يمكنك تفعيل حماية إضافية، أو الانتظار حتى انتهاء القفل."
                    } else {
                        "You can enable stronger shields anytime, but disabling shields or removing your PIN is locked while a Hard Mode session or schedule is active."
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = { showStrictLockInfoDialog = false },
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(if (s.isArabic) "حسناً" else "OK", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) OpalColors.CyanEmerald else OpalColors.Amber,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = OpalColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = OpalColors.TextMuted, fontSize = 11.sp)
        }
        if (!granted) {
            Spacer(Modifier.width(8.dp))
            OpalOutlinedCapsuleButton(
                onClick = onClick,
                modifier = Modifier.height(36.dp)
            ) {
                Text(s.enableBtn, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = OpalColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = OpalColors.TextMuted, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        OpalSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            checkedTrackColor = OpalColors.PrimaryWhite
        )
    }
}
