package com.opalfocus.app.ui.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.MainActivity
import com.opalfocus.app.OpalFocusApp
import com.opalfocus.app.R
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.ui.components.OpalCapsuleButton
import com.opalfocus.app.ui.components.OpalOutlinedCapsuleButton
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import com.opalfocus.app.ui.theme.OpalFocusTheme
import kotlinx.coroutines.delay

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
                val hasPin = !repo.protectionConfig.collectAsState().value.pinCode.isNullOrBlank()
                BlockedScreenContent(
                    appName = targetAppLabel,
                    difficulty = difficulty,
                    isSettingsGuard = isSettingsGuard,
                    hasPinLock = hasPin,
                    onBackToFocus = { goHome() },
                    onOpenApp = {
                        runCatching {
                            startActivity(Intent(this, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            })
                        }
                        finish()
                    },
                    onTakeBreak = {
                        repo.grantBreakForTarget(
                            ruleName = ruleName,
                            targetPackage = targetPackage,
                            domain = null,
                            minutes = 5
                        )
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
    appName: String,
    difficulty: DifficultyLevel,
    isSettingsGuard: Boolean,
    hasPinLock: Boolean,
    onBackToFocus: () -> Unit,
    onOpenApp: () -> Unit,
    onTakeBreak: () -> Unit,
    onEndSession: () -> Unit
) {
    var showUnlockChallenge by remember { mutableStateOf(false) }
    var challengeSecondsLeft by remember { mutableIntStateOf(30) }
    var typedPhrase by remember { mutableStateOf("") }

    LaunchedEffect(showUnlockChallenge) {
        if (showUnlockChallenge) {
            challengeSecondsLeft = 30
            while (challengeSecondsLeft > 0) {
                delay(1000L)
                challengeSecondsLeft--
            }
        }
    }

    val s = LocalStrings.current
    val isArabic = s.isArabic
    val isStrict = difficulty == DifficultyLevel.DEEP_FOCUS || isSettingsGuard

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Image(
            painter = painterResource(R.drawable.bg_block_shield),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x24000000),
                            Color(0x7A000000),
                            Color(0x7A000000),
                            Color(0x30000000)
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 16.dp)
        ) {
            Spacer(Modifier.weight(0.85f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_focus_flow_launcher),
                    contentDescription = "Focus Flow",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color(0x44FFFFFF), CircleShape)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Focus Flow",
                    color = Color(0xFFF3F4F6),
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = when {
                    isArabic && isSettingsGuard -> "حماية $appName بواسطة\nFocus Flow"
                    isArabic -> "تم حظر $appName بواسطة\nFocus Flow"
                    isSettingsGuard -> "$appName Protected by\nFocus Flow"
                    else -> "$appName Was Blocked by\nFocus Flow"
                },
                color = Color.White,
                fontSize = 25.sp,
                lineHeight = 31.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = if (isArabic) {
                    "لإلغاء الحظر، افتح Focus Flow ← تطبيقاتي."
                } else {
                    "To unblock this app, open Focus Flow -> My apps."
                },
                color = Color(0xFFB8C0CC),
                fontSize = 14.5.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = if (isArabic) {
                    "في المتوسط، يقلل مستخدمو Focus Flow\nوقت الشاشة بنسبة 30%."
                } else {
                    "On average, people using Focus Flow\nreduce their screen time by 30%."
                },
                color = Color(0xFFB8C0CC),
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.weight(1.25f))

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

            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onOpenApp) {
                Text(
                    text = if (isArabic) "افتح Focus Flow" else "Open Focus Flow",
                    color = Color(0xFFF3F4F6),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            when {
                isStrict -> {
                    Text(
                        text = if (isArabic) "الوضع الصارم مُفعّل" else "Hard mode active",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
                hasPinLock -> {
                    Text(
                        text = if (isArabic) "الحماية برمز PIN نشطة" else "PIN lock active",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
                difficulty == DifficultyLevel.NORMAL -> {
                    OpalOutlinedCapsuleButton(
                        onClick = onTakeBreak,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = if (isArabic) "استراحة 5 دقائق" else "Take 5-min break",
                            fontSize = 13.sp
                        )
                    }
                }
                !showUnlockChallenge -> {
                    TextButton(onClick = { showUnlockChallenge = true }) {
                        Text(
                            text = if (isArabic) "استراحة 5 دقائق" else "Take 5-min break",
                            color = OpalColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
                else -> {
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
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = typedPhrase,
                                onValueChange = { typedPhrase = it },
                                label = { Text("Type: I CHOOSE TO BREAK FOCUS") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val canProceed = challengeSecondsLeft == 0 &&
                                typedPhrase.trim().equals("I CHOOSE TO BREAK FOCUS", ignoreCase = true)
                            Spacer(Modifier.height(10.dp))
                            OpalOutlinedCapsuleButton(
                                onClick = onTakeBreak,
                                enabled = canProceed,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isArabic) "استراحة 5 دقائق" else "Take 5-Min Break")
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

            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isArabic) "محظور بواسطة " else "Blocked by ",
                    color = Color(0xFF8E9299),
                    fontSize = 12.sp
                )
                Image(
                    painter = painterResource(R.drawable.ic_focus_flow_launcher),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = " Focus Flow",
                    color = Color(0xFF8E9299),
                    fontSize = 12.sp
                )
            }
        }
    }
}
