package com.opalfocus.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.service.PermissionHelper
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppIconCluster
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.LanguagePillSwitcher
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalGemVisual
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.PillBadge
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(viewModel: OpalViewModel) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val language by viewModel.appLanguage.collectAsState()
    val permissions by viewModel.permissionStatus.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()

    var step by remember { mutableIntStateOf(0) }
    var habitHours by remember { mutableIntStateOf(5) }
    var selectedPackages by remember(appGroups) {
        mutableStateOf(appGroups.firstOrNull()?.packages ?: emptySet())
    }
    var showAppPicker by remember { mutableStateOf(false) }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissionsAndUsage()
    }

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${step + 1} / 4",
                        color = OpalColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LanguagePillSwitcher(
                        current = language,
                        onSelect = { viewModel.setLanguage(it) }
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (step + 1) / 4f },
                    color = OpalColors.PrimaryWhite,
                    trackColor = OpalColors.SurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when (step) {
                    0 -> {
                        OpalGemVisual(size = 114.dp)
                        Spacer(Modifier.height(20.dp))
                        PillBadge(
                            text = if (s.isArabic) "PRO مفتوح مجاناً" else "PRO UNLOCKED",
                            color = OpalColors.Amethyst
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = s.onboardWelcomeTitle,
                            color = OpalColors.TextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = s.onboardWelcomeSub,
                            color = OpalColors.TextSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(22.dp))
                        OpalCard {
                            Text(
                                text = s.onboardLanguageLabel,
                                color = OpalColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(10.dp))
                            LanguagePillSwitcher(
                                current = language,
                                onSelect = { viewModel.setLanguage(it) }
                            )
                        }
                    }

                    1 -> {
                        Text(
                            text = s.onboardHabitTitle,
                            color = OpalColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = s.onboardHabitSub,
                            color = OpalColors.TextSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(24.dp))
                        OpalCard {
                            Text(
                                text = s.onboardHoursPerDay(habitHours),
                                color = OpalColors.TextPrimary,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(10.dp))
                            Slider(
                                value = habitHours.toFloat(),
                                onValueChange = { habitHours = it.roundToInt().coerceIn(1, 14) },
                                valueRange = 1f..14f,
                                colors = SliderDefaults.colors(
                                    thumbColor = OpalColors.PrimaryWhite,
                                    activeTrackColor = OpalColors.PrimaryWhite
                                )
                            )
                            Spacer(Modifier.height(8.dp))
                            val approxYears = ((habitHours * 0.5f * 50f) / 24f).roundToInt().coerceAtLeast(1)
                            Text(
                                text = s.onboardYearsSaved(approxYears),
                                color = OpalColors.CyanEmerald,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    2 -> {
                        Text(
                            text = s.onboardAppsTitle,
                            color = OpalColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = s.onboardAppsSub,
                            color = OpalColors.TextSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        OpalCard {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                appGroups.forEach { group ->
                                    val allIn = group.packages.isNotEmpty() && group.packages.all { it in selectedPackages }
                                    FilterChip(
                                        selected = allIn,
                                        onClick = {
                                            selectedPackages = if (allIn) {
                                                selectedPackages - group.packages
                                            } else {
                                                selectedPackages + group.packages
                                            }
                                        },
                                        label = { Text("${group.name} (${group.packages.size})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = OpalColors.PrimaryWhite,
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                }
                            }
                            if (selectedPackages.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                AppIconCluster(packages = selectedPackages, maxVisible = 7)
                            }
                            Spacer(Modifier.height(14.dp))
                            OpalOutlinedCapsuleButton(
                                onClick = { showAppPicker = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(s.selectAppsToBlock(selectedPackages.size))
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = s.onboardPermsTitle,
                            color = OpalColors.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = s.onboardPermsSub,
                            color = OpalColors.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))

                        OpalCard {
                            OnboardPermRow(s.permUsageTitle, permissions.usageStatsGranted) {
                                PermissionHelper.openUsageAccessSettings(context)
                            }
                            OnboardPermRow(s.permOverlayTitle, permissions.overlayGranted) {
                                PermissionHelper.openOverlaySettings(context)
                            }
                            OnboardPermRow(s.permAccessibilityTitle, permissions.accessibilityEnabled) {
                                PermissionHelper.openAccessibilitySettings(context)
                            }
                            OnboardPermRow(s.permDeviceAdminTitle, permissions.deviceAdminActive) {
                                deviceAdminLauncher.launch(PermissionHelper.createDeviceAdminIntent(context))
                            }
                            OnboardPermRow(s.permBatteryTitle, permissions.batteryOptimizationIgnored) {
                                PermissionHelper.requestIgnoreBatteryOptimizations(context)
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        if (!permissions.accessibilityEnabled) {
                            OpalCard(
                                borderColor = OpalColors.Amber.copy(alpha = 0.5f),
                                containerColor = Color(0xFF17130A)
                            ) {
                                Text(
                                    text = s.onboardRestrictedNote,
                                    color = OpalColors.TextPrimary,
                                    fontSize = 11.sp
                                )
                                Spacer(Modifier.height(10.dp))
                                OpalOutlinedCapsuleButton(
                                    onClick = { PermissionHelper.openAppInfoSettings(context) },
                                    borderColor = OpalColors.Amber.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(s.openAppInfoRestrictedBtn, color = OpalColors.Amber, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    OpalOutlinedCapsuleButton(
                        onClick = { step-- },
                        modifier = Modifier
                            .weight(0.4f)
                            .height(52.dp)
                    ) {
                        Text(s.back)
                    }
                } else {
                    TextButton(
                        onClick = { viewModel.completeOnboarding(null) },
                        modifier = Modifier.weight(0.4f)
                    ) {
                        Text(s.skipForNow, color = OpalColors.TextMuted)
                    }
                }

                OpalCapsuleButton(
                    onClick = {
                        if (step < 3) {
                            step++
                        } else {
                            viewModel.completeOnboarding(selectedPackages)
                        }
                    },
                    modifier = Modifier
                        .weight(0.6f)
                        .height(52.dp)
                ) {
                    Text(
                        text = if (step < 3) s.next else s.finishSetup,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = s.onboardAppsTitle,
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = selectedPackages,
            onDismiss = { showAppPicker = false },
            onConfirm = {
                selectedPackages = it
                showAppPicker = false
            }
        )
    }
}

@Composable
private fun OnboardPermRow(
    title: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) OpalColors.CyanEmerald else OpalColors.Amber,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            color = OpalColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (!granted) {
            OpalOutlinedCapsuleButton(
                onClick = onClick,
                modifier = Modifier.height(34.dp)
            ) {
                Text(s.enableBtn, fontSize = 11.sp)
            }
        } else {
            PillBadge(text = s.enabledBadge, color = OpalColors.CyanEmerald)
        }
    }
}
