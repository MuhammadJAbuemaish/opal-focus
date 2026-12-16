package com.opalfocus.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        NavTab(s.navProfile, Icons.Default.Person)
    )

    Box(modifier = Modifier.fillMaxSize()) {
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

        // Opal Floating Frosted Glass Pill Dock
        Surface(
            shape = CircleShape,
            color = Color(0xEB111218),
            border = BorderStroke(1.dp, OpalColors.CardBorder),
            shadowElevation = 18.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = currentTab == index
                    Surface(
                        shape = CircleShape,
                        color = if (selected) Color(0x1FFFFFFF) else Color.Transparent,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { currentTab = index }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) OpalColors.PrimaryWhite else OpalColors.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                color = if (selected) OpalColors.PrimaryWhite else OpalColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}
