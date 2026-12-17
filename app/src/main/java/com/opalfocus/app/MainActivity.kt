package com.opalfocus.app

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.opalfocus.app.domain.engine.MilestoneEngine
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.screens.HomeScreen
import com.opalfocus.app.ui.screens.MilestonesScreen
import com.opalfocus.app.ui.screens.MyAppsScreen
import com.opalfocus.app.ui.screens.OnboardingScreen
import com.opalfocus.app.ui.screens.OpalAutoMilestoneCelebrationOverlay
import com.opalfocus.app.ui.screens.ProtectionScreen
import com.opalfocus.app.ui.screens.RulesScreen
import com.opalfocus.app.ui.screens.TimerScreen
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import com.opalfocus.app.ui.theme.OpalFocusTheme

class MainActivity : ComponentActivity() {

    private val viewModel by viewModels<OpalViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            val language by viewModel.appLanguage.collectAsState()
            val onboardingDone by viewModel.onboardingCompleted.collectAsState()
            OpalFocusTheme(language = language) {
                OpalRoot(viewModel = viewModel, onboardingDone = onboardingDone)
            }
        }
    }
}

private enum class SubRoute {
    NONE,
    MILESTONES,
    SETTINGS,
    ALL_RULES
}

private data class NavTab(val label: String)

@Composable
private fun OpalRoot(
    viewModel: OpalViewModel,
    onboardingDone: Boolean
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndUsage()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!onboardingDone) {
        OnboardingScreen(viewModel = viewModel)
    } else {
        OpalMainScaffold(viewModel = viewModel)

        val s = LocalStrings.current
        val streak by viewModel.currentStreak.collectAsState()
        val todayStats by viewModel.todayStats.collectAsState()
        val totalFocusMinutes by viewModel.totalFocusMinutes.collectAsState()
        val revealedIds by viewModel.revealedMilestones.collectAsState()
        var sessionDismissedMilestoneIds by remember { mutableStateOf<Set<String>>(emptySet()) }
        var activeAutoMilestoneId by remember { mutableStateOf<String?>(null) }

        val milestoneSnapshot = remember(streak, totalFocusMinutes, todayStats.focusMinutes, revealedIds) {
            MilestoneEngine.evaluate(
                streak = streak,
                cumulativeFocusMinutes = totalFocusMinutes,
                todayFocusMinutes = todayStats.focusMinutes,
                revealedIds = revealedIds
            )
        }
        val orderedStones = remember(milestoneSnapshot) {
            milestoneSnapshot.streakStones + milestoneSnapshot.focusHourStones
        }
        LaunchedEffect(orderedStones, revealedIds, sessionDismissedMilestoneIds, activeAutoMilestoneId) {
            if (activeAutoMilestoneId == null) {
                val nextUnrevealed = orderedStones.firstOrNull { stone ->
                    stone.unlocked &&
                        stone.definition.id !in revealedIds &&
                        stone.definition.id !in sessionDismissedMilestoneIds
                }
                if (nextUnrevealed != null) {
                    activeAutoMilestoneId = nextUnrevealed.definition.id
                }
            }
        }
        val activeIndex = activeAutoMilestoneId?.let { id ->
            orderedStones.indexOfFirst { it.definition.id == id }
        } ?: -1
        if (activeIndex >= 0) {
            val stone = orderedStones[activeIndex]
            val prevUnlocked = orderedStones.take(activeIndex).lastOrNull { it.unlocked }
            val nextLocked = orderedStones.drop(activeIndex + 1).firstOrNull { !it.unlocked }
            OpalAutoMilestoneCelebrationOverlay(
                stone = stone,
                previousUnlockedStone = prevUnlocked,
                nextLockedStone = nextLocked,
                isArabic = s.isArabic,
                onRevealedPersist = { viewModel.revealMilestone(stone.definition.id) },
                onDismiss = {
                    sessionDismissedMilestoneIds = sessionDismissedMilestoneIds + stone.definition.id
                    activeAutoMilestoneId = null
                }
            )
        }
    }
}

