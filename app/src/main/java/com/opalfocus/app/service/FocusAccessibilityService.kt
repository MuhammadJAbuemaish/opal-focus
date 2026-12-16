package com.opalfocus.app.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Telephony
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.opalfocus.app.OpalFocusApp
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.AppLanguage
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.ui.blocker.BlockedActivity

/**
 * 100% Event-Driven Blocking Engine.
 *
 * Battery, MIUI/Redmi & Opal-parity Design:
 * - Listens ONLY to TYPE_WINDOW_STATE_CHANGED (zero polling loops).
 * - Immediately ignores events when screen is off (`PowerManager.isInteractive == false`).
 * - Cancels any pending daily-limit timer on `ACTION_SCREEN_OFF`.
 * - Renders instant WindowManager overlay directly over blocked apps (MIUI-safe, zero delay)
 *   and executes GLOBAL_ACTION_HOME only when user taps "Close [AppName]".
 * - Enforces Anti-Uninstall & Settings Guard strictly during Hard Mode (DEEP_FOCUS) or Always-On Guard,
 *   matching Opal's exact behavior (settings remain accessible when no Hard Mode lock is active).
 */
class FocusAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var activeLimitTimerRunnable: Runnable? = null
    private var lastBlockedPkg: String? = null
    private var lastBlockedTimestamp: Long = 0L
    private var lastForegroundPkg: String? = null
    private var lastBrowserCheckTimestamp: Long = 0L
    private var cachedExemptPackages: Set<String> = emptySet()

    private lateinit var overlayManager: BlockOverlayManager

    private val powerManager by lazy {
        getSystemService(Context.POWER_SERVICE) as PowerManager
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                cancelPendingLimitCheck()
                overlayManager.dismiss()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = applicationContext as OpalFocusApp
        overlayManager = BlockOverlayManager(
            context = this,
            onCloseAppAction = {
                performGlobalAction(GLOBAL_ACTION_HOME)
            },
            onTakeBreakAction = { ruleName, isSession ->
                if (isSession) {
                    app.repository.takeBreak(5)
                } else {
                    app.repository.snoozeSchedule(ruleName, 5)
                }
            }
        )
        refreshExemptPackages()
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        // Battery critical guard: ignore TYPE_WINDOW_CONTENT_CHANGED for all non-browser apps immediately
        val isWindowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val isBrowserContent = event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            pkg in WebBlocker.BROWSER_PACKAGES
        if (!isWindowChange && !isBrowserContent) return
        if (!powerManager.isInteractive) return

        // Always allow our own app and critical system UI
        if (pkg == packageName || pkg == "com.android.systemui" || pkg == "android") {
            if (isWindowChange) cancelPendingLimitCheck()
            return
        }

        if (cachedExemptPackages.isEmpty()) {
            refreshExemptPackages()
        }

        val app = applicationContext as OpalFocusApp
        val repo = app.repository
        val now = System.currentTimeMillis()
        val config = repo.protectionConfig.value

        // 0. Browser URL Blocker (Adult sites & custom blocked domains from "Never allowed")
        if (pkg in WebBlocker.BROWSER_PACKAGES &&
            (config.blockAdultWebsites || config.blockedDomains.isNotEmpty())
        ) {
            if (isWindowChange || (now - lastBrowserCheckTimestamp) >= 650L) {
                lastBrowserCheckTimestamp = now
                val urlText = WebBlocker.extractUrlBarText(rootInActiveWindow)
                val matched = WebBlocker.matchBlockedUrl(
                    urlText = urlText,
                    blockAdultWebsites = config.blockAdultWebsites,
                    customBlockedDomains = config.blockedDomains
                )
                if (matched != null) {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    triggerBlockScreen(
                        decision = BlockDecision.Blocked(
                            reasonTitle = "Website Blocked",
                            reasonSubtitle = "Blocked '$matched' via Never Allowed filter.",
                            ruleName = "Never Allowed",
                            difficulty = DifficultyLevel.DEEP_FOCUS,
                            unlockAtMillis = 0L,
                            targetPackage = pkg
                        ),
                        recordAttempt = true
                    )
                    return
                }
            }
        }

        if (!isWindowChange) return

        repo.checkAndExpireSessionIfNeeded()
        val session = repo.activeSession.value
        val schedules = repo.schedules.value
        val limits = repo.appLimits.value

        // Never-allowed permanently locked apps (24/7)
        if (pkg in config.neverAllowedPackages && pkg !in cachedExemptPackages) {
            cancelPendingLimitCheck()
            triggerBlockScreen(
                decision = BlockDecision.Blocked(
                    reasonTitle = "Never Allowed",
                    reasonSubtitle = "This app is permanently locked in your Never Allowed list.",
                    ruleName = "Never Allowed",
                    difficulty = DifficultyLevel.DEEP_FOCUS,
                    unlockAtMillis = 0L,
                    targetPackage = pkg
                ),
                recordAttempt = true
            )
            return
        }

        // 1. Settings & Anti-Uninstall Guard:
        // Matches Opal's exact behavior: strictly blocks uninstall/settings tampering ONLY when
        // Hard Mode (DEEP_FOCUS/TIMEOUT) is active or user explicitly enabled Always-On Guard.
        if (pkg in SettingsGuard.MONITORED_PACKAGES) {
            val strictActive = RuleEvaluator.hasActiveStrictLock(now, session, schedules)
            val inMaintenanceWindow = !strictActive && now < config.maintenanceUnlockUntilMillis

            val protectUninstall = !inMaintenanceWindow && (
                strictActive ||
                    (config.antiUninstallAlwaysOn && config.blockSettingsDuringActiveRules)
                )
            val protectClock = config.blockDateTimeTamper && strictActive

            if (protectUninstall || protectClock) {
                val tokens = SettingsGuard.extractWindowTokens(rootInActiveWindow)
                val guardMatch = SettingsGuard.inspectTokens(
                    packageName = pkg,
                    tokens = tokens,
                    protectUninstall = protectUninstall,
                    protectClock = protectClock
                )
                if (guardMatch.blocked) {
                    // Kick out of protected Settings immediately + show guard overlay
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    triggerBlockScreen(
                        decision = BlockDecision.Blocked(
                            reasonTitle = "Protection Guard Active",
                            reasonSubtitle = guardMatch.reason,
                            ruleName = "Hard Mode Shield",
                            difficulty = DifficultyLevel.DEEP_FOCUS,
                            unlockAtMillis = session?.endTimeMillis ?: 0L,
                            targetPackage = pkg,
                            isSettingsGuard = true
                        ),
                        recordAttempt = true
                    )
                    return
                }
            }
        }

        // 2. Main App Blocking & Daily Time/Open Limits
        val needsUsageCheck = limits.any { it.isEnabled && pkg in it.targetPackages }
        val switchedIntoLimitedApp = needsUsageCheck && pkg != lastForegroundPkg
        lastForegroundPkg = pkg
        if (switchedIntoLimitedApp) {
            repo.usageHelper.invalidateCache()
        }

        val decision = RuleEvaluator.evaluatePackage(
            packageName = pkg,
            nowMillis = now,
            activeSession = session,
            schedules = schedules,
            appLimits = limits,
            usageMinutesProvider = { target ->
                if (needsUsageCheck) repo.usageHelper.getTodayUsageMinutes(target) else 0
            },
            openCountProvider = { target ->
                if (needsUsageCheck) repo.usageHelper.getTodayOpenCount(target) else 0
            },
            exemptPackages = cachedExemptPackages
        )

        when (decision) {
            is BlockDecision.Blocked -> {
                cancelPendingLimitCheck()
                triggerBlockScreen(decision, recordAttempt = true)
            }
            BlockDecision.Allowed -> {
                scheduleSingleLimitExpirationIfNeeded(pkg)
            }
        }
    }

    override fun onInterrupt() {
        cancelPendingLimitCheck()
        if (::overlayManager.isInitialized) overlayManager.dismiss()
    }

    override fun onDestroy() {
        cancelPendingLimitCheck()
        if (::overlayManager.isInitialized) overlayManager.dismiss()
        runCatching { unregisterReceiver(screenOffReceiver) }
        super.onDestroy()
    }

    private fun scheduleSingleLimitExpirationIfNeeded(pkg: String) {
        cancelPendingLimitCheck()
        val app = applicationContext as OpalFocusApp
        val repo = app.repository
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val isoDay = RuleEvaluator.calendarDayToIso(cal.get(java.util.Calendar.DAY_OF_WEEK))
        val matchingLimits = repo.appLimits.value.filter {
            it.isEnabled &&
                now >= it.snoozedUntilMillis &&
                isoDay in it.daysOfWeek &&
                pkg in it.targetPackages &&
                (it.dailyTimeLimitMinutes > 0 || (it.dailyOpenLimit > 0 && it.perOpenLimitMinutes > 0))
        }
        if (matchingLimits.isEmpty()) return

        val usedMinutes = repo.usageHelper.getTodayUsageMinutes(pkg)
        var earliestMinutes = Int.MAX_VALUE
        var perOpenTriggerLimit: com.opalfocus.app.domain.model.AppLimitRule? = null

        for (limit in matchingLimits) {
            if (limit.dailyTimeLimitMinutes > 0) {
                val rem = (limit.dailyTimeLimitMinutes - usedMinutes).coerceAtLeast(1)
                if (rem < earliestMinutes) {
                    earliestMinutes = rem
                    perOpenTriggerLimit = null
                }
            }
            if (limit.dailyOpenLimit > 0 && limit.perOpenLimitMinutes > 0) {
                if (limit.perOpenLimitMinutes < earliestMinutes) {
                    earliestMinutes = limit.perOpenLimitMinutes
                    perOpenTriggerLimit = limit
                }
            }
        }
        if (earliestMinutes == Int.MAX_VALUE) return

        val runnable = Runnable {
            if (!powerManager.isInteractive || lastForegroundPkg != pkg) return@Runnable
            if (perOpenTriggerLimit != null) {
                triggerBlockScreen(
                    decision = BlockDecision.Blocked(
                        reasonTitle = "Open Limit Reached",
                        reasonSubtitle = "Time per open (${perOpenTriggerLimit.perOpenLimitMinutes}m) finished.",
                        ruleName = perOpenTriggerLimit.name,
                        difficulty = perOpenTriggerLimit.difficulty,
                        unlockAtMillis = RuleEvaluator.nextMidnightMillis(System.currentTimeMillis()),
                        targetPackage = pkg
                    ),
                    recordAttempt = true
                )
                return@Runnable
            }
            repo.usageHelper.invalidateCache()
            val refreshedUsed = repo.usageHelper.getTodayUsageMinutes(pkg)
            val violated = matchingLimits.firstOrNull {
                it.dailyTimeLimitMinutes > 0 && refreshedUsed >= it.dailyTimeLimitMinutes
            }
            if (violated != null) {
                triggerBlockScreen(
                    decision = BlockDecision.Blocked(
                        reasonTitle = "Daily Limit Reached",
                        reasonSubtitle = "Daily limit reached ($refreshedUsed / ${violated.dailyTimeLimitMinutes} min).",
                        ruleName = violated.name,
                        difficulty = violated.difficulty,
                        unlockAtMillis = RuleEvaluator.nextMidnightMillis(System.currentTimeMillis()),
                        targetPackage = pkg
                    ),
                    recordAttempt = true
                )
            }
        }
        activeLimitTimerRunnable = runnable
        handler.postDelayed(runnable, earliestMinutes * 60_000L)
    }

    private fun cancelPendingLimitCheck() {
        activeLimitTimerRunnable?.let { handler.removeCallbacks(it) }
        activeLimitTimerRunnable = null
    }

    private fun triggerBlockScreen(decision: BlockDecision.Blocked, recordAttempt: Boolean) {
        val now = System.currentTimeMillis()
        val isDuplicate = lastBlockedPkg == decision.targetPackage && (now - lastBlockedTimestamp) < 700L
        lastBlockedPkg = decision.targetPackage
        lastBlockedTimestamp = now

        val app = applicationContext as OpalFocusApp
        val repo = app.repository
        if (recordAttempt && !isDuplicate) {
            repo.recordBlockedAttempt()
        }

        val appLabel = if (decision.isSettingsGuard) {
            "Settings"
        } else {
            repo.usageHelper.getAppLabel(decision.targetPackage)
        }
        val isArabic = repo.appLanguage.value == AppLanguage.AR
        val today = repo.todayStats.value
        val activeSess = repo.activeSession.value
        val isSession = activeSess != null && activeSess.isActive && now < activeSess.endTimeMillis

        // Prefer instant WindowManager overlay (works reliably over Brave/WhatsApp on Redmi/MIUI)
        if (::overlayManager.isInitialized && overlayManager.canUseOverlay()) {
            overlayManager.show(
                decision = decision,
                appLabel = appLabel,
                isArabic = isArabic,
                isActiveSession = isSession,
                savedMinutesToday = today.savedMinutes,
                blockedAttemptsToday = today.blockedAttempts
            )
            return
        }

        // Fallback to BlockedActivity if overlay permission was not granted
        val intent = Intent(this, BlockedActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
            putExtra(BlockedActivity.EXTRA_REASON_TITLE, decision.reasonTitle)
            putExtra(BlockedActivity.EXTRA_REASON_SUBTITLE, decision.reasonSubtitle)
            putExtra(BlockedActivity.EXTRA_RULE_NAME, decision.ruleName)
            putExtra(BlockedActivity.EXTRA_DIFFICULTY, decision.difficulty.name)
            putExtra(BlockedActivity.EXTRA_UNLOCK_AT, decision.unlockAtMillis)
            putExtra(BlockedActivity.EXTRA_TARGET_PACKAGE, decision.targetPackage)
            putExtra(BlockedActivity.EXTRA_IS_SETTINGS_GUARD, decision.isSettingsGuard)
        }
        startActivity(intent)
    }

    private fun refreshExemptPackages() {
        val exempt = HashSet<String>()
        exempt.add(packageName)
        exempt.addAll(RuleEvaluator.CORE_SAFETY_EXEMPT)

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName?.let { exempt.add(it) }

        val dialIntent = Intent(Intent.ACTION_DIAL)
        packageManager.resolveActivity(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName?.let { exempt.add(it) }

        Telephony.Sms.getDefaultSmsPackage(this)?.let { exempt.add(it) }

        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.enabledInputMethodList.forEach { exempt.add(it.packageName) }

        cachedExemptPackages = exempt
    }
}
