package com.opalfocus.app.service

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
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
import com.opalfocus.app.MainActivity
import com.opalfocus.app.R
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.DifficultyLevel
import java.util.Locale

/**
 * Instant, MIUI-safe, full edge-to-edge Frosted Aurora Overlay Blocker.
 *
 * Improvements for 1:1 Opal aesthetic & zero flicker:
 * - Extends cleanly over top notch / status bar & bottom navigation bar (`LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`,
 *   `FLAG_LAYOUT_NO_LIMITS`, `FLAG_BLUR_BEHIND` on Android 12+), eliminating white status bar strips.
 * - Executes Home action BEFORE delayed dismiss so blocked apps like YouTube NEVER flash underneath on Close.
 * - Exposes `isShowingFor(pkg)` to skip redundant tear-down/rebuilds on duplicate window events.
 */
class BlockOverlayManager(
    private val context: Context,
    private val onCloseAppAction: () -> Unit,
    private val onTakeBreakAction: (ruleName: String, isSession: Boolean) -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var currentOverlay: View? = null
    private var currentBlockedPkg: String? = null
    private var countdownRunnable: Runnable? = null
    private var dismissRunnable: Runnable? = null
    private var gemAnimator: ObjectAnimator? = null

    fun canUseOverlay(): Boolean = Settings.canDrawOverlays(context)

    fun isShowing(): Boolean = currentOverlay != null

    fun isShowingFor(packageName: String): Boolean =
        currentOverlay != null && currentBlockedPkg == packageName

    fun show(
        decision: BlockDecision.Blocked,
        appLabel: String,
        isArabic: Boolean,
        isActiveSession: Boolean,
        savedMinutesToday: Int,
        blockedAttemptsToday: Int,
        hasPinLock: Boolean = false
    ) {
        dismiss()

        val root = object : FrameLayout(context) {
            private var backCallback: Any? = null

            override fun onAttachedToWindow() {
                super.onAttachedToWindow()
                requestFocus()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val cb = android.window.OnBackInvokedCallback { dismissAndGoHome() }
                    backCallback = cb
                    runCatching {
                        findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(
                            android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                            cb
                        )
                    }
                }
            }

            override fun onDetachedFromWindow() {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val cb = backCallback as? android.window.OnBackInvokedCallback
                    if (cb != null) {
                        runCatching { findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(cb) }
                    }
                    backCallback = null
                }
                super.onDetachedFromWindow()
            }

            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_DOWN) return true
                    if (event.action == KeyEvent.ACTION_UP) {
                        dismissAndGoHome()
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            isFocusable = true
            isFocusableInTouchMode = true
            requestFocus()
            @Suppress("DEPRECATION")
            systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            // Rich frosted Opal obsidian-slate atmospheric backdrop allowing OS behind-blur to shine subtly
            alpha = 0f
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    0xDC12171D.toInt(),
                    0xEB07090D.toInt(),
                    0xEE040508.toInt(),
                    0xE80A0E14.toInt()
                )
            )
        }

        val statusBarPad = getSystemBarHeight("status_bar_height", dp(28))
        val navBarPad = getSystemBarHeight("navigation_bar_height", dp(24))

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), statusBarPad + dp(32), dp(28), navBarPad + dp(28))
        }

        // Top Opal Focus crystal emblem + blocked app badge pair
        val emblemRow = FrameLayout(context)
        val opalLogoView = ImageView(context).apply {
            setImageResource(R.drawable.ic_launcher_art)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF060910.toInt())
                setStroke(dp(1), 0x448AB4F8)
            }
            clipToOutline = true
        }
        val opalParams = FrameLayout.LayoutParams(dp(74), dp(74), Gravity.CENTER)
        emblemRow.addView(opalLogoView, opalParams)

        val appIconDrawable = runCatching {
            if (!decision.isSettingsGuard && decision.targetPackage.isNotBlank()) {
                context.packageManager.getApplicationIcon(decision.targetPackage)
            } else null
        }.getOrNull()

        if (appIconDrawable != null) {
            val smallBadge = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xFF101624.toInt())
                    setStroke(dp(2), 0xFF070A12.toInt())
                }
                setPadding(dp(4), dp(4), dp(4), dp(4))
                addView(
                    ImageView(context).apply { setImageDrawable(appIconDrawable) },
                    FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
                )
            }
            val badgeParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.END)
            emblemRow.addView(smallBadge, badgeParams)
        }

        gemAnimator = ObjectAnimator.ofFloat(emblemRow, View.TRANSLATION_Y, -dp(4).toFloat(), dp(4).toFloat()).apply {
            duration = 2000L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
        container.addView(emblemRow, LinearLayout.LayoutParams(dp(92), dp(92)).apply {
            bottomMargin = dp(18)
        })

        // Sleek Rule Pill
        val isStrict = decision.difficulty == DifficultyLevel.DEEP_FOCUS || decision.isSettingsGuard
        val accentColor = if (isStrict) 0xFFA5B4FC.toInt() else 0xFF8AB4F8.toInt()
        val rulePill = TextView(context).apply {
            text = if (decision.isSettingsGuard) {
                if (isArabic) "درع الحماية نشط" else "PROTECTION GUARD"
            } else {
                decision.ruleName.uppercase(Locale.US)
            }
            setTextColor(accentColor)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            setPadding(dp(16), dp(6), dp(16), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(50).toFloat()
                setColor(0x1EFFFFFF)
                setStroke(dp(1), (accentColor and 0x00FFFFFF) or 0x66000000)
            }
        }
        container.addView(rulePill, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(18) })

        // Block headline matching Opal layout: "$appLabel Was Blocked by Focus Flow"
        val titleView = TextView(context).apply {
            text = if (isArabic) {
                "تم حظر $appLabel بواسطة Focus Flow"
            } else if (decision.isSettingsGuard) {
                "$appLabel Protected by Focus Flow"
            } else {
                "$appLabel Was Blocked by Focus Flow"
            }
            setTextColor(Color.WHITE)
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1.0f)
        }
        container.addView(titleView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) })

        val subtitleView = TextView(context).apply {
            text = if (isArabic) {
                "لإلغاء الحظر، افتح Focus Flow ← تطبيقاتي.\nيقلل المستخدمون وقت الشاشة بنسبة 30% في المتوسط."
            } else {
                "To unblock this app, open Focus Flow -> My apps.\nOn average, people reduce their screen time by 30%."
            }
            setTextColor(0xFFB4BED4.toInt())
            textSize = 14f
            setLineSpacing(dp(4).toFloat(), 1.0f)
            gravity = Gravity.CENTER
        }
        container.addView(subtitleView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(22) })

        // Frosted Unlock Countdown Box
        if (decision.unlockAtMillis > System.currentTimeMillis()) {
            val timerBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(30), dp(14), dp(30), dp(14))
                background = GradientDrawable().apply {
                    cornerRadius = dp(22).toFloat()
                    setColor(0x20FFFFFF)
                    setStroke(dp(1), 0x2FFFFFFF)
                }
            }
            val timerLabel = TextView(context).apply {
                text = if (isArabic) "يُفتح بعد" else "UNLOCKS IN"
                setTextColor(0xFF94A3B8.toInt())
                textSize = 11f
                letterSpacing = 0.1f
            }
            val timerText = TextView(context).apply {
                setTextColor(Color.WHITE)
                textSize = 32f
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

        // Concise Today's Savings Stat Pill
        val statsPill = TextView(context).apply {
            text = if (isArabic) {
                "اليوم: وفّرت $savedMinutesToday دقيقة • تم صد $blockedAttemptsToday محاولة"
            } else {
                "Today: ${savedMinutesToday}m saved • $blockedAttemptsToday blocked attempts"
            }
            setTextColor(0xFFD6E4FF.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(50).toFloat()
                setColor(0x16FFFFFF)
            }
        }
        container.addView(statsPill, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(28) })

        // Primary Pure White Capsule Button: "Close [AppName]"
        val closeButton = TextView(context).apply {
            text = if (isArabic) "إغلاق $appLabel" else "Close $appLabel"
            setTextColor(0xFF060910.toInt())
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(16), dp(24), dp(16))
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

        if (isStrict) {
            val lockNote = TextView(context).apply {
                text = if (isArabic) {
                    "الوضع الصارم مُفعّل — لا يمكن التخطي قبل انتهاء الوقت."
                } else {
                    "Hard mode active — no unblocks until finished."
                }
                setTextColor(0xFFA5B4FC.toInt())
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, 0)
            }
            container.addView(lockNote)
        } else if (hasPinLock) {
            val pinNote = TextView(context).apply {
                text = if (isArabic) {
                    "الحماية برمز PIN نشطة — افتح Focus Flow للتعديل."
                } else {
                    "PIN Lock active — open Focus Flow to manage."
                }
                setTextColor(0xFF9CA3AF.toInt())
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, 0)
            }
            container.addView(pinNote)
        } else {
            val breakButton = TextView(context).apply {
                text = if (isArabic) "استراحة 5 دقائق" else "Take 5-min break"
                setTextColor(0xFFD1D5DB.toInt())
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(13), dp(20), dp(13))
                background = GradientDrawable().apply {
                    cornerRadius = dp(100).toFloat()
                    setColor(0x18FFFFFF)
                    setStroke(dp(1), 0x33FFFFFF)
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

        val openAppButton = TextView(context).apply {
            text = if (isArabic) "افتح Focus Flow" else "Open Focus Flow"
            setTextColor(0xFFE5E7EB.toInt())
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(8))
            setOnClickListener {
                runCatching {
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    context.startActivity(launchIntent)
                }
                dismissRunnable?.let { handler.removeCallbacks(it) }
                val r = Runnable { dismiss() }
                dismissRunnable = r
                handler.postDelayed(r, 320L)
            }
        }
        container.addView(openAppButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })

        val footerView = TextView(context).apply {
            text = if (isArabic) "محظور بواسطة Focus Flow" else "Blocked by Focus Flow"
            setTextColor(0xFF6B7280.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        }
        container.addView(footerView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(18) })

        root.addView(
            container,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        var layoutFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            layoutFlags = layoutFlags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            layoutFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = 48
            }
        }

        runCatching {
            windowManager.addView(root, params)
            currentOverlay = root
            currentBlockedPkg = decision.targetPackage
            root.animate().alpha(1f).setDuration(160L).start()
        }
    }

    fun dismiss() {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        dismissRunnable = null
        countdownRunnable?.let { handler.removeCallbacks(it) }
        countdownRunnable = null
        gemAnimator?.cancel()
        gemAnimator = null
        currentBlockedPkg = null
        val view = currentOverlay ?: return
        currentOverlay = null
        runCatching { windowManager.removeViewImmediate(view) }
    }

    private fun dismissAndGoHome() {
        // Trigger Home FIRST while overlay remains opaque, then remove overlay once transition settles
        onCloseAppAction()
        dismissRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable { dismiss() }
        dismissRunnable = r
        handler.postDelayed(r, 260L)
    }

    private fun getSystemBarHeight(resourceName: String, fallbackPx: Int): Int {
        val id = context.resources.getIdentifier(resourceName, "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else fallbackPx
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
