package com.opalfocus.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.domain.model.DailyStats
import com.opalfocus.app.ui.OpalViewModel
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.OpalAuroraBackground
import com.opalfocus.app.ui.components.OpalCard
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors

@Composable
fun AnalyticsScreen(viewModel: OpalViewModel) {
    val s = LocalStrings.current
    val todayStats by viewModel.todayStats.collectAsState()
    val weeklyStats by viewModel.weeklyStats.collectAsState()
    val screenTimeMinutes by viewModel.todayScreenTimeMinutes.collectAsState()
    val topApps by viewModel.topUsedApps.collectAsState()

    OpalAuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = s.reportsTitle,
                color = OpalColors.TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            OpalCard {
                Text(s.digitalBalance, color = OpalColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricCol(s.screenTimeToday, formatMins(screenTimeMinutes), OpalColors.TextPrimary)
                    MetricCol(s.focusedToday, formatMins(todayStats.focusMinutes), OpalColors.CyanEmerald)
                    MetricCol(s.savedToday, formatMins(todayStats.savedMinutes), OpalColors.Amethyst)
                }
            }

            OpalCard {
                Text(
                    text = s.sevenDayTrend,
                    color = OpalColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                if (weeklyStats.isEmpty()) {
                    Text("-", color = OpalColors.TextMuted, fontSize = 12.sp)
                } else {
                    WeeklyBarChart(weeklyStats)
                }
            }

            OpalCard {
                Text(
                    text = s.mostUsedToday,
                    color = OpalColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                if (topApps.isEmpty()) {
                    Text(
                        text = s.grantUsageHint,
                        color = OpalColors.TextMuted,
                        fontSize = 12.sp
                    )
                } else {
                    val maxMin = topApps.maxOfOrNull { it.totalMinutes }?.coerceAtLeast(1) ?: 1
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        topApps.forEach { app ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InstalledAppIcon(
                                    packageName = app.packageName,
                                    fallbackLabel = app.appName,
                                    size = 36.dp,
                                    cornerRadius = 10.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(app.appName, color = OpalColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text(
                                            text = "${formatMins(app.totalMinutes)} • ${app.openCount}x",
                                            color = OpalColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    LinearProgressIndicator(
                                        progress = { (app.totalMinutes.toFloat() / maxMin).coerceIn(0.05f, 1f) },
                                        color = OpalColors.PrimaryWhite,
                                        trackColor = OpalColors.SurfaceElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyBarChart(stats: List<DailyStats>) {
    val maxVal = stats.maxOfOrNull { maxOf(it.focusMinutes, it.savedMinutes) }?.coerceAtLeast(30) ?: 60
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        val barSlot = size.width / stats.size.coerceAtLeast(1)
        val barWidth = (barSlot * 0.42f).coerceAtMost(28.dp.toPx())
        stats.forEachIndexed { idx, item ->
            val ratio = (item.focusMinutes.toFloat() / maxVal).coerceIn(0.06f, 1f)
            val barH = size.height * ratio
            val x = idx * barSlot + (barSlot - barWidth) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(OpalColors.PrimaryWhite, OpalColors.ElectricBlue)),
                topLeft = Offset(x, size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(10f, 10f)
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        stats.forEach { item ->
            Text(
                text = item.dateKey.takeLast(5),
                color = OpalColors.TextMuted,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun MetricCol(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = OpalColors.TextMuted, fontSize = 11.sp)
    }
}

private fun formatMins(mins: Int): String {
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
