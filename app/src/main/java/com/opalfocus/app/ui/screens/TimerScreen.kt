package com.opalfocus.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.R
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.DifficultySelector
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.components.OpalHoldToConfirmButton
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
    @DrawableRes val imageRes: Int,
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
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(viewModel: OpalViewModel) {
    val s = LocalStrings.current
    val activeSession by viewModel.activeSession.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()

    val defaultDistractingPackages = remember(appGroups, installedApps) {
        val grouped = appGroups.flatMap { it.packages }.toSet()
        if (grouped.isNotEmpty()) {
            grouped
        } else {
            installedApps
                .asSequence()
                .map { it.packageName }
                .filterNot { pkg ->
                    pkg.startsWith("com.android.") ||
                        pkg.startsWith("com.google.android.gms") ||
                        pkg.startsWith("com.miui.") ||
                        pkg == "android"
                }
                .take(8)
                .toSet()
        }
    }

    var durationMinutes by remember { mutableIntStateOf(30) }
    var blockMode by remember { mutableStateOf(BlockMode.BLOCK_LIST) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.DEEP_FOCUS) }
    var selectedPackages by remember(defaultDistractingPackages) {
        mutableStateOf(defaultDistractingPackages)
    }
    var showBlockConfigDialog by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showDurationSheet by remember { mutableStateOf(false) }
    var showLeaveEarlySheet by remember { mutableStateOf(false) }
    var selectedPresetForSheet by remember { mutableStateOf<TimerPresetCardData?>(null) }

    val forYouPresets = remember(s.isArabic) {
        listOf(
            TimerPresetCardData(
                title = if (s.isArabic) "مذاكرة عميقة" else "Deep study",
                subtitle = "1h 30m",
                durationMinutes = 90,
                imageRes = R.drawable.art_deep_study
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "المواصلات" else "Commute",
                subtitle = "30m",
                durationMinutes = 30,
                imageRes = R.drawable.art_commute
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "تمرين رياضي" else "Workout",
                subtitle = "1h",
                durationMinutes = 60,
                imageRes = R.drawable.art_workout
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "قراءة" else "Reading",
                subtitle = "30m",
                durationMinutes = 30,
                imageRes = R.drawable.art_reading
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "هدوء نهاية الأسبوع" else "Weekend zen",
                subtitle = "1h",
                durationMinutes = 60,
                imageRes = R.drawable.art_weekend_zen
            )
        )
    }

    val detoxPresets = remember(s.isArabic) {
        listOf(
            TimerPresetCardData(
                title = if (s.isArabic) "فصل طويل" else "Touch grass",
                subtitle = if (s.isArabic) "8 ساعات" else "8 hours",
                durationMinutes = 8 * 60,
                imageRes = R.drawable.art_touch_grass
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "يوم هادئ" else "Quiet day",
                subtitle = if (s.isArabic) "يوم واحد" else "1 day",
                durationMinutes = 24 * 60,
                imageRes = R.drawable.art_quiet_day
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "راحة من السوشيال" else "Digital sabbath",
                subtitle = if (s.isArabic) "يومان" else "2 days",
                durationMinutes = 2 * 24 * 60,
                imageRes = R.drawable.art_digital_sabbath
            ),
            TimerPresetCardData(
                title = if (s.isArabic) "خلوة التركيز" else "The retreat",
                subtitle = if (s.isArabic) "5 أيام" else "5 days",
                durationMinutes = 5 * 24 * 60,
                imageRes = R.drawable.art_weekend_zen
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF242726),
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { showLeaveEarlySheet = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, contentDescription = "Leave early", tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(currentSession.name, color = OpalColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                        PillBadge(
                            text = if (currentSession.difficulty == DifficultyLevel.DEEP_FOCUS) {
                                if (s.isArabic) "صارم" else "Hard mode"
                            } else {
                                currentSession.difficulty.name.replace('_', ' ')
                            },
                            color = if (currentSession.difficulty == DifficultyLevel.DEEP_FOCUS) OpalColors.Crimson else OpalColors.MintSage
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val targetCount = currentSession.targetPackages.size
                    Text(
                        text = if (currentSession.blockMode == BlockMode.ALLOW_ONLY) {
                            if (s.isArabic) "وضع السماح فقط: $targetCount تطبيقات مسموحة" else "Allow only: $targetCount apps allowed"
                        } else {
                            if (s.isArabic) "$targetCount تطبيقات محظورة أثناء الجلسة" else "$targetCount apps blocked while you focus"
                        },
                        color = OpalColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    if (currentSession.difficulty == DifficultyLevel.DEEP_FOCUS) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = OpalColors.Crimson, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.deepFocusLockedMsg, color = OpalColors.Crimson, fontSize = 12.sp)
                        }
                    } else {
                        OpalOutlinedCapsuleButton(onClick = { viewModel.takeBreak() }, modifier = Modifier.fillMaxWidth()) {
                            Text(s.takeBreak5m)
                        }
                    }
                }
            } else {
                // -  [ 30m ]  + Stepper Row using Opal's progressive duration list (5m steps -> 15m -> hrs -> 14d)
                val durations = RuleEvaluator.SESSION_DURATIONS_MINUTES
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepperCircleButton(
                        icon = Icons.Default.Remove,
                        onClick = {
                            val idx = durations.indexOfFirst { it >= durationMinutes }.takeIf { it >= 0 } ?: 0
                            durationMinutes = durations[(idx - 1).coerceAtLeast(0)]
                        }
                    )
                    Spacer(Modifier.width(14.dp))
                    Surface(
                        shape = CircleShape,
                        color = OpalColors.Surface,
                        border = BorderStroke(1.dp, OpalColors.CardBorder),
                        modifier = Modifier
                            .width(156.dp)
                            .clip(CircleShape)
                            .clickable { showDurationSheet = true }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = RuleEvaluator.formatDurationLabel(durationMinutes, s.isArabic),
                                color = OpalColors.TextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    StepperCircleButton(
                        icon = Icons.Default.Add,
                        onClick = {
                            val idx = durations.indexOfFirst { it >= durationMinutes }.takeIf { it >= 0 } ?: (durations.lastIndex)
                            durationMinutes = durations[(idx + 1).coerceAtMost(durations.lastIndex)]
                        }
                    )
                }

                // Opal "Hold to commit" when Hard mode is selected, or instant Start in Normal mode
                if (difficulty == DifficultyLevel.DEEP_FOCUS) {
                    OpalHoldToConfirmButton(
                        idleText = if (s.isArabic) "اضغط مطولاً للبدء والالتزام" else "Hold to commit",
                        holdingText = if (s.isArabic) "استمر بالضغط..." else "Keep holding...",
                        accentColor = OpalColors.MintSage,
                        baseColor = Color(0xFF1A221E),
                        textColor = OpalColors.PrimaryWhite,
                        holdDurationMs = 1300,
                        enabled = true,
                        onConfirmed = {
                            viewModel.startSession(
                                name = "Focus Timer",
                                durationMinutes = durationMinutes,
                                blockMode = blockMode,
                                packages = selectedPackages.ifEmpty { defaultDistractingPackages },
                                difficulty = difficulty
                            )
                        }
                    )
                } else {
                    OpalCapsuleButton(
                        onClick = {
                            viewModel.startSession(
                                name = "Focus Timer",
                                durationMinutes = durationMinutes,
                                blockMode = blockMode,
                                packages = selectedPackages.ifEmpty { defaultDistractingPackages },
                                difficulty = difficulty
                            )
                        },
                        enabled = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(s.startBtn, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // "Block apps" configuration pill (matches Opal's "Block apps No" or count)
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
                            val countLabel = if (selectedPackages.isEmpty()) {
                                if (s.isArabic) "لا يوجد" else "No"
                            } else {
                                "${selectedPackages.size} apps"
                            }
                            Text(
                                text = "${s.blockAppsBtn} • $countLabel",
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
                                durationMinutes = preset.durationMinutes
                                selectedPresetForSheet = preset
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
                                durationMinutes = preset.durationMinutes
                                selectedPresetForSheet = preset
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

    if (showDurationSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDurationSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF121413)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (s.isArabic) "لهذه المدة" else "For this long",
                    color = OpalColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RuleEvaluator.SESSION_DURATIONS_MINUTES.forEach { mins ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = {
                                durationMinutes = mins
                                showDurationSheet = false
                            },
                            label = {
                                Text(RuleEvaluator.formatDurationLabel(mins, s.isArabic), fontSize = 13.sp)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OpalColors.MintPillBg,
                                selectedLabelColor = OpalColors.MintSage
                            )
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    val activePreset = selectedPresetForSheet
    if (activePreset != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedPresetForSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF121413)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = activePreset.imageRes),
                        contentDescription = activePreset.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activePreset.title, color = OpalColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = RuleEvaluator.formatDurationLabel(activePreset.durationMinutes, s.isArabic),
                            color = OpalColors.MintSage,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF232624),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable { selectedPresetForSheet = null }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, contentDescription = s.cancel, tint = OpalColors.TextPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Opal "Block Apps" vs "Allow Only" selector (Pro unlocked free)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = blockMode == BlockMode.BLOCK_LIST,
                        onClick = { blockMode = BlockMode.BLOCK_LIST },
                        label = { Text(s.blockSelectedMode, fontSize = 13.sp) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OpalColors.MintPillBg,
                            selectedLabelColor = OpalColors.MintSage
                        )
                    )
                    FilterChip(
                        selected = blockMode == BlockMode.ALLOW_ONLY,
                        onClick = { blockMode = BlockMode.ALLOW_ONLY },
                        label = { Text(s.allowOnlyMode, fontSize = 13.sp) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OpalColors.MintPillBg,
                            selectedLabelColor = OpalColors.MintSage
                        )
                    )
                }

                val targetPkgs = selectedPackages.ifEmpty { defaultDistractingPackages }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OpalColors.SurfaceElevated,
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showAppPicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (blockMode == BlockMode.BLOCK_LIST) {
                                    if (s.isArabic) "التطبيقات المحظورة" else "Blocked apps"
                                } else {
                                    if (s.isArabic) "التطبيقات المسموح بها فقط" else "Essentials allowed only"
                                },
                                color = OpalColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (blockMode == BlockMode.ALLOW_ONLY) {
                                    if (s.isArabic) "حظر كل شيء ما عدا ${targetPkgs.size} تطبيقات" else "Block everything except ${targetPkgs.size} apps"
                                } else {
                                    if (s.isArabic) "${targetPkgs.size} تطبيقات محددة للحظر" else "${targetPkgs.size} distracting apps selected"
                                },
                                color = OpalColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(Icons.Default.Shield, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(18.dp))
                    }
                }

                OpalHoldToConfirmButton(
                    idleText = if (s.isArabic) "اضغط مطولاً للبدء" else "Hold to start",
                    holdingText = if (s.isArabic) "استمر بالضغط..." else "Keep holding...",
                    doneText = if (s.isArabic) "تم" else "Done",
                    accentColor = OpalColors.MintSage,
                    baseColor = Color(0xFF1A221E),
                    textColor = OpalColors.PrimaryWhite,
                    holdDurationMs = 1300,
                    onConfirmed = {
                        selectedPresetForSheet = null
                        viewModel.startSession(
                            name = activePreset.title,
                            durationMinutes = activePreset.durationMinutes,
                            blockMode = blockMode,
                            packages = selectedPackages.ifEmpty { defaultDistractingPackages },
                            difficulty = difficulty
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showLeaveEarlySheet && currentSession != null) {
        ModalBottomSheet(
            onDismissRequest = { showLeaveEarlySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF141012)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF2B1319), Color(0xFF131112)))
                    )
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF28191E)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = OpalColors.Crimson,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = if (s.isArabic) "مغادرة الجلسة مبكراً؟" else "Leave early?",
                    color = OpalColors.TextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (currentSession.difficulty == DifficultyLevel.DEEP_FOCUS) {
                        s.deepFocusLockedMsg
                    } else if (s.isArabic) {
                        "لا تستسلم، هناك سبب دفعك لبدء هذه الجلسة."
                    } else {
                        "Don't give up, there's a reason you started this."
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                if (currentSession.difficulty != DifficultyLevel.DEEP_FOCUS) {
                    OpalHoldToConfirmButton(
                        idleText = if (s.isArabic) "اضغط مطولاً للمغادرة" else "Hold to leave",
                        holdingText = if (s.isArabic) "استمر بالضغط..." else "Keep holding...",
                        accentColor = OpalColors.Crimson,
                        baseColor = Color(0xFF7B2B3D),
                        textColor = Color.White,
                        holdDurationMs = 1500,
                        onConfirmed = {
                            showLeaveEarlySheet = false
                            viewModel.endSessionEarly()
                        }
                    )
                }
                TextButton(
                    onClick = { showLeaveEarlySheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (s.isArabic) "تراجع" else "Never mind",
                        color = OpalColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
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
            .height(216.dp)
            .clickable(onClick = onStart)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = preset.imageRes),
                contentDescription = preset.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.08f),
                                Color.Black.copy(alpha = 0.35f),
                                Color.Black.copy(alpha = 0.88f)
                            )
                        )
                    )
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
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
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
}
