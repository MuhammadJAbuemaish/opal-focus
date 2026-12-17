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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.screens.HomeScreen
import com.opalfocus.app.ui.screens.MilestonesScreen
import com.opalfocus.app.ui.screens.MyAppsScreen
import com.opalfocus.app.ui.screens.OnboardingScreen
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
                                    Canvas(modifier = Modifier.size(23.dp)) {
                                        val w = size.width
                                        val h = size.height
                                        val strokeW = (if (selected) 2.25f else 1.85f).dp.toPx()
                                        when (index) {
                                            0 -> {
                                                // Opal organic faceted pentagon ring (Home)
                                                val ringPath = Path().apply {
                                                    moveTo(w * 0.50f, h * 0.08f)
                                                    cubicTo(w * 0.84f, h * 0.12f, w * 0.93f, h * 0.36f, w * 0.88f, h * 0.62f)
                                                    cubicTo(w * 0.82f, h * 0.85f, w * 0.63f, h * 0.93f, w * 0.42f, h * 0.92f)
                                                    cubicTo(w * 0.16f, h * 0.90f, w * 0.08f, h * 0.66f, w * 0.10f, h * 0.42f)
                                                    cubicTo(w * 0.12f, h * 0.18f, w * 0.28f, h * 0.06f, w * 0.50f, h * 0.08f)
                                                    close()
                                                }
                                                drawPath(
                                                    path = ringPath,
                                                    color = tint,
                                                    style = Stroke(
                                                        width = strokeW,
                                                        cap = StrokeCap.Round,
                                                        join = StrokeJoin.Round
                                                    )
                                                )
                                            }
                                            1 -> {
                                                // Opal crisp 2x2 rounded-square window grid (My apps)
                                                val gap = w * 0.14f
                                                val cell = (w - gap * 3f) * 0.5f
                                                val radius = CornerRadius(w * 0.13f, w * 0.13f)
                                                val strokeStyle = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                                val topY = gap * 0.72f
                                                val leftX = gap * 0.72f
                                                val secondX = leftX + cell + gap * 1.1f
                                                val secondY = topY + cell + gap * 1.1f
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
                                                        cornerRadius = radius,
                                                        style = strokeStyle
                                                    )
                                                }
                                            }
                                            else -> {
                                                // Opal signature stopwatch icon (Timer)
                                                val strokeStyle = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                                val center = Offset(w * 0.50f, h * 0.58f)
                                                val radius = w * 0.34f
                                                // Top button bar + stem
                                                drawLine(
                                                    color = tint,
                                                    start = Offset(w * 0.38f, h * 0.12f),
                                                    end = Offset(w * 0.62f, h * 0.12f),
                                                    strokeWidth = strokeW,
                                                    cap = StrokeCap.Round
                                                )
                                                drawLine(
                                                    color = tint,
                                                    start = Offset(w * 0.50f, h * 0.12f),
                                                    end = Offset(w * 0.50f, center.y - radius),
                                                    strokeWidth = strokeW,
                                                    cap = StrokeCap.Round
                                                )
                                                // Outer watch dial
                                                drawCircle(
                                                    color = tint,
                                                    radius = radius,
                                                    center = center,
                                                    style = strokeStyle
                                                )
                                                // Upper-right diagonal side pusher
                                                drawLine(
                                                    color = tint,
                                                    start = Offset(w * 0.74f, h * 0.34f),
                                                    end = Offset(w * 0.84f, h * 0.24f),
                                                    strokeWidth = strokeW,
                                                    cap = StrokeCap.Round
                                                )
                                                // Clock hand leaning forward from center
                                                drawLine(
                                                    color = tint,
                                                    start = center,
                                                    end = Offset(center.x + radius * 0.44f, center.y - radius * 0.44f),
                                                    strokeWidth = strokeW,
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
