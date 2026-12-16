package com.opalfocus.app

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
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

private data class NavTab(val label: String, val icon: ImageVector)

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
    var currentTab by remember { mutableIntStateOf(0) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }
    var lastBackPressMillis by remember { mutableStateOf(0L) }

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
        NavTab(s.navHome, Icons.Default.Hexagon),
        NavTab(s.navMyApps, Icons.Default.GridView),
        NavTab(s.navTimer, Icons.Default.Timer)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (subRoute) {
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
                when (currentTab) {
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

        // Exact Opal 3-Tab Bottom Navigation Bar ("Home" | "My apps" | "Timer")
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xF0050506))
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = Color(0xFF1A1C1B), thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = subRoute == SubRoute.NONE && currentTab == index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                subRoute = SubRoute.NONE
                                currentTab = index
                            }
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (selected) OpalColors.MintPillBg else Color.Transparent
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) OpalColors.MintSage else OpalColors.TextMuted,
                                modifier = Modifier
                                    .padding(horizontal = 18.dp, vertical = 6.dp)
                                    .size(21.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = if (selected) OpalColors.MintSage else OpalColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