@Composable
private fun OpalMainScaffold(viewModel: OpalViewModel) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val activeSession by viewModel.activeSession.collectAsState()
    var currentTab by remember { mutableIntStateOf(0) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }
    var lastBackPressMillis by remember { mutableStateOf(0L) }

    val timerSessionFullscreen = subRoute == SubRoute.NONE &&
        currentTab == 2 &&
        activeSession?.let { it.isActive && it.endTimeMillis > System.currentTimeMillis() } == true

    BackHandler {
        when {
            subRoute == SubRoute.SETTINGS -> subRoute = SubRoute.MILESTONES
            subRoute != SubRoute.NONE -> subRoute = SubRoute.NONE
            currentTab != 0 -> currentTab = 0
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMillis <= 2000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressMillis = now
                    Toast.makeText(
                        context,
                        if (s.isArabic) "اضغط رجوع مرة أخرى للخروج" else "Press back again to exit",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val tabs = listOf(
        NavTab(s.navHome),
        NavTab(s.navMyApps),
        NavTab(s.navTimer)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AnimatedContent(
            targetState = subRoute to currentTab,
            transitionSpec = {
                (fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                    fadeOut(animationSpec = tween(160))
            },
            label = "mainNavigationTransition"
        ) { (activeSubRoute, activeTab) ->
            when (activeSubRoute) {
                SubRoute.MILESTONES -> MilestonesScreen(
                    viewModel = viewModel,
                    onBack = { subRoute = SubRoute.NONE },
                    onOpenSettings = { subRoute = SubRoute.SETTINGS }
                )
                SubRoute.SETTINGS -> ProtectionScreen(
                    viewModel = viewModel,
                    onBack = { subRoute = SubRoute.MILESTONES }
                )
                SubRoute.ALL_RULES -> RulesScreen(
                    viewModel = viewModel,
                    onBack = { subRoute = SubRoute.NONE }
                )
                SubRoute.NONE -> {
                    when (activeTab) {
                        0 -> HomeScreen(
                            viewModel = viewModel,
                            onOpenMilestones = { subRoute = SubRoute.MILESTONES },
                            onOpenSettings = { subRoute = SubRoute.SETTINGS },
                            onOpenMyApps = { currentTab = 1 },
                            onOpenTimer = { currentTab = 2 }
                        )
                        1 -> MyAppsScreen(
                            viewModel = viewModel,
                            onOpenAllRules = { subRoute = SubRoute.ALL_RULES }
                        )
                        else -> TimerScreen(viewModel = viewModel)
                    }
                }
            }
        }

        // Exact Opal 3-Tab Bottom Navigation Bar — visible on Home, My apps, Timer setup, and Milestones;
        // hidden ONLY during active running full-screen Timer (and Settings/All Rules/Onboarding)
        val showBottomNav = !timerSessionFullscreen &&
            (subRoute == SubRoute.NONE || subRoute == SubRoute.MILESTONES)
        if (showBottomNav) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x00000000),
                                Color(0xEB000000),
                                Color(0xFF000000)
                            )
                        )
                    )
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selected = (subRoute == SubRoute.NONE && currentTab == index) ||
                            (subRoute == SubRoute.MILESTONES && index == 0)
                        val tint by animateColorAsState(
                            targetValue = if (selected) OpalColors.MintSage else OpalColors.TextSecondary,
                            animationSpec = tween(180),
                            label = "navTint_$index"
                        )
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) OpalColors.MintPillBg else Color.Transparent,
                            animationSpec = tween(180),
                            label = "navPill_$index"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.04f else 0.96f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "navScale_$index"
                        )
                        val interaction = remember { MutableInteractionSource() }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null
                                ) {
                                    subRoute = SubRoute.NONE
                                    currentTab = index
                                }
                                .padding(horizontal = 14.dp, vertical = 2.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = pillBg,
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(32.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                ) {
                                    Canvas(modifier = Modifier.size(22.dp)) {
                                        val w = size.width
                                        val h = size.height
                                        when (index) {
                                            0 -> {
                                                // Opal thick organic pentagon ring glyph (Home) from 0244a7b2.jpg
                                                val outerPath = Path().apply {
                                                    moveTo(w * 0.50f, h * 0.05f)
                                                    cubicTo(w * 0.88f, h * 0.10f, w * 0.96f, h * 0.35f, w * 0.90f, h * 0.64f)
                                                    cubicTo(w * 0.84f, h * 0.89f, w * 0.64f, h * 0.96f, w * 0.42f, h * 0.94f)
                                                    cubicTo(w * 0.14f, h * 0.92f, w * 0.05f, h * 0.67f, w * 0.08f, h * 0.41f)
                                                    cubicTo(w * 0.10f, h * 0.15f, w * 0.27f, h * 0.03f, w * 0.50f, h * 0.05f)
                                                    close()
                                                }
                                                val innerCut = Path().apply {
                                                    moveTo(w * 0.50f, h * 0.25f)
                                                    cubicTo(w * 0.72f, h * 0.28f, w * 0.76f, h * 0.43f, w * 0.72f, h * 0.59f)
                                                    cubicTo(w * 0.69f, h * 0.73f, w * 0.57f, h * 0.77f, w * 0.44f, h * 0.75f)
                                                    cubicTo(w * 0.29f, h * 0.73f, w * 0.24f, h * 0.58f, w * 0.26f, h * 0.43f)
                                                    cubicTo(w * 0.28f, h * 0.29f, w * 0.38f, h * 0.23f, w * 0.50f, h * 0.25f)
                                                    close()
                                                }
                                                val ring = Path().apply {
                                                    op(outerPath, innerCut, androidx.compose.ui.graphics.PathOperation.Difference)
                                                }
                                                drawPath(path = ring, color = tint)
                                            }
                                            1 -> {
                                                // Opal solid filled 2x2 rounded-square window grid (My apps) from 0244a7b2.jpg
                                                val gap = w * 0.12f
                                                val cell = (w - gap * 3f) * 0.5f
                                                val radius = CornerRadius(w * 0.13f, w * 0.13f)
                                                val leftX = gap * 0.9f
                                                val topY = gap * 0.9f
                                                val secondX = leftX + cell + gap * 1.15f
                                                val secondY = topY + cell + gap * 1.15f
                                                listOf(
                                                    Offset(leftX, topY),
                                                    Offset(secondX, topY),
                                                    Offset(leftX, secondY),
                                                    Offset(secondX, secondY)
                                                ).forEach { topLeft ->
                                                    drawRoundRect(
                                                        color = tint,
                                                        topLeft = topLeft,
                                                        size = Size(cell, cell),
                                                        cornerRadius = radius
                                                    )
                                                }
                                            }
                                            else -> {
                                                // Opal solid filled stopwatch glyph with dark inner vertical hand from 0244a7b2.jpg
                                                val center = Offset(w * 0.50f, h * 0.59f)
                                                val radius = w * 0.36f
                                                // Top rectangular crown & short stem
                                                drawRoundRect(
                                                    color = tint,
                                                    topLeft = Offset(w * 0.36f, h * 0.08f),
                                                    size = Size(w * 0.28f, h * 0.09f),
                                                    cornerRadius = CornerRadius(h * 0.045f, h * 0.045f)
                                                )
                                                drawRect(
                                                    color = tint,
                                                    topLeft = Offset(w * 0.45f, h * 0.16f),
                                                    size = Size(w * 0.10f, (center.y - radius) - h * 0.14f)
                                                )
                                                // Upper-right diagonal side pusher
                                                drawLine(
                                                    color = tint,
                                                    start = Offset(w * 0.75f, h * 0.34f),
                                                    end = Offset(w * 0.85f, h * 0.24f),
                                                    strokeWidth = 2.4.dp.toPx(),
                                                    cap = StrokeCap.Round
                                                )
                                                // Solid watch body
                                                drawCircle(
                                                    color = tint,
                                                    radius = radius,
                                                    center = center
                                                )
                                                // Dark contrasting hand rising from center to 12 o'clock
                                                val cutColor = if (selected) Color(0xFF19261E) else Color.Black
                                                drawLine(
                                                    color = cutColor,
                                                    start = center,
                                                    end = Offset(center.x, center.y - radius * 0.56f),
                                                    strokeWidth = 2.4.dp.toPx(),
                                                    cap = StrokeCap.Round
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = tab.label,
                                color = tint,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
