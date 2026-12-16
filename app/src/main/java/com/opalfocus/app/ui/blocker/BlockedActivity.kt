package com.opalfocus.app.ui.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.OpalFocusApp
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.ui.components.InstalledAppIcon
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalGemVisual
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.components.PillBadge
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import com.opalfocus.app.ui.theme.OpalFocusTheme
import kotlinx.coroutines.delay
import java.util.Locale

class BlockedActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goHome()
            }
        })

        val app = applicationContext as OpalFocusApp
        val repo = app.repository

        val reasonSubtitle = intent.getStringExtra(EXTRA_REASON_SUBTITLE) ?: "This app is currently blocked."
        val ruleName = intent.getStringExtra(EXTRA_RULE_NAME) ?: "Focus Flow"
        val difficulty = runCatching {
            DifficultyLevel.valueOf(intent.getStringExtra(EXTRA_DIFFICULTY) ?: DifficultyLevel.NORMAL.name)
        }.getOrDefault(DifficultyLevel.NORMAL)
        val unlockAtMillis = intent.getLongExtra(EXTRA_UNLOCK_AT, 0L)
        val targetPackage = intent.getStringExtra(EXTRA_TARGET_PACKAGE) ?: ""
        val isSettingsGuard = intent.getBooleanExtra(EXTRA_IS_SETTINGS_GUARD, false)
        val targetAppLabel = when {
            isSettingsGuard -> "System Settings"
            targetPackage == "com.google.android.apps.bard" -> "Gemini"
            else -> repo.usageHelper.getAppLabel(targetPackage)
        }

        setContent {
            val language by repo.appLanguage.collectAsState()
            OpalFocusTheme(language = language) {
                val todayStats by repo.todayStats.collectAsState()
                BlockedScreenContent(
                    targetPackage = targetPackage,
                    appName = targetAppLabel,
                    reasonSubtitle = reasonSubtitle,
                    ruleName = ruleName,
                    difficulty = difficulty,
                    unlockAtMillis = unlockAtMillis,
                    isSettingsGuard = isSettingsGuard,
                    savedMinutesToday = todayStats.savedMinutes,
                    blockedAttemptsToday = todayStats.blockedAttempts,
                    onBackToFocus = { goHome() },
                    onTakeBreak = {
                        val active = repo.activeSession.value
                        if (active != null && active.isActive) {
                            repo.takeBreak(5)
                        } else {
                            repo.snoozeSchedule(ruleName, 5)
                        }
                        finish()
                    },
                    onEndSession = {
                        repo.endActiveSessionEarly()
                        finish()
                    }
                )
            }
        }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    companion object {
        const val EXTRA_REASON_TITLE = "extra_reason_title"
        const val EXTRA_REASON_SUBTITLE = "extra_reason_subtitle"
        const val EXTRA_RULE_NAME = "extra_rule_name"
        const val EXTRA_DIFFICULTY = "extra_difficulty"
        const val EXTRA_UNLOCK_AT = "extra_unlock_at"
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_IS_SETTINGS_GUARD = "extra_is_settings_guard"
    }
}

