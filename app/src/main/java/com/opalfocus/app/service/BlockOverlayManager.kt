package com.opalfocus.app.service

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
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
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
    private val onCloseAppAction: (isWebsiteBlock: Boolean, targetPackage: String, closedDomain: String?) -> Unit,
    private val onTakeBreakAction: (decision: BlockDecision.Blocked) -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var currentOverlay: View? = null
    private var currentBlockedPkg: String? = null
    private var currentBlockedDomain: String? = null
    private var isDismissing: Boolean = false
    private var dismissRunnable: Runnable? = null

    private var floatingPillView: View? = null
    private var floatingHideTargetView: View? = null
    private var floatingPillPkg: String? = null
    private var floatingPillStartMillis: Long = 0L
    private var floatingTickerRunnable: Runnable? = null

    fun canUseOverlay(): Boolean =
        Settings.canDrawOverlays(context) || context is android.accessibilityservice.AccessibilityService

    fun canUseApplicationOverlay(): Boolean = Settings.canDrawOverlays(context)

    fun isShowing(): Boolean = currentOverlay != null

    fun isShowingFor(packageName: String, domainLabel: String? = null): Boolean =
        currentOverlay != null &&
            currentBlockedPkg == packageName &&
            currentBlockedDomain.orEmpty().equals(domainLabel.orEmpty(), ignoreCase = true)

    fun show(
        decision: BlockDecision.Blocked,
        appLabel: String,
        isArabic: Boolean,
        isActiveSession: Boolean,
        savedMinutesToday: Int,
        blockedAttemptsToday: Int,
        hasPinLock: Boolean = false
    ) {
        dismissFloatingPill()
        dismiss()
        isDismissing = false

        val isWebsiteBlock = !decision.customTargetLabel.isNullOrBlank()
        val blockedDomain = decision.customTargetLabel
        val root = object : FrameLayout(context) {
            private var backCallback: Any? = null

            override fun onAttachedToWindow() {
                super.onAttachedToWindow()
                requestFocus()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val cb = android.window.OnBackInvokedCallback {
                        dismissAndGoHome(isWebsiteBlock, decision.targetPackage, blockedDomain)
                    }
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
                        dismissAndGoHome(isWebsiteBlock, decision.targetPackage, blockedDomain)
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
            alpha = 0f
            setBackgroundColor(Color.BLACK)
        }

        // Full-bleed atmospheric obsidian rock background matching Opal's serene shield screen
        val bgImageView = ImageView(context).apply {
            setImageResource(R.drawable.bg_block_shield)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        root.addView(
            bgImageView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val scrimView = View(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    0x24000000,
                    0x7A000000,
                    0x7A000000,
                    0x30000000
                )
            )
        }
        root.addView(
            scrimView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val statusBarPad = getSystemBarHeight("status_bar_height", dp(28))
        val navBarPad = getSystemBarHeight("navigation_bar_height", dp(24))

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), statusBarPad + dp(16), dp(28), navBarPad + dp(14))
        }

        // Top breathing room over rocky upper ridge
        container.addView(View(context), LinearLayout.LayoutParams(1, 0, 0.85f))

        // Clean Focus Flow header emblem + wordmark (matching Opal's serene wordmark placement)
        val brandRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val opalLogoView = ImageView(context).apply {
            setImageResource(R.drawable.ic_focus_flow_launcher)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF000000.toInt())
                setStroke(dp(1), 0x44FFFFFF)
            }
            clipToOutline = true
        }
        brandRow.addView(opalLogoView, LinearLayout.LayoutParams(dp(42), dp(42)))

        val brandWordmark = TextView(context).apply {
            text = "Focus Flow"
            setTextColor(0xFFF3F4F6.toInt())
            textSize = 31f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), 0, 0, 0)
        }
        brandRow.addView(brandWordmark)
        container.addView(
            brandRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(24) }
        )

        val isStrict = decision.difficulty == DifficultyLevel.DEEP_FOCUS || decision.isSettingsGuard

        // Minimalist 2-line headline: "$appLabel Was Blocked by Focus Flow"
        val titleView = TextView(context).apply {
            text = when {
                isArabic && decision.isSettingsGuard -> "حماية $appLabel بواسطة\nFocus Flow"
                isArabic -> "تم حظر $appLabel بواسطة\nFocus Flow"
                decision.isSettingsGuard -> "$appLabel Protected by\nFocus Flow"
                else -> "$appLabel Was Blocked by\nFocus Flow"
            }
            setTextColor(Color.WHITE)
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1.0f)
        }
        container.addView(titleView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(18) })

        val guideLine1 = TextView(context).apply {
            text = if (isArabic) {
                "لإلغاء الحظر، افتح Focus Flow ← تطبيقاتي."
            } else {
                "To unblock this app, open Focus Flow -> My apps."
            }
            setTextColor(0xFFB8C0CC.toInt())
            textSize = 14.5f
            gravity = Gravity.CENTER
        }
        container.addView(guideLine1, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(14) })

        val guideLine2 = TextView(context).apply {
            text = if (isArabic) {
                "في المتوسط، يقلل مستخدمو Focus Flow\nوقت الشاشة بنسبة 30%."
            } else {
                "On average, people using Focus Flow\nreduce their screen time by 30%."
            }
            setTextColor(0xFFB8C0CC.toInt())
            textSize = 14.5f
            setLineSpacing(dp(3).toFloat(), 1.0f)
            gravity = Gravity.CENTER
        }
        container.addView(guideLine2, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Generous dark open void in center matching Opal's tranquil breathing space
        container.addView(View(context), LinearLayout.LayoutParams(1, 0, 1.25f))

        // Primary Pure White Capsule Button: "Close [AppName]"
        val closeButton = TextView(context).apply {
            text = when {
                isArabic && decision.isSettingsGuard -> "إغلاق الإعدادات"
                isArabic -> "إغلاق $appLabel"
                decision.isSettingsGuard -> "Close Settings"
                else -> "Close $appLabel"
            }
            setTextColor(0xFF060910.toInt())
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(16), dp(24), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(100).toFloat()
                setColor(Color.WHITE)
            }
            setOnClickListener {
                isEnabled = false
                dismissAndGoHome(isWebsiteBlock, decision.targetPackage, blockedDomain)
            }
        }
        container.addView(closeButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val openAppButton = TextView(context).apply {
            text = if (isArabic) "افتح Focus Flow" else "Open Focus Flow"
            setTextColor(0xFFF3F4F6.toInt())
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(16), dp(18), dp(8))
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
        ).apply { topMargin = dp(4) })

        if (isStrict) {
            val lockNote = TextView(context).apply {
                text = if (isArabic) {
                    "الوضع الصارم مُفعّل"
                } else {
                    "Hard mode active"
                }
                setTextColor(0xFF94A3B8.toInt())
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(2))
            }
            container.addView(lockNote)
        } else if (hasPinLock) {
            val pinNote = TextView(context).apply {
                text = if (isArabic) {
                    "الحماية برمز PIN نشطة"
                } else {
                    "PIN lock active"
                }
                setTextColor(0xFF94A3B8.toInt())
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(2))
            }
            container.addView(pinNote)
        } else {
            val breakButton = TextView(context).apply {
                text = if (isArabic) "استراحة 5 دقائق" else "Take 5-min break"
                setTextColor(0xFFD1D5DB.toInt())
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(22), dp(10), dp(22), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(100).toFloat()
                    setColor(0x18FFFFFF)
                    setStroke(dp(1), 0x2EFFFFFF)
                }
                setOnClickListener {
                    isEnabled = false
                    // Mutate repository break/snooze timestamp BEFORE dismissing overlay so Android's
                    // immediate window-change event beneath the overlay sees the unlocked break state.
                    onTakeBreakAction(decision)
                    dismiss()
                }
            }
            container.addView(breakButton, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) })
        }

        val footerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val footerPrefix = TextView(context).apply {
            text = if (isArabic) "محظور بواسطة " else "Blocked by "
            setTextColor(0xFF8E9299.toInt())
            textSize = 12f
        }
        val footerLogo = ImageView(context).apply {
            setImageResource(R.drawable.ic_focus_flow_launcher)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF000000.toInt())
            }
            clipToOutline = true
        }
        val footerSuffix = TextView(context).apply {
            text = " Focus Flow"
            setTextColor(0xFF8E9299.toInt())
            textSize = 12f
        }
        footerRow.addView(footerPrefix)
        footerRow.addView(footerLogo, LinearLayout.LayoutParams(dp(14), dp(14)))
        footerRow.addView(footerSuffix)

        container.addView(footerRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(16) })

        root.addView(
            container,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        var layoutFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            layoutFlags = layoutFlags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        }

        val windowType = if (context is android.accessibilityservice.AccessibilityService && !Settings.canDrawOverlays(context)) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else if (Settings.canDrawOverlays(context)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else if (context is android.accessibilityservice.AccessibilityService) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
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
            currentBlockedDomain = blockedDomain
            root.animate().alpha(1f).setDuration(120L).start()
        }
    }

    fun dismiss() {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        dismissRunnable = null
        isDismissing = false
        currentBlockedPkg = null
        currentBlockedDomain = null
        val view = currentOverlay ?: return
        currentOverlay = null
        runCatching { windowManager.removeViewImmediate(view) }
    }

    private fun dismissAndGoHome(
        isWebsiteBlock: Boolean,
        targetPackage: String,
        closedDomain: String?
    ) {
        if (isDismissing) return
        isDismissing = true
        // Trigger Back (browser) or Home (app) + close-suppression window FIRST while overlay stays opaque
        onCloseAppAction(isWebsiteBlock, targetPackage, closedDomain)
        dismissRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable { dismiss() }
        dismissRunnable = r
        handler.postDelayed(r, 340L)
    }

    /**
     * Exact Opal "Autofocus Overlay" draggable session pill (e.g. [◆ 1:08] with "Drag here to hide" target).
     */
    fun showFloatingPill(
        packageName: String,
        isArabic: Boolean,
        countdownSeconds: Long = 300L,
        countUpMode: Boolean = false,
        onHideForSession: (String) -> Unit
    ) {
        if (!canUseOverlay() || currentOverlay != null) return
        if (floatingPillView != null && floatingPillPkg == packageName) return
        dismissFloatingPill()

        val dm = context.resources.displayMetrics
        val screenW = dm.widthPixels
        val screenH = dm.heightPixels
        val statusPad = getSystemBarHeight("status_bar_height", dp(28))

        val pillParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = statusPad + dp(10)
        }

        val pillRoot = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11), dp(6), dp(13), dp(6))
            elevation = dp(8).toFloat()
            background = GradientDrawable().apply {
                cornerRadius = dp(50).toFloat()
                setColor(0xEB1D2126.toInt())
                setStroke(dp(1), 0x38FFFFFF)
            }
        }

        val iconView = ImageView(context).apply {
            setImageResource(R.drawable.ic_focus_flow_launcher)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF000000.toInt())
            }
            clipToOutline = true
        }
        pillRoot.addView(iconView, LinearLayout.LayoutParams(dp(19), dp(19)).apply {
            marginEnd = dp(7)
        })

        val initialDisplaySec = if (countUpMode) 0L else countdownSeconds.coerceAtLeast(1L)
        val mInit = initialDisplaySec / 60L
        val sInit = initialDisplaySec % 60L
        val timeText = TextView(context).apply {
            text = String.format(Locale.US, "%d:%02d", mInit, sInit)
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
        }
        pillRoot.addView(timeText)

        var downRawX = 0f
        var downRawY = 0f
        var startParamX = 0
        var startParamY = 0
        var hidePromptShown = false

        fun showHideZoneOverlay(highlighted: Boolean) {
            if (floatingHideTargetView != null) {
                val circle = floatingHideTargetView?.findViewWithTag<View>("hideCircle")
                circle?.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (highlighted) 0xFF334155.toInt() else 0xD814171B.toInt())
                    setStroke(dp(if (highlighted) 2 else 1), if (highlighted) 0xCCFFFFFF.toInt() else 0x55FFFFFF)
                }
                return
            }
            val dropScrim = FrameLayout(context).apply {
                setBackgroundColor(0x66000000)
            }
            val dropCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            val circleBtn = TextView(context).apply {
                tag = "hideCircle"
                text = "✕"
                setTextColor(Color.WHITE)
                textSize = 18f
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xD814171B.toInt())
                    setStroke(dp(1), 0x55FFFFFF)
                }
            }
            val hintLabel = TextView(context).apply {
                text = if (isArabic) "اسحب هنا للإخفاء" else "Drag here to hide"
                setTextColor(Color.WHITE)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            }
            dropCol.addView(circleBtn, LinearLayout.LayoutParams(dp(56), dp(56)))
            dropCol.addView(hintLabel)
            dropScrim.addView(
                dropCol,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                ).apply { bottomMargin = getSystemBarHeight("navigation_bar_height", dp(24)) + dp(28) }
            )
            val scrimParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            runCatching {
                windowManager.addView(dropScrim, scrimParams)
                floatingHideTargetView = dropScrim
            }
        }

        fun removeHideZoneOverlay() {
            val scrim = floatingHideTargetView ?: return
            floatingHideTargetView = null
            runCatching { windowManager.removeViewImmediate(scrim) }
        }

        pillRoot.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startParamX = pillParams.x
                    startParamY = pillParams.y
                    hidePromptShown = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downRawX).toInt()
                    val dy = (ev.rawY - downRawY).toInt()
                    if (!hidePromptShown && (kotlin.math.abs(dx) > dp(6) || kotlin.math.abs(dy) > dp(6))) {
                        hidePromptShown = true
                    }
                    pillParams.x = (startParamX + dx).coerceIn(dp(8), (screenW - dp(96)).coerceAtLeast(dp(8)))
                    pillParams.y = (startParamY + dy).coerceIn(statusPad + dp(4), (screenH - dp(72)).coerceAtLeast(statusPad + dp(4)))
                    runCatching { windowManager.updateViewLayout(pillRoot, pillParams) }
                    if (hidePromptShown) {
                        val inHideZone = ev.rawY >= screenH * 0.78f
                        showHideZoneOverlay(inHideZone)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val droppedInHideZone = hidePromptShown && ev.rawY >= screenH * 0.78f
                    removeHideZoneOverlay()
                    if (droppedInHideZone) {
                        val hiddenPkg = floatingPillPkg
                        dismissFloatingPill()
                        if (hiddenPkg != null) onHideForSession(hiddenPkg)
                    } else if (hidePromptShown) {
                        val snapRight = (pillParams.x + pillRoot.width / 2) > (screenW / 2)
                        pillParams.x = if (snapRight) (screenW - pillRoot.width - dp(14)).coerceAtLeast(dp(14)) else dp(14)
                        runCatching { windowManager.updateViewLayout(pillRoot, pillParams) }
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(pillRoot, pillParams)
            floatingPillView = pillRoot
            floatingPillPkg = packageName
            val pillStartMs = System.currentTimeMillis()
            floatingPillStartMillis = pillStartMs
            val targetEndMillis = pillStartMs + initialDisplaySec * 1000L
            val ticker = object : Runnable {
                override fun run() {
                    if (floatingPillView == null) return
                    val nowMs = System.currentTimeMillis()
                    val displaySec = if (countUpMode) {
                        ((nowMs - pillStartMs) / 1000L).coerceAtLeast(0L)
                    } else {
                        ((targetEndMillis - nowMs) / 1000L).coerceAtLeast(0L)
                    }
                    val h = displaySec / 3600L
                    val m = (displaySec % 3600L) / 60L
                    val sec = displaySec % 60L
                    timeText.text = if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
                    else String.format(Locale.US, "%d:%02d", m, sec)
                    if (countUpMode || displaySec > 0L) {
                        handler.postDelayed(this, 1000L)
                    }
                }
            }
            floatingTickerRunnable = ticker
            handler.post(ticker)
        }
    }

    fun dismissFloatingPill() {
        floatingTickerRunnable?.let { handler.removeCallbacks(it) }
        floatingTickerRunnable = null
        floatingPillPkg = null
        floatingHideTargetView?.let { scrim ->
            floatingHideTargetView = null
            runCatching { windowManager.removeViewImmediate(scrim) }
        }
        val pill = floatingPillView ?: return
        floatingPillView = null
        runCatching { windowManager.removeViewImmediate(pill) }
    }

    private fun getSystemBarHeight(resourceName: String, fallbackPx: Int): Int {
        val id = context.resources.getIdentifier(resourceName, "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else fallbackPx
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
