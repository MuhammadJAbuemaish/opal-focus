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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.GemTier
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppIconCluster
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.DifficultySelector
import com.opalfocus.app.ui.components.FocusScoreGauge
import com.opalfocus.app.ui.components.LanguagePillSwitcher
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalGemVisual
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.PillBadge
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: OpalViewModel,
    onGoToProtection: () -> Unit,
    onGoToBlocks: () -> Unit
) {
    val s = LocalStrings.current
    val activeSession by viewModel.activeSession.collectAsState()
    val schedules by viewModel.schedules.collectAsState()
    val todayStats by viewModel.todayStats.collectAsState()
    val totalGems by viewModel.totalGems.collectAsState()
    val streak by viewModel.currentStreak.collectAsState()
    val permissions by viewModel.permissionStatus.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val screenTimeMinutes by viewModel.todayScreenTimeMinutes.collectAsState()
    val language by viewModel.appLanguage.collectAsState()

    val gemTier = GemTier.fromGems(totalGems)

    var sessionName by remember { mutableStateOf("Deep Work") }
    var durationMinutes by remember { mutableIntStateOf(45) }
    var blockMode by remember { mutableStateOf(BlockMode.BLOCK_LIST) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.DEEP_FOCUS) }
    var selectedPackages by remember(appGroups) {
        mutableStateOf(appGroups.firstOrNull()?.packages ?: emptySet())
    }
    var showAppPicker by remember { mutableStateOf(false) }

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minimalist Opal Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "opal",
                            color = OpalColors.TextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(Modifier.width(8.dp))
                        PillBadge(text = s.proUnlockedBadge, color = OpalColors.Amethyst)
                    }
                    val tierName = if (s.isArabic) gemTier.titleAr else gemTier.titleEn
                    Text(
                        text = "$tierName • $totalGems 💎",
                        color = OpalColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = OpalColors.SurfaceElevated,
                        border = BorderStroke(1.dp, OpalColors.CardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = OpalColors.Amber,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "${streak}d",
                                color = OpalColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    LanguagePillSwitcher(
                        current = language,
                        onSelect = { viewModel.setLanguage(it) }
                    )
                }
            }

            // Setup Alert Banner (Sleek dark amber glass, never loud)
            if (!permissions.allRecommendedReady) {
                OpalCard(
                    borderColor = OpalColors.Amber.copy(alpha = 0.45f),
                    containerColor = Color(0xFF17130A)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = OpalColors.Amber)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.setupBannerTitle,
                                color = OpalColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = s.setupBannerSub,
                                color = OpalColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OpalCapsuleButton(
                        onClick = onGoToProtection,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.setupBannerBtn, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Opal Hero Status Card: Focus Score + Glowing Gem
            OpalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FocusScoreGauge(score = todayStats.focusScore)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        OpalGemVisual(size = 86.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${todayStats.blockedAttempts} ${s.blockedCountToday}",
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // 2-Column Opal Metrics Grid (Screen Time Today vs Time Saved)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OpalCard(modifier = Modifier.weight(1f)) {
                    Text(s.screenTimeToday, color = OpalColors.TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatHrsMins(screenTimeMinutes),
                        color = OpalColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OpalCard(modifier = Modifier.weight(1f)) {
                    Text(s.focusedToday, color = OpalColors.TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatHrsMins(todayStats.focusMinutes),
                        color = OpalColors.CyanEmerald,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Active Session OR Quick Start Focus Session Card
            val currentSession = activeSession
            if (currentSession != null && currentSession.isActive &&
                currentSession.endTimeMillis > System.currentTimeMillis()
            ) {
                ActiveSessionCard(
                    sessionName = currentSession.name,
                    difficulty = currentSession.difficulty,
                    blockMode = currentSession.blockMode,
                    targetPackages = currentSession.targetPackages,
                    endTimeMillis = currentSession.endTimeMillis,
                    breakEndMillis = currentSession.breakEndMillis,
                    onTakeBreak = { viewModel.takeBreak() },
                    onEndEarly = { viewModel.endSessionEarly() }
                )
            } else {
                OpalCard {
                    Text(
                        text = s.startBlockNow,
                        color = OpalColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = sessionName,
                        onValueChange = { sessionName = it },
                        label = { Text(s.sessionNameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = s.durationLabel(durationMinutes),
                        color = OpalColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 45, 60, 90, 120).forEach { preset ->
                            FilterChip(
                                selected = durationMinutes == preset,
                                onClick = { durationMinutes = preset },
                                label = { Text("${preset}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OpalColors.PrimaryWhite,
                                    selectedLabelColor = Color.Black
                                )
                            )
                        }
                    }
                    Slider(
                        value = durationMinutes.toFloat(),
                        onValueChange = { durationMinutes = it.toInt().coerceIn(5, 240) },
                        valueRange = 5f..240f,
                        colors = SliderDefaults.colors(
                            thumbColor = OpalColors.PrimaryWhite,
                            activeTrackColor = OpalColors.PrimaryWhite,
                            inactiveTrackColor = OpalColors.CardBorder
                        )
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = blockMode == BlockMode.BLOCK_LIST,
                            onClick = { blockMode = BlockMode.BLOCK_LIST },
                            label = { Text(s.blockSelectedMode) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OpalColors.PrimaryWhite,
                                selectedLabelColor = Color.Black
                            )
                        )
                        FilterChip(
                            selected = blockMode == BlockMode.ALLOW_ONLY,
                            onClick = { blockMode = BlockMode.ALLOW_ONLY },
                            label = { Text(s.allowOnlyMode) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OpalColors.PrimaryWhite,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    OpalOutlinedCapsuleButton(
                        onClick = { showAppPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (blockMode == BlockMode.BLOCK_LIST) {
                                s.selectAppsToBlock(selectedPackages.size)
                            } else {
                                s.selectAppsToAllow(selectedPackages.size)
                            }
                        )
                    }

                    if (selectedPackages.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        AppIconCluster(packages = selectedPackages, maxVisible = 7)
                    }

                    Spacer(Modifier.height(14.dp))
                    DifficultySelector(
                        selected = difficulty,
                        onSelect = { difficulty = it }
                    )

                    Spacer(Modifier.height(18.dp))
                    OpalCapsuleButton(
                        onClick = {
                            viewModel.startSession(
                                name = sessionName,
                                durationMinutes = durationMinutes,
                                blockMode = blockMode,
                                packages = selectedPackages,
                                difficulty = difficulty
                            )
                        },
                        enabled = selectedPackages.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = s.startBlockNow,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Active Rule Boxes Preview on Home
            OpalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.activeBlocksSection,
                        color = OpalColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onGoToBlocks) {
                        Text(s.navBlocks, color = OpalColors.TextSecondary, fontSize = 13.sp)
                    }
                }
                val enabledSchedules = schedules.filter { it.isEnabled }
                if (enabledSchedules.isEmpty()) {
                    Text(s.noActiveBlocks, color = OpalColors.TextMuted, fontSize = 12.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        enabledSchedules.take(3).forEach { rule ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = OpalColors.SurfaceElevated,
                                border = BorderStroke(1.dp, OpalColors.CardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.name, color = OpalColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${String.format(Locale.US, "%02d:%02d", rule.startMinuteOfDay / 60, rule.startMinuteOfDay % 60)} - ${String.format(Locale.US, "%02d:%02d", rule.endMinuteOfDay / 60, rule.endMinuteOfDay % 60)}",
                                            color = OpalColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        AppIconCluster(packages = rule.targetPackages, maxVisible = 5)
                                    }
                                    PillBadge(
                                        text = rule.difficulty.name.replace('_', ' '),
                                        color = if (rule.difficulty == DifficultyLevel.DEEP_FOCUS) OpalColors.Crimson else OpalColors.ElectricBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = if (blockMode == BlockMode.BLOCK_LIST) s.selectAppsToBlock(selectedPackages.size) else s.selectAppsToAllow(selectedPackages.size),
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
private fun ActiveSessionCard(
    sessionName: String,
    difficulty: DifficultyLevel,
    blockMode: BlockMode,
    targetPackages: Set<String>,
    endTimeMillis: Long,
    breakEndMillis: Long,
    onTakeBreak: () -> Unit,
    onEndEarly: () -> Unit
) {
    val s = LocalStrings.current
    var remainingMillis by remember {
        mutableLongStateOf((endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L))
    }
    LaunchedEffect(endTimeMillis) {
        while (remainingMillis > 0L) {
            remainingMillis = (endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    val isOnBreak = System.currentTimeMillis() < breakEndMillis
    val accent = if (difficulty == DifficultyLevel.DEEP_FOCUS) OpalColors.Crimson else OpalColors.ElectricBlue

    OpalCard(
        borderColor = accent.copy(alpha = 0.6f),
        containerColor = OpalColors.SurfaceElevated
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sessionName,
                color = OpalColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            PillBadge(
                text = if (isOnBreak) "BREAK" else difficulty.name.replace('_', ' '),
                color = if (isOnBreak) OpalColors.Amber else accent
            )
        }
        Spacer(Modifier.height(12.dp))
        val sec = remainingMillis / 1000L
        val formatted = String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
        Text(
            text = formatted,
            color = OpalColors.TextPrimary,
            fontSize = 38.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (blockMode == BlockMode.ALLOW_ONLY) s.allowOnlyMode else s.blockSelectedMode,
            color = OpalColors.TextSecondary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(8.dp))
        AppIconCluster(packages = targetPackages, maxVisible = 6)
        Spacer(Modifier.height(14.dp))

        if (difficulty == DifficultyLevel.DEEP_FOCUS) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = s.deepFocusLockedMsg,
                    color = OpalColors.Crimson,
                    fontSize = 12.sp
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpalOutlinedCapsuleButton(onClick = onTakeBreak, modifier = Modifier.weight(1f)) {
                    Text(s.takeBreak5m)
                }
                TextButton(onClick = onEndEarly, modifier = Modifier.weight(1f)) {
                    Text(s.endSession, color = OpalColors.Crimson)
                }
            }
        }
    }
}

private fun formatHrsMins(mins: Int): String {
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
