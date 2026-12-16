package com.opalfocus.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.PillBadge
import com.opalfocus.app.ui.components.PinVerifyDialog
import com.opalfocus.app.ui.theme.OpalColors
import com.opalfocus.app.service.PermissionHelper

@Composable
fun ProtectionScreen(viewModel: OpalViewModel) {
    val context = LocalContext.current
    val permissions by viewModel.permissionStatus.collectAsState()
    val config by viewModel.protectionConfig.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val schedules by viewModel.schedules.collectAsState()

    val strictLockNow = RuleEvaluator.hasActiveStrictLock(
        System.currentTimeMillis(),
        activeSession,
        schedules
    )

    var showSetPinDialog by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun guardMutation(action: () -> Unit) {
        if (strictLockNow) return
        if (!config.pinCode.isNullOrBlank()) {
            pendingPinAction = action
        } else {
            action()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Protection & Shield",
                color = OpalColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            PillBadge(
                text = if (permissions.allRecommendedReady) "ARMED" else "SETUP NEEDED",
                color = if (permissions.allRecommendedReady) OpalColors.CyanEmerald else OpalColors.Amber
            )
        }

        if (strictLockNow) {
            OpalCard(
                borderColor = OpalColors.Crimson.copy(alpha = 0.7f),
                containerColor = OpalColors.Crimson.copy(alpha = 0.1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Deep Focus is active — protection toggles cannot be weakened until your session or schedule ends.",
                        color = OpalColors.TextPrimary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // System Permissions Card
        OpalCard {
            Text(
                text = "System Permissions (Zero-Polling Engine)",
                color = OpalColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))

            PermissionRow(
                title = "Accessibility Blocking Engine",
                subtitle = "Detects app launches instantly via window events (no battery-draining polling).",
                granted = permissions.accessibilityEnabled,
                onClick = { PermissionHelper.openAccessibilitySettings(context) }
            )
            PermissionRow(
                title = "Device Admin (Anti-Uninstall)",
                subtitle = "Blocks normal uninstall button while active.",
                granted = permissions.deviceAdminActive,
                onClick = { PermissionHelper.requestDeviceAdmin(context) }
            )
            PermissionRow(
                title = "Display Over Other Apps",
                subtitle = "Shows full-screen lock immediately over blocked apps.",
                granted = permissions.overlayGranted,
                onClick = { PermissionHelper.openOverlaySettings(context) }
            )
            PermissionRow(
                title = "Usage Access",
                subtitle = "Powers daily minute/open limits and Screen Time insights.",
                granted = permissions.usageStatsGranted,
                onClick = { PermissionHelper.openUsageAccessSettings(context) }
            )
            PermissionRow(
                title = "Unrestricted Battery Mode",
                subtitle = "Stops MIUI/Samsung from killing the Accessibility guard while keeping CPU asleep.",
                granted = permissions.batteryOptimizationIgnored,
                onClick = { PermissionHelper.requestIgnoreBatteryOptimizations(context) }
            )
            if (PermissionHelper.isXiaomiOrMiui()) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { PermissionHelper.openMiuiAutostartSettings(context) },
                    border = BorderStroke(1.dp, OpalColors.Amber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Redmi / MIUI: Enable Autostart & No Restrictions", color = OpalColors.Amber, fontSize = 12.sp)
                }
            }
        }

        // Hardening & Anti-Bypass Settings
        OpalCard {
            Text(
                text = "Anti-Uninstall & Anti-Bypass",
                color = OpalColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))

            ToggleRow(
                title = "Always-On Uninstall Guard",
                subtitle = "Guards Settings & Package Installer from removing OpalFocus even outside sessions.",
                checked = config.antiUninstallAlwaysOn,
                enabled = !strictLockNow,
                onCheckedChange = { next ->
                    guardMutation { viewModel.updateProtectionConfig(config.copy(antiUninstallAlwaysOn = next)) }
                }
            )
            ToggleRow(
                title = "Settings Guard During Rules",
                subtitle = "Blocks Accessibility / Device Admin / Force Stop pages while rules run.",
                checked = config.blockSettingsDuringActiveRules,
                enabled = !strictLockNow,
                onCheckedChange = { next ->
                    guardMutation { viewModel.updateProtectionConfig(config.copy(blockSettingsDuringActiveRules = next)) }
                }
            )
            ToggleRow(
                title = "Lock Date & Time Settings",
                subtitle = "Prevents changing the system clock to bypass schedules.",
                checked = config.blockDateTimeTamper,
                enabled = !strictLockNow,
                onCheckedChange = { next ->
                    guardMutation { viewModel.updateProtectionConfig(config.copy(blockDateTimeTamper = next)) }
                }
            )
            ToggleRow(
                title = "Live Session Notification",
                subtitle = "Displays lightweight remaining-time notification during Focus Sessions.",
                checked = config.showTimerNotification,
                enabled = true,
                onCheckedChange = { next ->
                    viewModel.updateProtectionConfig(config.copy(showTimerNotification = next))
                }
            )

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { guardMutation { showSetPinDialog = true } },
                    enabled = !strictLockNow,
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (config.pinCode.isNullOrBlank()) "Set PIN Lock" else "Change PIN")
                }
                if (!config.pinCode.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            guardMutation { viewModel.updateProtectionConfig(config.copy(pinCode = null)) }
                        },
                        enabled = !strictLockNow,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Remove PIN", color = OpalColors.Crimson)
                    }
                }
            }

            if (config.antiUninstallAlwaysOn && !strictLockNow) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        guardMutation { viewModel.repo.grantMaintenanceWindow(5) }
                    },
                    border = BorderStroke(1.dp, OpalColors.Amber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Unlock Settings for 5 Min (Safe Maintenance)", color = OpalColors.Amber, fontSize = 12.sp)
                }
            }
        }
    }

    if (showSetPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            containerColor = OpalColors.Surface,
            title = { Text("Set 4-6 Digit PIN", color = OpalColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("PIN Code") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPin.length >= 4) {
                            viewModel.updateProtectionConfig(config.copy(pinCode = newPin))
                            showSetPinDialog = false
                        }
                    },
                    enabled = newPin.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = OpalColors.CyanEmerald)
                ) {
                    Text("Save PIN", color = Color(0xFF031914), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSetPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingPinAction?.let { action ->
        PinVerifyDialog(
            title = "Enter PIN to Modify Protection",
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
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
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
            OutlinedButton(onClick = onClick) {
                Text("Enable", fontSize = 12.sp)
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
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = OpalColors.CyanEmerald)
        )
    }
}
