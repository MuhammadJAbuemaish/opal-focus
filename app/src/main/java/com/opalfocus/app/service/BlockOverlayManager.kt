package com.opalfocus.app.service

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.DifficultyLevel
import java.util.Locale

/**
 * Instant, MIUI-safe Overlay Blocker rendered via WindowManager (TYPE_APPLICATION_OVERLAY).
 *
 * Why this beats launching an Activity after GLOBAL_ACTION_HOME:
 * - Works immediately on Xiaomi/Redmi (MIUI/HyperOS) without hidden "background pop-up" restrictions.
 * - Renders directly ON TOP of the blocked app (Brave, WhatsApp, Instagram, etc.).
 * - Tapping "Close [AppName]" dismisses the overlay AND returns cleanly to the Home screen.
 */
class BlockOverlayManager(
    private val context: Context,
    private val onCloseAppAction: () -> Unit,
    private val onTakeBreakAction: (ruleName: String, isSession: Boolean) -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var currentOverlay: View? = null
    private var countdownRunnable: Runnable? = null
    private var gemAnimator: ObjectAnimator? = null

    fun canUseOverlay(): Boolean = Settings.canDrawOverlays(context)

    fun isShowing(): Boolean = currentOverlay != null

    fun show(
        decision: BlockDecision.Blocked,
        appLabel: String,
        isArabic: Boolean,
        isActiveSession: Boolean,
        savedMinutesToday: Int,
        blockedAttemptsToday: Int
    ) {
        dismiss()

        val root = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    dismissAndGoHome()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            isFocusableInTouchMode = true
            requestFocus()
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF000000.toInt(), 0xFF0B100E.toInt(), 0xFF000000.toInt())
            )
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(48), dp(28), dp(36))
        }

        // Real blocked app icon (or shield emblem for Settings Guard)
        val iconView = ImageView(context).apply {
            val iconDrawable = runCatching {
                if (!decision.isSettingsGuard && decision.targetPackage.isNotBlank()) {
                    context.packageManager.getApplicationIcon(decision.targetPackage)
                } else null
            }.getOrNull()
            if (iconDrawable != null) {
                setImageDrawable(iconDrawable)
            } else {
                setImageResource(android.R.drawable.ic_lock_lock)
                setColorFilter(0xFFB8F2D0.toInt())
            }
        }
        val iconFrame = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF151917.toInt())
                setStroke(dp(2), if (decision.difficulty == DifficultyLevel.DEEP_FOCUS || decision.isSettingsGuard) 0xCCFF5C7A.toInt() else 0xCCB8F2D0.toInt())
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(iconView, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
        }
        gemAnimator = ObjectAnimator.ofFloat(iconFrame, View.TRANSLATION_Y, -dp(5).toFloat(), dp(5).toFloat()).apply {
            duration = 1900L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
        container.addView(iconFrame, LinearLayout.LayoutParams(dp(86), dp(86)).apply {
            bottomMargin = dp(18)
        })

        // Rule pill & Opal branding header
        val badgeColor = if (decision.difficulty == DifficultyLevel.DEEP_FOCUS || decision.isSettingsGuard) {
            0xFFFF5C7A.toInt()
        } else {
            0xFFB8F2D0.toInt()
        }
        val brandView = TextView(context).apply {
            text = "Opal"
            setTextColor(Color.WHITE)
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        container.addView(brandView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) })

        val rulePill = TextView(context).apply {
            text = if (decision.isSettingsGuard) {
                if (isArabic) "حماية ضد الحذف" else "PROTECTION GUARD"
            } else {
                decision.ruleName.uppercase(Locale.US)
            }
            setTextColor(badgeColor)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(50).toFloat()
                setColor(0x22FFFFFF)
                setStroke(dp(1), badgeColor)
            }
        }
        container.addView(rulePill, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(16) })

        // Headline: "[AppName] Was Blocked by Opal"
        val titleView = TextView(context).apply {
            text = if (isArabic) {
                "تم حظر $appLabel بواسطة Opal"
            } else if (decision.isSettingsGuard) {
                "$appLabel Protected by Opal"
            } else {
                "$appLabel Was Blocked by Opal"
            }
            setTextColor(Color.WHITE)
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        container.addView(titleView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) })

        val subtitleView = TextView(context).apply {
            text = if (isArabic) {
                "لفتح التطبيق، افتح Opal ← تطبيقاتي\n${decision.reasonSubtitle}"
            } else {
                "To unblock this app, open Opal -> My apps.\nYou don't need more time, just fewer distractions."
            }
            setTextColor(0xFF9E9FA4.toInt())
            textSize = 14f
            gravity = Gravity.CENTER
        }
        container.addView(subtitleView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(22) })

        // Countdown pill if unlockAtMillis > now
        if (decision.unlockAtMillis > System.currentTimeMillis()) {
            val timerBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(28), dp(14), dp(28), dp(14))
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(0xFF141615.toInt())
                    setStroke(dp(1), 0xFF282B29.toInt())
                }
            }
            val timerLabel = TextView(context).apply {
                text = if (isArabic) "يفتح بعد" else "UNLOCKS IN"
                setTextColor(0xFF767680.toInt())
                textSize = 11f
                letterSpacing = 0.08f
            }
            val timerText = TextView(context).apply {
                setTextColor(Color.WHITE)
                textSize = 30f
                typeface = Typeface.MONOSPACE
            }
            timerBox.addView(timerLabel)
            timerBox.addView(timerText)
            container.addView(timerBox, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) })

            val ticker = object : Runnable {
                override fun run() {
                    val left = (decision.unlockAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                    val sec = left / 1000L
                    val h = sec / 3600L
                    val m = (sec % 3600L) / 60L
                    val s = sec % 60L
                    timerText.text = if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
                    else String.format(Locale.US, "%02d:%02d", m, s)
                    if (left > 0L && currentOverlay != null) {
                        handler.postDelayed(this, 1000L)
                    } else if (left == 0L) {
                        dismiss()
                    }
                }
            }
            countdownRunnable = ticker
            handler.post(ticker)
        }

        // Daily motivation strip
        val statsLine = TextView(context).apply {
            text = if (isArabic) {
                "اليوم: تم حظر $blockedAttemptsToday محاولة • وفّرت $savedMinutesToday دقيقة"
            } else {
                "Today: $blockedAttemptsToday blocked • $savedMinutesToday min saved"
            }
            setTextColor(0xFFB8F2D0.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
        }
        container.addView(statsLine, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(28) })

        // Primary Pure White Capsule Button: "Close [AppName]"
        val closeButton = TextView(context).apply {
            text = if (isArabic) "إغلاق $appLabel" else "Close $appLabel"
            setTextColor(0xFF050507.toInt())
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(15), dp(24), dp(15))
            background = GradientDrawable().apply {
                cornerRadius = dp(100).toFloat()
                setColor(Color.WHITE)
            }
            setOnClickListener { dismissAndGoHome() }
        }
        container.addView(closeButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val openOpalBtn = TextView(context).apply {
            text = if (isArabic) "فتح تطبيق Opal" else "Open Opal"
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(12), dp(20), dp(6))
            setOnClickListener {
                dismiss()
                runCatching {
                    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                    if (launch != null) {
                        launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        context.startActivity(launch)
                    }
                }
            }
        }
        container.addView(openOpalBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) })

        if (decision.difficulty == DifficultyLevel.DEEP_FOCUS || decision.isSettingsGuard) {
            val lockNote = TextView(context).apply {
                text = if (isArabic) {
                    "الوضع الصارم (Hard mode) مُفعّل — ممنوع التخطي حتى انتهاء الوقت."
                } else {
                    "Hard mode is active — no unblocks allowed until finished."
                }
                setTextColor(0xFFFF5C7A.toInt())
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, 0)
            }
            container.addView(lockNote)
        } else {
            val breakButton = TextView(context).apply {
                text = if (isArabic) "استراحة 5 دقائق" else "Take 5-min break"
                setTextColor(0xFFBCBBC0.toInt())
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(12), dp(20), dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = dp(100).toFloat()
                    setColor(0xFF1A1C1B.toInt())
                    setStroke(dp(1), 0xFF2B2E2C.toInt())
                }
                setOnClickListener {
                    dismiss()
                    onTakeBreakAction(decision.ruleName, isActiveSession)
                }
            }
            container.addView(breakButton, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) })
        }

        root.addView(
            container,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        runCatching {
            windowManager.addView(root, params)
            currentOverlay = root
        }
    }

    fun dismiss() {
        countdownRunnable?.let { handler.removeCallbacks(it) }
        countdownRunnable = null
        gemAnimator?.cancel()
        gemAnimator = null
        val view = currentOverlay ?: return
        currentOverlay = null
        runCatching { windowManager.removeViewImmediate(view) }
    }

    private fun dismissAndGoHome() {
        dismiss()
        onCloseAppAction()
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
