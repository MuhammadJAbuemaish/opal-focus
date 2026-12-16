package com.opalfocus.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.screens.AnalyticsScreen
import com.opalfocus.app.ui.screens.HomeScreen
import com.opalfocus.app.ui.screens.OnboardingScreen
import com.opalfocus.app.ui.screens.ProtectionScreen
import com.opalfocus.app.ui.screens.RulesScreen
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

private data class NavTab(val label: String, val icon: ImageVector)

@Composable
private fun OpalRoot(
    viewModel: OpalViewModel,
    onboardingDone: Boolean
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh permission status & usage stats every time user returns from Android Settings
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
    var currentTab by remember { mutableIntStateOf(0) }

    val tabs = listOf(
        NavTab(s.navHome, Icons.Default.Diamond),
        NavTab(s.navBlocks, Icons.Default.GridView),
        NavTab(s.navReports, Icons.Default.BarChart),
        NavTab(s.navProfile, Icons.Default.Shield)
    )

    Scaffold(
        containerColor = OpalColors.Background,
        bottomBar = {
            NavigationBar(containerColor = OpalColors.Surface) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = currentTab == index,
                        onClick = { currentTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = OpalColors.CyanEmerald,
                            selectedTextColor = OpalColors.CyanEmerald,
                            indicatorColor = OpalColors.CyanEmerald.copy(alpha = 0.16f),
                            unselectedIconColor = OpalColors.TextMuted,
                            unselectedTextColor = OpalColors.TextMuted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (currentTab) {
                0 -> HomeScreen(
                    viewModel = viewModel,
                    onGoToProtection = { currentTab = 3 },
                    onGoToBlocks = { currentTab = 1 }
                )
                1 -> RulesScreen(viewModel = viewModel)
                2 -> AnalyticsScreen(viewModel = viewModel)
                else -> ProtectionScreen(viewModel = viewModel)
            }
        }
    }
}
