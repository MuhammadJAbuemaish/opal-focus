package com.opalfocus.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.DifficultySelector
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.PillBadge
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import kotlinx.coroutines.delay
import java.util.Locale

private data class TimerPresetCardData(
    val title: String,
    val subtitle: String,
    val durationMinutes: Int,
    val gradientColors: List<Color>,
    val difficulty: DifficultyLevel = DifficultyLevel.DEEP_FOCUS
)

/**
 * Exact match to Opal's "Timer" tab:
 * - Retro Digital LCD Clock Display (`30:00`)
 * - `-` | `30m` | `+` Duration Stepper
 * - Pure White `▶ Start` Capsule CTA
 * - `Block apps` configuration pill
 * - `For you` cards (Deep study, Commute, Workout, Reading, Weekend zen)
 * - `Digital detox` cards (Touch grass 8h, Quiet day 1d, Digital sabbath 2d, The retreat 5d — capped cleanly at 24h max per OS session safety)
 */
@Composable
fun TimerScreen(viewModel: OpalViewModel) {
    val s = LocalStrings.current
    val activeSession by viewModel.activeSession.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()

    var durationMinutes by remember { mutableIntStateOf(30) }
    var blockMode by remember { mutableStateOf(BlockMode.BLOCK_LIST) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.DEEP_FOCUS) }
    var selectedPackages by remember(appGroups) {
        mutableStateOf(appGroups.firstOrNull()?.packages ?: emptySet())
    }
    var showBlockConfigDialog by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }

    val forYouPresets = remember(s.isArabic) {
        listOf(
            TimerPresetCardData(
                title = if (s.isArabic) "مذاكرة عميقة" else "Deep study",
                subtitle = "1h 30m",
                durationMinutes = 90,
                gradientColors = listOf(Color(0xFF1F3B6E), Color(0xFF0E182B))
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "المواصلات" else "Commute",
                subtitle = "30m",
                durationMinutes = 30,
                gradientColors = listOf(Color(0xFF5A2A27), Color(0xFF1A141A))
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "تمرين رياضي" else "Workout",
                subtitle = "1h",
                durationMinutes = 60,
                gradientColors = listOf(Color(0xFF164A5E), Color(0xFF0E1B24))
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "قراءة" else "Reading",
                subtitle = "30m",
                durationMinutes = 30,
                gradientColors = listOf(Color(0xFF3E245C), Color(0xFF130E1D))
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "هدوء نهاية الأسبوع" else "Weekend zen",
                subtitle = "1h",
                durationMinutes = 60,
                gradientColors = listOf(Color(0xFF1E4C46), Color(0xFF0D1D1A))
            )
        )
    }

    val detoxPresets = remember(s.isArabic) {
        listOf(
            TimerPresetCardData(
                title = if (s.isArabic) "فصل طويل" else "Touch grass",
                subtitle = if (s.isArabic) "8 ساعات" else "8 hours",
                durationMinutes = 8 * 60,
                gradientColors = listOf(Color(0xFF284F2A), Color(0xFF0F1B10))
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "يوم هادئ" else "Quiet day",
                subtitle = if (s.isArabic) "24 ساعة" else "1 day",
                durationMinutes = 24 * 60,
                gradientColors = listOf(Color(0xFF224B4A), Color(0xFF0E1A1A))
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "راحة من السوشيال" else "Digital sabbath",
                subtitle = if (s.isArabic) "12 ساعة" else "12 hours",
                durationMinutes = 12 * 60,
                gradientColors = listOf(Color(0xFF2A3E63), Color(0xFF101622))
            )
        )
    }

    val currentSession = activeSession
    val isRunning = currentSession != null && currentSession.isActive &&
        currentSession.endTimeMillis > System.currentTimeMillis()

    var remainingMillis by remember(currentSession) {
        mutableLongStateOf(
            if (isRunning) (currentSession!!.endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            else durationMinutes * 60_000L
        )
    }

    LaunchedEffect(isRunning, currentSession?.endTimeMillis, durationMinutes) {
        if (isRunning) {
            while (true) {
                val left = (currentSession!!.endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                remainingMillis = left
                if (left == 0L) break
                delay(1000L)
            }
        } else {
            remainingMillis = durationMinutes * 60_000L
        }
    }

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = s.timerTitle,
                color = OpalColors.TextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            // Retro Digital LCD Clock Bezel (Exact Opal Timer aesthetic)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF14181A),
                    border = BorderStroke(5.dp, Color(0xFF232627)),
                    shadowElevation = 14.dp,
                    modifier = Modifier.width(256.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF6B8594), Color(0xFF536C79))
                                )
                            )
                            .padding(vertical = 22.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val totalSec = (remainingMillis / 1000L).coerceAtLeast(0L)
                        val hrs = totalSec / 3600L
                        val mins = (totalSec % 3600L) / 60L
                        val secs = totalSec % 60L
                        val clockText = if (hrs > 0) {
                            String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
                        } else {
                            String.format(Locale.US, "%02d:%02d", mins, secs)
                        }
                        Text(
                            text = clockText,
                            color = Color(0xFF0E1315),
                            fontSize = if (hrs > 0) 36.sp else 46.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp
                        )
                    }
                }
            }

            if (isRunning && currentSession != null) {
                OpalCard(
                    borderColor = if (currentSession.difficulty == DifficultyLevel.DEEP_FOCUS) {
                        OpalColors.Crimson.copy(alpha = 0.6f)
                    } else {
                        OpalColors.MintSage.copy(alpha = 0.5f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(currentSession.name, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        PillBadge(
                            text = currentSession.difficulty.name.replace('_', ' '),
                            color = if (currentSession.difficulty == DifficultyLevel.DEEP_FOCUS) OpalColors.Crimson else OpalColors.MintSage
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (currentSession.difficulty == DifficultyLevel.DEEP_FOCUS) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.deepFocusLockedMsg, color = OpalColors.Crimson, fontSize = 12.sp)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OpalOutlinedCapsuleButton(onClick = { viewModel.takeBreak() }, modifier = Modifier.weight(1f)) {
                                Text(s.takeBreak5m)
                            }
                            TextButton(onClick = { viewModel.endSessionEarly() }, modifier = Modifier.weight(1f)) {
                                Text(s.endSession, color = OpalColors.Crimson)
                            }
                        }
                    }
                }
            } else {
                // -  [ 30m ]  + Stepper Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepperCircleButton(
                        icon = Icons.Default.Remove,
                        onClick = { durationMinutes = (durationMinutes - 10).coerceAtLeast(5) }
                    )
                    Spacer(Modifier.width(14.dp))
                    Surface(
                        shape = CircleShape,
                        color = OpalColors.Surface,
                        border = BorderStroke(1.dp, OpalColors.CardBorder),
                        modifier = Modifier.width(156.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val label = if (durationMinutes >= 60 && durationMinutes % 60 == 0) {
                                "${durationMinutes / 60}h"
                            } else {
                                "${durationMinutes}m"
                            }
                            Text(
                                text = label,
                                color = OpalColors.TextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    StepperCircleButton(
                        icon = Icons.Default.Add,
                        onClick = { durationMinutes = (durationMinutes + 10).coerceAtMost(360) }
                    )
                }

                // Pure White Pill "▶ Start" CTA Button
                OpalCapsuleButton(
                    onClick = {
                        viewModel.startSession(
                            name = "Focus Timer",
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
                    Text(s.startBtn, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                // "Block apps" configuration pill
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = CircleShape,
                        color = OpalColors.Surface,
                        border = BorderStroke(1.dp, OpalColors.CardBorder),
                        modifier = Modifier.clickable { showBlockConfigDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${s.blockAppsBtn} • ${selectedPackages.size} (${difficulty.name.replace('_', ' ')})",
                                color = OpalColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // "For you" Preset Cards Row
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(s.forYouHeader, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    forYouPresets.forEach { preset ->
                        PresetArtCard(
                            preset = preset,
                            startLabel = s.startBtn,
                            onStart = {
                                if (selectedPackages.isNotEmpty()) {
                                    viewModel.startSession(
                                        name = preset.title,
                                        durationMinutes = preset.durationMinutes,
                                        blockMode = blockMode,
                                        packages = selectedPackages,
                                        difficulty = difficulty
                                    )
                                } else {
                                    showAppPicker = true
                                }
                            }
                        )
                    }
                }
            }

            // "Digital detox" Preset Cards Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.digitalDetoxHeader, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(s.digitalDetoxSub, color = OpalColors.TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    detoxPresets.forEach { preset ->
                        PresetArtCard(
                            preset = preset,
                            startLabel = preset.subtitle,
                            onStart = {
                                if (selectedPackages.isNotEmpty()) {
                                    viewModel.startSession(
                                        name = preset.title,
                                        durationMinutes = preset.durationMinutes,
                                        blockMode = blockMode,
                                        packages = selectedPackages,
                                        difficulty = difficulty
                                    )
                                } else {
                                    showAppPicker = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showBlockConfigDialog) {
        AlertDialog(
            onDismissRequest = { showBlockConfigDialog = false },
            containerColor = OpalColors.Surface,
            title = { Text(s.blockAppsBtn, color = OpalColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    OpalOutlinedCapsuleButton(
                        onClick = { showAppPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (blockMode == BlockMode.BLOCK_LIST) s.selectAppsToBlock(selectedPackages.size)
                            else s.selectAppsToAllow(selectedPackages.size)
                        )
                    }
                    DifficultySelector(selected = difficulty, onSelect = { difficulty = it })
                }
            },
            confirmButton = {
                OpalCapsuleButton(
                    onClick = { showBlockConfigDialog = false },
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(s.save, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = s.blockAppsBtn,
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
private fun StepperCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = OpalColors.Surface,
        border = BorderStroke(1.dp, OpalColors.CardBorder),
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PresetArtCard(
    preset: TimerPresetCardData,
    startLabel: String,
    onStart: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, OpalColors.CardBorder),
        modifier = Modifier
            .width(172.dp)
            .height(210.dp)
            .clickable(onClick = onStart)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(preset.gradientColors))
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = preset.title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = preset.subtitle,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(startLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
