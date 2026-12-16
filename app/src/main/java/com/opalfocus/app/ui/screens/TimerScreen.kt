package com.opalfocus.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import com.opalfocus.app.ui.components.OpalBreathingUnblockDialog
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalDurationWheelDialog
import com.opalfocus.app.ui.components.OpalHoldToConfirmButton
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.OpalSafeBottomSheet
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
    val difficulty: DifficultyLevel = DifficultyLevel.NORMAL
)

/**
 * Exact match to Opal's "Timer" tab:
 * - Setup view: 3D Retro LCD clock, snapping duration Wheel, pure white Start / Hold-to-commit,
 *   Block apps config, and "For you" / "Digital detox" artwork cards.
 * - Active session view: full-screen dimmed atmospheric sanctuary with top-left close,
 *   live 3D LCD clock, Mindful Breathing Break option, and Hold-to-leave bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(viewModel: OpalViewModel) {
    val s = LocalStrings.current
    val activeSession by viewModel.activeSession.collectAsState()
    val config by viewModel.protectionConfig.collectAsState()
    val appGroups by viewModel.appGroups.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()

    val defaultDistractingPackages = remember(appGroups, installedApps) {
        val grouped = appGroups.filter { it.id != "group_always_allowed" }.flatMap { it.packages }.toSet()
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
    val defaultAlwaysAllowedPackages = remember(appGroups, installedApps) {
        val allowed = appGroups.firstOrNull { it.id == "group_always_allowed" }?.packages.orEmpty()
        if (allowed.isNotEmpty()) allowed
        else installedApps.asSequence().map { it.packageName }.filter {
            it == "com.whatsapp" || it.contains("dialer") || it.contains("messaging")
        }.toSet()
    }

    var durationMinutes by remember { mutableIntStateOf(30) }
    var blockMode by remember { mutableStateOf(BlockMode.BLOCK_LIST) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.NORMAL) }
    var selectedPackages by remember(defaultDistractingPackages) {
        mutableStateOf(defaultDistractingPackages)
    }
    var allowedOnlyPackages by remember(defaultAlwaysAllowedPackages) {
        mutableStateOf(defaultAlwaysAllowedPackages)
    }
    var showBlockConfigDialog by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showDurationSheet by remember { mutableStateOf(false) }
    var showLeaveEarlySheet by remember { mutableStateOf(false) }
    var showBreathingBreakDialog by remember { mutableStateOf(false) }
    var selectedPresetForSheet by remember { mutableStateOf<TimerPresetCardData?>(null) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun guardTimerMutation(action: () -> Unit) {
        if (!config.pinCode.isNullOrBlank()) {
            pendingPinAction = action
        } else {
            action()
        }
    }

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
    var breakRemainingMillis by remember(currentSession) {
        mutableLongStateOf(
            if (isRunning) ((currentSession!!.breakEndMillis - System.currentTimeMillis()).coerceAtLeast(0L))
            else 0L
        )
    }

    LaunchedEffect(isRunning, currentSession?.endTimeMillis, currentSession?.breakEndMillis, durationMinutes) {
        if (isRunning) {
            while (true) {
                val now = System.currentTimeMillis()
                val left = (currentSession!!.endTimeMillis - now).coerceAtLeast(0L)
                remainingMillis = left
                breakRemainingMillis = (currentSession.breakEndMillis - now).coerceAtLeast(0L)
                if (left == 0L) break
                delay(1000L)
            }
        } else {
            remainingMillis = durationMinutes * 60_000L
            breakRemainingMillis = 0L
        }
    }

    val activePresetArtRes = remember(currentSession?.name, forYouPresets, detoxPresets) {
        (forYouPresets + detoxPresets).firstOrNull { it.title == currentSession?.name }?.imageRes
    }

    OpalAuroraBackground {
        AnimatedContent(
            targetState = isRunning && currentSession != null,
            transitionSpec = { fadeIn(tween(340)) togetherWith fadeOut(tween(240)) },
            label = "timerRunningState"
        ) { runningNow ->
            if (runningNow && currentSession != null) {
                BackHandler(
                    enabled = !showLeaveEarlySheet && !showBreathingBreakDialog && pendingPinAction == null
                ) {
                    showLeaveEarlySheet = true
                }
                // Full-Screen Dimmed Opal Focus Canvas (matches Opal running session screen)
                Box(modifier = Modifier.fillMaxSize()) {
                    if (activePresetArtRes != null) {
                        Image(
                            painter = painterResource(id = activePresetArtRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.24f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xD805070B),
                                        Color(0x98080D12),
                                        Color(0xEE040608)
                                    )
                                )
                            )
                    )

                    // Top-left X button + optional Hard Mode indicator
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x551A1F24),
                            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { showLeaveEarlySheet = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (s.isArabic) "إنهاء مبكر" else "Leave early",
                                    tint = OpalColors.TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (currentSession.difficulty == DifficultyLevel.DEEP_FOCUS) {
                            PillBadge(
                                text = if (s.isArabic) "الوضع الصارم" else "Hard mode",
                                color = OpalColors.Crimson
                            )
                        }
                    }

                    // Centered 3D LCD Clock Bezel + Session Status Pill
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        OpalRetroLcdClockBezel(remainingMillis = remainingMillis, isRunningGlow = true)

                        val targetCount = currentSession.targetPackages.size
                        Surface(
                            shape = CircleShape,
                            color = Color(0x5512161B),
                            border = BorderStroke(1.dp, Color(0x28FFFFFF))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = OpalColors.MintSage,
                                    modifier = Modifier.size(16.dp)
                                )
                                val detailText = if (currentSession.blockMode == BlockMode.ALLOW_ONLY) {
                                    if (s.isArabic) "${currentSession.name} • $targetCount تطبيقات مسموحة"
                                    else "${currentSession.name} • Allow $targetCount only"
                                } else {
                                    if (s.isArabic) "${currentSession.name} • $targetCount تطبيقات محظورة"
                                    else "${currentSession.name} • $targetCount apps blocked"
                                }
                                Text(
                                    text = detailText,
                                    color = OpalColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        if (breakRemainingMillis > 0L) {
                            val bSec = breakRemainingMillis / 1000L
                            val bMin = bSec / 60L
                            val bRem = bSec % 60L
                            PillBadge(
                                text = if (s.isArabic) {
                                    String.format(Locale.US, "استراحة نشطة %02d:%02d", bMin, bRem)
                                } else {
                                    String.format(Locale.US, "Break active • %02d:%02d", bMin, bRem)
                                },
                                color = OpalColors.Amber
                            )
                        } else if (currentSession.difficulty != DifficultyLevel.DEEP_FOCUS) {
                            OpalOutlinedCapsuleButton(
                                onClick = { showBreathingBreakDialog = true },
                                borderColor = Color(0x38FFFFFF),
                                modifier = Modifier.width(236.dp)
                            ) {
                                Icon(
                                    Icons.Default.SelfImprovement,
                                    contentDescription = null,
                                    tint = OpalColors.MintSage,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(s.takeBreak5m, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = OpalColors.Crimson,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = s.deepFocusLockedMsg,
                                    color = OpalColors.Crimson.copy(alpha = 0.92f),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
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

                    OpalRetroLcdClockBezel(remainingMillis = remainingMillis, isRunningGlow = false)

                    // -  [ 30m ]  + Stepper Row using Opal's progressive duration list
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
                            shadowElevation = 6.dp,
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
                                val idx = durations.indexOfFirst { it >= durationMinutes }.takeIf { it >= 0 } ?: durations.lastIndex
                                durationMinutes = durations[(idx + 1).coerceAtMost(durations.lastIndex)]
                            }
                        )
                    }

                    // Opal "Hold to commit" when Hard mode is selected, or instant white Start pill in Normal mode
                    if (difficulty == DifficultyLevel.DEEP_FOCUS) {
                        OpalHoldToConfirmButton(
                            idleText = if (s.isArabic) "اضغط مطولاً للبدء والالتزام" else "Hold to commit",
                            holdingText = if (s.isArabic) "استمر بالضغط..." else "Keep holding...",
                            doneText = if (s.isArabic) "تم" else "Done",
                            accentColor = OpalColors.MintSage,
                            baseColor = Color(0xFF1A221E),
                            textColor = OpalColors.PrimaryWhite,
                            holdDurationMs = 1300,
                            enabled = true,
                            onConfirmed = {
                                viewModel.startSession(
                                    name = if (s.isArabic) "جلسة تركيز" else "Focus Timer",
                                    durationMinutes = durationMinutes,
                                    blockMode = blockMode,
                                    packages = if (blockMode == BlockMode.ALLOW_ONLY) allowedOnlyPackages else selectedPackages.ifEmpty { defaultDistractingPackages },
                                    difficulty = difficulty
                                )
                            }
                        )
                    } else {
                        OpalCapsuleButton(
                            onClick = {
                                viewModel.startSession(
                                    name = if (s.isArabic) "جلسة تركيز" else "Focus Timer",
                                    durationMinutes = durationMinutes,
                                    blockMode = blockMode,
                                    packages = if (blockMode == BlockMode.ALLOW_ONLY) allowedOnlyPackages else selectedPackages.ifEmpty { defaultDistractingPackages },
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

                    // "Block apps" configuration pill
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = CircleShape,
                            color = OpalColors.Surface,
                            border = BorderStroke(1.dp, OpalColors.CardBorder),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showBlockConfigDialog = true }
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
                                    if (s.isArabic) "${selectedPackages.size} تطبيق" else "${selectedPackages.size} apps"
                                }
                                Text(
                                    text = "${s.blockAppsBtn} • $countLabel",
                                    color = OpalColors.TextSecondary,
                                    fontSize = 12.sp
                                )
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
                    Text(
                        text = if (blockMode == BlockMode.ALLOW_ONLY) {
                            if (s.isArabic) "يحظر جميع التطبيقات ويسمح فقط بما تحدده بالأسفل." else "Blocks every app on your phone except the essentials you allow below."
                        } else {
                            if (s.isArabic) "يحظر التطبيقات التي تحددها بالأسفل ويترك الباقي متاحاً." else "Blocks only your selected distracting apps and leaves others open."
                        },
                        color = OpalColors.TextMuted,
                        fontSize = 11.sp
                    )
                    OpalOutlinedCapsuleButton(
                        onClick = { showAppPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val activeList = if (blockMode == BlockMode.ALLOW_ONLY) allowedOnlyPackages else selectedPackages
                        Text(
                            if (blockMode == BlockMode.BLOCK_LIST) s.selectAppsToBlock(activeList.size)
                            else s.selectAppsToAllow(activeList.size)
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
            title = if (blockMode == BlockMode.ALLOW_ONLY) s.allowOnlyMode else s.blockAppsBtn,
            installedApps = installedApps,
            appGroups = appGroups,
            initialSelected = if (blockMode == BlockMode.ALLOW_ONLY) allowedOnlyPackages else selectedPackages,
            onDismiss = { showAppPicker = false },
            onConfirm = {
                if (blockMode == BlockMode.ALLOW_ONLY) {
                    allowedOnlyPackages = it
                } else {
                    selectedPackages = it
                }
                showAppPicker = false
            }
        )
    }

    if (showDurationSheet) {
        OpalDurationWheelDialog(
            title = if (s.isArabic) "لهذه المدة" else "For this long",
            durationsMinutes = RuleEvaluator.SESSION_DURATIONS_MINUTES,
            selectedMinutes = durationMinutes,
            isArabic = s.isArabic,
            confirmLabel = s.save,
            cancelLabel = s.cancel,
            onDismiss = { showDurationSheet = false },
            onConfirm = { picked ->
                durationMinutes = picked
                showDurationSheet = false
            }
        )
    }

    val activePreset = selectedPresetForSheet
    if (activePreset != null) {
        OpalSafeBottomSheet(
            onBackPressed = { selectedPresetForSheet = null }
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

                val targetPkgs = if (blockMode == BlockMode.ALLOW_ONLY) allowedOnlyPackages else selectedPackages.ifEmpty { defaultDistractingPackages }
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

                // Clear Hard Mode switch matching Opal screenshot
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
                            Text(
                                text = if (s.isArabic) "الوضع الصارم" else "Hard mode",
                                color = OpalColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (s.isArabic) "لا يمكن فك الحظر حتى ينتهي المؤقت" else "No unblocks allowed until session ends",
                                color = OpalColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = difficulty == DifficultyLevel.DEEP_FOCUS,
                            onCheckedChange = { checked ->
                                difficulty = if (checked) DifficultyLevel.DEEP_FOCUS else DifficultyLevel.NORMAL
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = OpalColors.Crimson
                            )
                        )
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
                            packages = if (blockMode == BlockMode.ALLOW_ONLY) allowedOnlyPackages else selectedPackages.ifEmpty { defaultDistractingPackages },
                            difficulty = difficulty
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showLeaveEarlySheet && currentSession != null) {
        OpalSafeBottomSheet(
            onBackPressed = { showLeaveEarlySheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF191D26), Color(0xFF111317)))
                    )
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF202530)),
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
                    OpalOutlinedCapsuleButton(
                        onClick = {
                            showLeaveEarlySheet = false
                            guardTimerMutation { showBreathingBreakDialog = true }
                        },
                        borderColor = OpalColors.MintSage.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.SelfImprovement,
                            contentDescription = null,
                            tint = OpalColors.MintSage,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(s.takeBreak5m, color = OpalColors.MintSage, fontWeight = FontWeight.SemiBold)
                    }

                    OpalHoldToConfirmButton(
                        idleText = if (s.isArabic) "اضغط مطولاً للمغادرة" else "Hold to leave",
                        holdingText = if (s.isArabic) "استمر بالضغط..." else "Keep holding...",
                        doneText = if (s.isArabic) "تم" else "Done",
                        accentColor = OpalColors.Crimson,
                        baseColor = Color(0xFF232936),
                        textColor = Color.White,
                        holdDurationMs = 1500,
                        onConfirmed = {
                            showLeaveEarlySheet = false
                            guardTimerMutation { viewModel.endSessionEarly() }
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

    if (showBreathingBreakDialog && currentSession != null) {
        OpalBreathingUnblockDialog(
            ruleName = currentSession.name,
            isArabic = s.isArabic,
            onDismiss = { showBreathingBreakDialog = false },
            onConfirmMinutes = { mins ->
                showBreathingBreakDialog = false
                viewModel.repo.takeBreak(mins)
            }
        )
    }

    pendingPinAction?.let { action ->
        com.opalfocus.app.ui.components.PinVerifyDialog(
            title = if (s.isArabic) "تأكيد رمز PIN" else "Verify PIN",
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
private fun OpalRetroLcdClockBezel(
    remainingMillis: Long,
    isRunningGlow: Boolean
) {
    val glowPulse by rememberInfiniteTransition(label = "lcdGlow").animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "lcdGlowAlpha"
    )
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 310.dp)
                .height(148.dp)
        ) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(if (isRunningGlow) 0x3370B8FF else 0x226B8594).copy(alpha = 0.25f * glowPulse),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.width * 0.52f
                )
            )
        }
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0E1214),
            border = BorderStroke(
                4.dp,
                Brush.verticalGradient(listOf(Color(0xFF3B4044), Color(0xFF171A1C)))
            ),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 286.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(4.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF728D9C), Color(0xFF5D7886), Color(0xFF4C6572))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0x22000000))),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(vertical = 22.dp, horizontal = 18.dp),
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
                    color = Color(0xFF0D1316),
                    fontSize = when {
                        hrs >= 100 -> 28.sp
                        hrs > 0 -> 35.sp
                        else -> 46.sp
                    },
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = if (hrs >= 100) 1.sp else 2.sp,
                    maxLines = 1,
                    softWrap = false
                )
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
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 10.dp,
        border = BorderStroke(
            1.dp,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f)))
        ),
        modifier = Modifier
            .width(216.dp)
            .height(276.dp)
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
                                Color.Black.copy(alpha = 0.04f),
                                Color.Black.copy(alpha = 0.28f),
                                Color.Black.copy(alpha = 0.86f)
                            )
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = preset.title,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = preset.subtitle,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(startLabel, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
