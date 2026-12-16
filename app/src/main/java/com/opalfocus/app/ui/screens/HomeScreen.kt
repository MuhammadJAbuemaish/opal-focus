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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.DifficultySelector
import com.opalfocus.app.ui.components.FocusScoreGauge
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalGemVisual
import com.opalfocus.app.ui.components.PillBadge
import com.opalfocus.app.ui.theme.OpalColors
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: OpalViewModel,
    onGoToProtection: () -> Unit
) {
    val activeSession by viewModel.activeSession.collectAsState()
    val todayStats by viewModel.todayStats.collectAsState()
    val totalGems by viewModel.totalGems.collectAsState()
    val streak by viewModel.currentStreak.collectAsState()
    val permissions by viewModel.permissionStatus.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()

    val gemTier = GemTier.fromGems(totalGems)

    var sessionName by remember { mutableStateOf("Deep Work") }
    var durationMinutes by remember { mutableIntStateOf(45) }
    var blockMode by remember { mutableStateOf(BlockMode.BLOCK_LIST) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.DEEP_FOCUS) }
    var selectedPackages by remember(appGroups) {
        mutableStateOf(appGroups.firstOrNull()?.packages ?: emptySet())
    }
    var showAppPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: Gem Tier + Streak
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "OpalFocus",
                    color = OpalColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${gemTier.titleEn} Tier • $totalGems Gems",
                    color = OpalColors.CyanEmerald,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = OpalColors.Surface,
                    border = BorderStroke(1.dp, OpalColors.Amber.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = OpalColors.Amber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${streak}d",
                            color = OpalColors.Amber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Permission Health Alert if not ready
        if (!permissions.allRecommendedReady) {
            OpalCard(
                borderColor = OpalColors.Amber.copy(alpha = 0.55f),
                containerColor = OpalColors.Amber.copy(alpha = 0.08f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = OpalColors.Amber)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (!permissions.coreBlockingReady) {
                                "Blocking Engine Setup Required"
                            } else {
                                "Enable Anti-Uninstall Protection"
                            },
                            color = OpalColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Grant Accessibility, Overlay, Usage Access & Device Admin for Opal-grade protection.",
                            color = OpalColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onGoToProtection,
                    colors = ButtonDefaults.buttonColors(containerColor = OpalColors.Amber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Complete Protection Setup", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Score & Gem Showcase Card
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
                    OpalGemVisual(size = 74.dp)
                    Spacer(Modifier.height(6.dp))
                    PillBadge(text = "ALL PRO UNLOCKED", color = OpalColors.Amethyst)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatMini("${todayStats.focusMinutes}m", "Focused")
                StatMini("${todayStats.blockedAttempts}", "Blocked")
                StatMini("${todayStats.savedMinutes}m", "Saved")
                StatMini("+${todayStats.gemsEarned}", "Gems")
            }
        }

        // Active Session OR New Session Builder
        val currentSession = activeSession
        if (currentSession != null && currentSession.isActive &&
            currentSession.endTimeMillis > System.currentTimeMillis()
        ) {
            ActiveSessionCard(
                sessionName = currentSession.name,
                difficulty = currentSession.difficulty,
                blockMode = currentSession.blockMode,
                appCount = currentSession.targetPackages.size,
                endTimeMillis = currentSession.endTimeMillis,
                breakEndMillis = currentSession.breakEndMillis,
                onTakeBreak = { viewModel.takeBreak() },
                onEndEarly = { viewModel.endSessionEarly() }
            )
        } else {
            OpalCard {
                Text(
                    text = "Start Focus Session",
                    color = OpalColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = sessionName,
                    onValueChange = { sessionName = it },
                    label = { Text("Session Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                // Duration Presets + Slider
                Text(
                    text = "Duration: $durationMinutes min",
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
                            label = { Text("${preset}m") }
                        )
                    }
                }
                Slider(
                    value = durationMinutes.toFloat(),
                    onValueChange = { durationMinutes = it.toInt().coerceIn(5, 240) },
                    valueRange = 5f..240f,
                    colors = SliderDefaults.colors(
                        thumbColor = OpalColors.CyanEmerald,
                        activeTrackColor = OpalColors.CyanEmerald
                    )
                )

                // Blocklist vs Allow-Only Mode
                Text(
                    text = "Blocking Mode",
                    color = OpalColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = blockMode == BlockMode.BLOCK_LIST,
                        onClick = { blockMode = BlockMode.BLOCK_LIST },
                        label = { Text("Block Selected") }
                    )
                    FilterChip(
                        selected = blockMode == BlockMode.ALLOW_ONLY,
                        onClick = { blockMode = BlockMode.ALLOW_ONLY },
                        label = { Text("Allow Only (Whitelist)") }
                    )
                }

                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showAppPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, OpalColors.CardBorder)
                ) {
                    Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (blockMode == BlockMode.BLOCK_LIST) {
                            "Apps to Block (${selectedPackages.size} selected)"
                        } else {
                            "Allowed Essential Apps (${selectedPackages.size} selected)"
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))
                DifficultySelector(
                    selected = difficulty,
                    onSelect = { difficulty = it }
                )

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        viewModel.startSession(
                            name = sessionName,
                            durationMinutes = durationMinutes,
                            blockMode = blockMode,
                            packages = selectedPackages,
                            difficulty = difficulty
                        )
                    },
                    enabled = selectedPackages.isNotEmpty() || blockMode == BlockMode.ALLOW_ONLY,
                    colors = ButtonDefaults.buttonColors(containerColor = OpalColors.CyanEmerald),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF031914)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Start Blocking Now",
                        color = Color(0xFF031914),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = if (blockMode == BlockMode.BLOCK_LIST) "Select Apps to Block" else "Select Allowed Apps",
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
    appCount: Int,
    endTimeMillis: Long,
    breakEndMillis: Long,
    onTakeBreak: () -> Unit,
    onEndEarly: () -> Unit
) {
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
    val accent = if (difficulty == DifficultyLevel.DEEP_FOCUS) OpalColors.Crimson else OpalColors.CyanEmerald

    OpalCard(
        borderColor = accent.copy(alpha = 0.7f),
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
                text = if (isOnBreak) "ON BREAK" else difficulty.name.replace('_', ' '),
                color = if (isOnBreak) OpalColors.Amber else accent
            )
        }
        Spacer(Modifier.height(12.dp))
        val sec = remainingMillis / 1000L
        val formatted = String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
        Text(
            text = formatted,
            color = accent,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (blockMode == BlockMode.ALLOW_ONLY) {
                "Allow-Only Mode • $appCount apps allowed"
            } else {
                "Blocking $appCount distracting apps"
            },
            color = OpalColors.TextSecondary,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))

        if (difficulty == DifficultyLevel.DEEP_FOCUS) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Deep Focus Locked — cannot be cancelled or uninstalled until finished.",
                    color = OpalColors.Crimson,
                    fontSize = 12.sp
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onTakeBreak, modifier = Modifier.weight(1f)) {
                    Text("5-Min Break")
                }
                TextButton(onClick = onEndEarly, modifier = Modifier.weight(1f)) {
                    Text("End Session", color = OpalColors.Crimson)
                }
            }
        }
    }
}

@Composable
private fun StatMini(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = OpalColors.TextMuted, fontSize = 11.sp)
    }
}