@Composable
private fun BlockedScreenContent(
    targetPackage: String,
    appName: String,
    reasonSubtitle: String,
    ruleName: String,
    difficulty: DifficultyLevel,
    unlockAtMillis: Long,
    isSettingsGuard: Boolean,
    savedMinutesToday: Int,
    blockedAttemptsToday: Int,
    onBackToFocus: () -> Unit,
    onTakeBreak: () -> Unit,
    onEndSession: () -> Unit
) {
    var remainingMillis by remember {
        mutableLongStateOf((unlockAtMillis - System.currentTimeMillis()).coerceAtLeast(0L))
    }
    var showUnlockChallenge by remember { mutableStateOf(false) }
    var challengeSecondsLeft by remember { mutableIntStateOf(if (difficulty == DifficultyLevel.TIMEOUT) 30 else 8) }
    var typedPhrase by remember { mutableStateOf("") }

    LaunchedEffect(unlockAtMillis) {
        while (unlockAtMillis > 0L) {
            remainingMillis = (unlockAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    LaunchedEffect(showUnlockChallenge) {
        if (showUnlockChallenge) {
            challengeSecondsLeft = if (difficulty == DifficultyLevel.TIMEOUT) 30 else 8
            while (challengeSecondsLeft > 0) {
                delay(1000L)
                challengeSecondsLeft--
            }
        }
    }

    val s = LocalStrings.current
    val isArabic = s.isArabic
    val accentColor = if (difficulty == DifficultyLevel.DEEP_FOCUS || isSettingsGuard) {
        Color(0xFFA5B4FC)
    } else {
        OpalColors.MintSage
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF10151A), Color(0xFF07090C), Color(0xFF040507))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!isSettingsGuard && targetPackage.isNotBlank()) {
                InstalledAppIcon(
                    packageName = targetPackage,
                    fallbackLabel = appName,
                    size = 64.dp,
                    cornerRadius = 18.dp
                )
                Spacer(Modifier.height(14.dp))
            } else {
                OpalGemVisual(size = 92.dp, accentColor = accentColor)
                Spacer(Modifier.height(16.dp))
            }

            Text(
                text = "Focus Flow",
                color = OpalColors.TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))

            PillBadge(
                text = if (isSettingsGuard) "PROTECTION GUARD" else ruleName.uppercase(),
                color = accentColor
            )
            Spacer(Modifier.height(14.dp))

            Text(
                text = when {
                    isArabic && isSettingsGuard -> "حماية $appName بواسطة Focus Flow"
                    isArabic -> "تم حظر $appName بواسطة Focus Flow"
                    isSettingsGuard -> "$appName Protected by Focus Flow"
                    else -> "$appName Was Blocked by Focus Flow"
                },
                color = OpalColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isArabic) {
                    "اليوم: وفّرت $savedMinutesToday دقيقة • صد $blockedAttemptsToday محاولة.\nلا تحتاج لوقت أطول، بل لمشتتات أقل."
                } else {
                    "Today you saved ${savedMinutesToday}m across $blockedAttemptsToday blocked opens.\nYou don't need more time, just fewer distractions."
                },
                color = OpalColors.TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            if (unlockAtMillis > 0L && remainingMillis > 0L) {
                Spacer(Modifier.height(22.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = OpalColors.Surface,
                    border = BorderStroke(1.dp, OpalColors.CardBorder)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp)
                    ) {
                        Text("UNLOCKS IN", color = OpalColors.TextMuted, fontSize = 11.sp, letterSpacing = 1.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatDuration(remainingMillis),
                            color = OpalColors.TextPrimary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "Today: $blockedAttemptsToday blocked • $savedMinutesToday min saved",
                color = OpalColors.TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))
            OpalCapsuleButton(
                onClick = onBackToFocus,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when {
                        isArabic && isSettingsGuard -> "إغلاق الإعدادات"
                        isArabic -> "إغلاق $appName"
                        isSettingsGuard -> "Close Settings"
                        else -> "Close $appName"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (difficulty == DifficultyLevel.DEEP_FOCUS || isSettingsGuard) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (isArabic) {
                        "الوضع الصارم مُفعّل — لا يمكن التخطي أو إيقاف الحماية قبل انتهاء الوقت."
                    } else {
                        "Deep Focus is active — early exit & uninstallation are strictly disabled."
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            } else {
                Spacer(Modifier.height(12.dp))
                if (!showUnlockChallenge) {
                    TextButton(onClick = { showUnlockChallenge = true }) {
                        Text("Need an emergency break?", color = OpalColors.TextMuted, fontSize = 13.sp)
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = OpalColors.Surface,
                        border = BorderStroke(1.dp, OpalColors.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (challengeSecondsLeft > 0) {
                                    "Take a breath... wait ${challengeSecondsLeft}s"
                                } else {
                                    "Mindful pause complete"
                                },
                                color = OpalColors.Amber,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (difficulty == DifficultyLevel.TIMEOUT) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = typedPhrase,
                                    onValueChange = { typedPhrase = it },
                                    label = { Text("Type: I CHOOSE TO BREAK FOCUS") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            val canProceed = challengeSecondsLeft == 0 &&
                                (difficulty == DifficultyLevel.NORMAL ||
                                    typedPhrase.trim().equals("I CHOOSE TO BREAK FOCUS", ignoreCase = true))
                            Spacer(Modifier.height(10.dp))
                            OpalOutlinedCapsuleButton(
                                onClick = onTakeBreak,
                                enabled = canProceed,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Take 5-Min Break")
                            }
                            TextButton(
                                onClick = onEndSession,
                                enabled = canProceed
                            ) {
                                Text("End Session Early", color = OpalColors.Crimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
