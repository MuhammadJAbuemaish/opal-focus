package com.opalfocus.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.service.PermissionHelper
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.AppPickerDialog
import com.opalfocus.app.ui.components.InstalledAppIcon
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
    val topUsedApps by viewModel.topUsedApps.collectAsState()
    val savedUserName by viewModel.userName.collectAsState()

    var step by remember { mutableIntStateOf(0) } // 0: Reveal Story, 1: Profile+Habit+Years, 2: Permissions, 3: Biggest Distractions
    var storyStage by remember { mutableIntStateOf(0) } // 0..4 tap-to-reveal
    var userNameInput by remember(savedUserName) { mutableStateOf(savedUserName) }
    var selectedGoal by remember { mutableStateOf("Focus better") }
    var habitHours by remember { mutableIntStateOf(5) }
    var selectedScreenGuess by remember { mutableStateOf("I don't know") }
    var reviewing by remember { mutableStateOf(false) }

    var selectedPackages by remember(appGroups, topUsedApps) {
        mutableStateOf(
            if (topUsedApps.isNotEmpty()) {
                topUsedApps.take(4).map { it.packageName }.toSet()
            } else {
                appGroups.firstOrNull()?.packages ?: emptySet()
            }
        )
    }
    var showAppPicker by remember { mutableStateOf(false) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    val protectionConfig by viewModel.protectionConfig.collectAsState()

    // Refresh permissions + UsageStats automatically whenever user returns to Permissions/Distractions steps
    LaunchedEffect(step) {
        viewModel.refreshPermissionsAndUsage()
    }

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
                    color = OpalColors.MintSage,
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
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when (step) {
                    0 -> {
                        val storyHeadlines = if (s.isArabic) {
                            listOf(
                                "التركيز الحقيقي لا يُظهر صفاءه\nإلا لمن يتمهل لينظر.",
                                "انظر عن قرب.",
                                "أقرب...",
                                "تركيزك أيضاً مثل هذا الجوهر.",
                                "تُعتِمه الضوضاء والتطبيقات\nوكل ما يشتت انتباهك."
                            )
                        } else {
                            listOf(
                                "Clarity only reveals its\nflow to those who slow\ndown enough to look.",
                                "Look closer.",
                                "Closer...",
                                "Your focus is like this\ntoo.",
                                "Dimmed by noise, apps,\nand everything else\npulling at you."
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (storyStage < storyHeadlines.lastIndex) {
                                        storyStage++
                                    } else {
                                        step = 1
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AnimatedContent(
                                    targetState = storyStage,
                                    transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(220)) },
                                    label = "storyHeadline"
                                ) { idx ->
                                    Text(
                                        text = storyHeadlines[idx],
                                        color = OpalColors.TextPrimary,
                                        fontSize = 25.sp,
                                        lineHeight = 33.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Spacer(Modifier.height(28.dp))
                                if (storyStage < 3) {
                                    // Unrevealed dark mineral stone cracking open on tap
                                    val gemScale by animateFloatAsState(
                                        targetValue = 1f + storyStage * 0.08f,
                                        animationSpec = tween(420),
                                        label = "stoneRevealScale"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(170.dp)
                                            .scale(gemScale),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (storyStage >= 1) {
                                            OpalGemVisual(size = (70 + storyStage * 25).dp)
                                        }
                                        CrackedMineralShell(crackProgress = storyStage / 3f)
                                    }
                                } else {
                                    OpalGemVisual(size = 152.dp)
                                }
                                Spacer(Modifier.height(26.dp))
                                Text(
                                    text = if (s.isArabic) "اضغط للمتابعة" else "TAP TO CONTINUE",
                                    color = OpalColors.TextMuted,
                                    fontSize = 12.sp,
                                    letterSpacing = 2.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    1 -> {
                        val goalOptions = if (s.isArabic) {
                            listOf("تركيز أفضل", "نوم أعمق", "حضور ذهني", "صحة نفسية", "أخرى")
                        } else {
                            listOf("Focus better", "Sleep better", "Be more present", "Improve mental health", "Other")
                        }
                        val timeGuesses = listOf(
                            "< 1 hour" to 1,
                            "1–3 hours" to 2,
                            "3–4 hours" to 4,
                            "4–5 hours" to 5,
                            "5–7 hours" to 6,
                            "7+ hours" to 8,
                            "I don't know" to 5
                        )
                        val animatedYears by animateIntAsState(
                            targetValue = ((habitHours * 0.55f * 50f) / 24f).roundToInt().coerceAtLeast(1),
                            animationSpec = tween(durationMillis = 550),
                            label = "yearsReclaimedTicker"
                        )
                        val reviewProgress = remember { Animatable(0f) }
                        LaunchedEffect(reviewing) {
                            if (reviewing) {
                                reviewProgress.snapTo(0f)
                                reviewProgress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
                                delay(200)
                                reviewing = false
                                step = 2
                            }
                        }

                        OpalGemVisual(size = 74.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (s.isArabic) "ما اسمك؟ (اختياري)" else "What's your name? (optional)",
                            color = OpalColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = userNameInput,
                            onValueChange = { if (it.length <= 40) userNameInput = it },
                            placeholder = {
                                Text(
                                    text = if (s.isArabic) "اكتب اسمك لعرضه في ملف الإنجازات" else "Your name for your Focus Profile",
                                    color = OpalColors.TextMuted,
                                    fontSize = 13.sp
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = OpalColors.TextPrimary,
                                unfocusedTextColor = OpalColors.TextPrimary,
                                focusedBorderColor = OpalColors.MintSage,
                                unfocusedBorderColor = OpalColors.CardBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = if (s.isArabic) "ما الأكثر أهمية بالنسبة لك؟" else "What matters most to you?",
                            color = OpalColors.TextPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            goalOptions.forEach { goal ->
                                val selected = selectedGoal == goal
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedGoal = goal },
                                    label = { Text(goal, fontSize = 13.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = OpalColors.MintPillBg,
                                        selectedLabelColor = OpalColors.MintSage
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = if (s.isArabic) "ما متوسط استخدامك اليومي للهاتف؟" else "What's your average screen time per day? Best guess is okay.",
                            color = OpalColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            timeGuesses.forEach { (label, hrs) ->
                                val selected = selectedScreenGuess == label
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedScreenGuess = label
                                        habitHours = hrs
                                    },
                                    label = {
                                        Text(
                                            text = if (label == "I don't know" && s.isArabic) "لا أعلم" else label,
                                            fontSize = 13.sp
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = OpalColors.PrimaryWhite,
                                        selectedLabelColor = Color.Black
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        OpalCard {
                            val isUnknownGuess = selectedScreenGuess == "I don't know"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (s.isArabic) "الوقت الممكن استرجاعه:" else "Estimated years reclaimed:",
                                    color = OpalColors.TextSecondary,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = when {
                                        isUnknownGuess && s.isArabic -> "تُحسب بعد تفعيل وقت الشاشة"
                                        isUnknownGuess -> "Calculated after Screen Time"
                                        s.isArabic -> "$animatedYears سنوات"
                                        else -> "$animatedYears years"
                                    },
                                    color = if (isUnknownGuess) OpalColors.TextPrimary else OpalColors.MintSage,
                                    fontSize = if (isUnknownGuess) 13.sp else 20.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            if (reviewing) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (s.isArabic) "جاري تحليل إجاباتك..." else "Reviewing your responses...",
                                    color = OpalColors.TextPrimary,
                                    fontSize = 13.sp
                                )
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(OpalColors.SurfaceElevated)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(reviewProgress.value)
                                            .height(5.dp)
                                            .background(Brush.horizontalGradient(listOf(OpalColors.MintSage, OpalColors.CyanEmerald)))
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        OpalGemVisual(size = 76.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (s.isArabic) {
                                "لتغيير عاداتك وتحليل وقتك، أحتاج لتفعيل الصلاحيات:"
                            } else {
                                "But to change your habits, I'm going to need your permission."
                            },
                            color = OpalColors.TextPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))

                        // Opal's 2 Primary Onboarding Switches: Display over other apps + Screen time
                        OpalCard {
                            OpalPermToggleCard(
                                icon = Icons.Default.Layers,
                                title = if (s.isArabic) "الظهور فوق التطبيقات" else "Display over other apps",
                                subtitle = if (s.isArabic) "ليساعدك Focus Flow على التوقف بلطف قبل فتح التطبيقات المشتتة." else "So Focus Flow can gently help you pause before opening distracting apps.",
                                granted = permissions.overlayGranted,
                                onToggle = { PermissionHelper.openOverlaySettings(context) }
                            )
                            Spacer(Modifier.height(10.dp))
                            OpalPermToggleCard(
                                icon = Icons.Default.HourglassTop,
                                title = if (s.isArabic) "وقت الشاشة (Usage Access)" else "Screen time",
                                subtitle = if (s.isArabic) "يتيح لـ Focus Flow عرض أكثر التطبيقات تشتيتاً ووقت الشاشة اليومي." else "Lets Focus Flow show your biggest distractions, daily screen time, and progress.",
                                granted = permissions.usageStatsGranted,
                                onToggle = { PermissionHelper.openUsageAccessSettings(context) }
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        OpalCard {
                            OnboardPermRow(s.permAccessibilityTitle, permissions.accessibilityEnabled) {
                                if (!protectionConfig.accessibilityConsentAccepted) {
                                    showAccessibilityDisclosure = true
                                } else {
                                    PermissionHelper.openAccessibilitySettings(context)
                                }
                            }
                            OnboardPermRow(s.permDeviceAdminTitle, permissions.deviceAdminActive) {
                                deviceAdminLauncher.launch(PermissionHelper.createDeviceAdminIntent(context))
                            }
                            OnboardPermRow(s.permBatteryTitle, permissions.batteryOptimizationIgnored) {
                                PermissionHelper.requestIgnoreBatteryOptimizations(context)
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = if (s.isArabic) {
                                "تبدو هذه التطبيقات أكثر ما يشتت تركيزك"
                            } else {
                                "These apps seem to be your biggest distractions"
                            },
                            color = OpalColors.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (s.isArabic) {
                                "تم استخراجها تلقائياً من استخدامك الفعلي — يمكنك إزالة أي تطبيق."
                            } else {
                                "Detected from your live screen time. Tap × to remove or add more apps."
                            },
                            color = OpalColors.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))

                        OpalCard {
                            val topMap = topUsedApps.associateBy { it.packageName }
                            if (selectedPackages.isEmpty()) {
                                Text(
                                    text = if (s.isArabic) "لم تختر أي تطبيقات بعد" else "No distracting apps selected yet",
                                    color = OpalColors.TextMuted,
                                    fontSize = 13.sp
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    selectedPackages.take(8).forEach { pkg ->
                                        val usage = topMap[pkg]
                                        val appLabel = usage?.appName ?: viewModel.repo.usageHelper.getAppLabel(pkg)
                                        val usageText = when {
                                            usage != null && usage.totalMinutes >= 1 -> if (s.isArabic) "${usage.totalMinutes}د اليوم" else "${usage.totalMinutes}m today"
                                            usage != null -> if (s.isArabic) "أقل من دقيقة اليوم" else "Less than 1m today"
                                            else -> if (s.isArabic) "جاهز للحظر" else "Ready to block"
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            InstalledAppIcon(
                                                packageName = pkg,
                                                fallbackLabel = appLabel,
                                                size = 38.dp,
                                                cornerRadius = 19.dp
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(appLabel, color = OpalColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                                Text(usageText, color = OpalColors.TextSecondary, fontSize = 12.sp)
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFF232524),
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .clickable { selectedPackages = selectedPackages - pkg }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextSecondary, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            OpalOutlinedCapsuleButton(
                                onClick = { showAppPicker = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (s.isArabic) "اختيار أو إضافة تطبيقات (${selectedPackages.size})"
                                    else "Add or edit apps (${selectedPackages.size} selected)"
                                )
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
                            .weight(0.38f)
                            .height(52.dp)
                    ) {
                        Text(s.back)
                    }
                } else {
                    TextButton(
                        onClick = { viewModel.completeOnboarding(null) },
                        modifier = Modifier.weight(0.38f)
                    ) {
                        Text(s.skipForNow, color = OpalColors.TextMuted)
                    }
                }

                OpalCapsuleButton(
                    onClick = {
                        when (step) {
                            0 -> step = 1
                            1 -> reviewing = true
                            2 -> {
                                viewModel.refreshPermissionsAndUsage()
                                step = 3
                            }
                            else -> viewModel.completeOnboarding(selectedPackages, userNameInput)
                        }
                    },
                    modifier = Modifier
                        .weight(0.62f)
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
        if (showAccessibilityDisclosure) {
            com.opalfocus.app.ui.components.AccessibilityDisclosureDialog(
                isArabic = s.isArabic,
                onAccept = {
                    viewModel.updateProtectionConfig(protectionConfig.copy(accessibilityConsentAccepted = true))
                    showAccessibilityDisclosure = false
                    PermissionHelper.openAccessibilitySettings(context)
                },
                onDecline = { showAccessibilityDisclosure = false }
            )
        }
    }
}

@Composable
private fun OpalPermToggleCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1A1C1B),
        border = BorderStroke(1.dp, if (granted) OpalColors.MintSage.copy(alpha = 0.45f) else OpalColors.CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (granted) OpalColors.MintSage else OpalColors.TextSecondary, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = OpalColors.TextSecondary, fontSize = 12.sp)
            }
            Switch(
                checked = granted,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = OpalColors.MintSage
                )
            )
        }
        if (showAccessibilityDisclosure) {
            com.opalfocus.app.ui.components.AccessibilityDisclosureDialog(
                isArabic = s.isArabic,
                onAccept = {
                    viewModel.updateProtectionConfig(protectionConfig.copy(accessibilityConsentAccepted = true))
                    showAccessibilityDisclosure = false
                    PermissionHelper.openAccessibilitySettings(context)
                },
                onDecline = { showAccessibilityDisclosure = false }
            )
        }
    }
}

@Composable
private fun CrackedMineralShell(crackProgress: Float) {
    Canvas(modifier = Modifier.size(160.dp)) {
        val w = size.width
        val h = size.height
        val rock = Path().apply {
            moveTo(w * 0.48f, h * 0.08f)
            lineTo(w * 0.82f, h * 0.30f)
            lineTo(w * 0.85f, h * 0.68f)
            lineTo(w * 0.50f, h * 0.92f)
            lineTo(w * 0.16f, h * 0.70f)
            lineTo(w * 0.18f, h * 0.28f)
            close()
        }
        drawPath(
            path = rock,
            brush = Brush.verticalGradient(listOf(Color(0xFF434745), Color(0xFF1E2120), Color(0xFF0E100F))),
            alpha = (1f - crackProgress * 0.35f).coerceIn(0.45f, 1f)
        )
        drawPath(
            path = rock,
            color = if (crackProgress > 0.2f) OpalColors.CyanEmerald.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.15f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
        if (crackProgress > 0.1f) {
            drawLine(
                color = OpalColors.MintSage.copy(alpha = (0.4f + crackProgress * 0.5f).coerceIn(0f, 1f)),
                start = Offset(w * 0.52f, h * 0.15f),
                end = Offset(w * 0.44f, h * 0.56f),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = OpalColors.CyanEmerald.copy(alpha = crackProgress.coerceIn(0f, 1f)),
                start = Offset(w * 0.44f, h * 0.56f),
                end = Offset(w * 0.72f, h * 0.74f),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        if (showAccessibilityDisclosure) {
            com.opalfocus.app.ui.components.AccessibilityDisclosureDialog(
                isArabic = s.isArabic,
                onAccept = {
                    viewModel.updateProtectionConfig(protectionConfig.copy(accessibilityConsentAccepted = true))
                    showAccessibilityDisclosure = false
                    PermissionHelper.openAccessibilitySettings(context)
                },
                onDecline = { showAccessibilityDisclosure = false }
            )
        }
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
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Add,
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
        if (showAccessibilityDisclosure) {
            com.opalfocus.app.ui.components.AccessibilityDisclosureDialog(
                isArabic = s.isArabic,
                onAccept = {
                    viewModel.updateProtectionConfig(protectionConfig.copy(accessibilityConsentAccepted = true))
                    showAccessibilityDisclosure = false
                    PermissionHelper.openAccessibilitySettings(context)
                },
                onDecline = { showAccessibilityDisclosure = false }
            )
        }
    }
}
