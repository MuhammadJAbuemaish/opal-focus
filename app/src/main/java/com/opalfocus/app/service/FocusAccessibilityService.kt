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
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.ui.blocker.BlockedActivity

/**
 * 100% Event-Driven Blocking Engine.
 *
 * Battery & Redmi/MIUI Optimization Design:
 * - Listens ONLY to TYPE_WINDOW_STATE_CHANGED (zero polling loops).
 * - Immediately ignores events when screen is off (`PowerManager.isInteractive == false`).
 * - Cancels any pending daily-limit timer on `ACTION_SCREEN_OFF` so screen-off never wakes CPU.
 * - Uses in-memory StateFlow snapshots from FocusRepository (zero DB reads per event).
 * - Only inspects accessibility window nodes when entering Settings/Installer packages.
 */
class FocusAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var activeLimitTimerRunnable: Runnable? = null
    private var lastBlockedPkg: String? = null
    private var lastBlockedTimestamp: Long = 0L
    private var lastForegroundPkg: String? = null
    private var cachedExemptPackages: Set<String> = emptySet()

    private val powerManager by lazy {
        getSystemService(Context.POWER_SERVICE) as PowerManager
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                cancelPendingLimitCheck()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        refreshExemptPackages()
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!powerManager.isInteractive) return

        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        // Always allow our own app and critical system UI
        if (pkg == packageName || pkg == "com.android.systemui" || pkg == "android") {
            cancelPendingLimitCheck()
            return
        }

        if (cachedExemptPackages.isEmpty()) {
            refreshExemptPackages()
        }

        val app = applicationContext as OpalFocusApp
        val repo = app.repository
        repo.checkAndExpireSessionIfNeeded()

        val now = System.currentTimeMillis()
        val session = repo.activeSession.value
        val schedules = repo.schedules.value
        val limits = repo.appLimits.value
        val config = repo.protectionConfig.value

        // 1. Settings & Anti-Uninstall Guard (only touches node tree inside Settings/Installer)
        if (pkg in SettingsGuard.MONITORED_PACKAGES) {
            val strictActive = RuleEvaluator.hasActiveStrictLock(now, session, schedules)
            val anyRuleActive = RuleEvaluator.hasAnyActiveRule(now, session, schedules)
            val inMaintenanceWindow = !strictActive && now < config.maintenanceUnlockUntilMillis

            val protectUninstall = !inMaintenanceWindow && (
                config.antiUninstallAlwaysOn ||
                    strictActive ||
                    (config.blockSettingsDuringActiveRules && anyRuleActive)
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
                    triggerBlockScreen(
                        decision = BlockDecision.Blocked(
                            reasonTitle = "Protection Guard Active",
                            reasonSubtitle = guardMatch.reason,
                            ruleName = "Anti-Uninstall & Settings Guard",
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

        // 2. Main App Blocking & Daily Limit Evaluation
        val needsUsageCheck = limits.any { it.isEnabled && pkg in it.targetPackages }
        val switchedIntoLimitedApp = needsUsageCheck && pkg != lastForegroundPkg
        lastForegroundPkg = pkg
        if (switchedIntoLimitedApp) {
            // Ensure Open Limit & Time Limit read fresh UsageEvents immediately on app entry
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
    }

    override fun onDestroy() {
        cancelPendingLimitCheck()
        runCatching { unregisterReceiver(screenOffReceiver) }
        super.onDestroy()
    }

    /**
     * Schedules a single timer ONLY while the user is actively viewing an app with a remaining
     * daily minute limit; cancelled immediately on app switch or screen off.
     */
    private fun scheduleSingleLimitExpirationIfNeeded(pkg: String) {
        cancelPendingLimitCheck()
        val app = applicationContext as OpalFocusApp
        val repo = app.repository
        val matchingLimits = repo.appLimits.value.filter {
            it.isEnabled && pkg in it.targetPackages && it.dailyTimeLimitMinutes > 0
        }
        if (matchingLimits.isEmpty()) return

        val usedMinutes = repo.usageHelper.getTodayUsageMinutes(pkg)
        val minRemainingMinutes = matchingLimits
            .map { (it.dailyTimeLimitMinutes - usedMinutes).coerceAtLeast(1) }
            .minOrNull() ?: return

        val runnable = Runnable {
            if (!powerManager.isInteractive) return@Runnable
            repo.usageHelper.invalidateCache()
            val refreshedUsed = repo.usageHelper.getTodayUsageMinutes(pkg)
            val violated = matchingLimits.firstOrNull { refreshedUsed >= it.dailyTimeLimitMinutes }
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
        handler.postDelayed(runnable, minRemainingMinutes * 60_000L)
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

        if (recordAttempt && !isDuplicate) {
            (applicationContext as OpalFocusApp).repository.recordBlockedAttempt()
        }

        performGlobalAction(GLOBAL_ACTION_HOME)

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

        // Default launcher must never be locked out
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName?.let { exempt.add(it) }

        // Default phone dialer for emergency safety
        val dialIntent = Intent(Intent.ACTION_DIAL)
        packageManager.resolveActivity(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName?.let { exempt.add(it) }

        // Default SMS app
        Telephony.Sms.getDefaultSmsPackage(this)?.let { exempt.add(it) }

        // Active keyboards / IMEs
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.enabledInputMethodList.forEach { exempt.add(it.packageName) }

        cachedExemptPackages = exempt
    }
}
