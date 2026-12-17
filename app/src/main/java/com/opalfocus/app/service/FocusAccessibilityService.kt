package com.opalfocus.app.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import com.opalfocus.app.data.usage.UsageStatsHelper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Telephony
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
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
 * - Responds instantaneously on TYPE_WINDOW_STATE_CHANGED & TYPE_WINDOWS_CHANGED (zero polling, 0ms timeout).
 * - Immediately ignores events when screen is off (`PowerManager.isInteractive == false`).
 * - Resolves stub/host activities like Google Gemini (`com.google.android.apps.bard` running inside
 *   `com.google.android.googlequicksearchbox`) so blocking Gemini works reliably on Xiaomi/Android.
 * - Executes GLOBAL_ACTION_HOME + launcher fallback BEFORE dismissing overlay so blocked apps never flash back.
 */
class FocusAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var activeLimitTimerRunnable: Runnable? = null
    private var browserRecheckRunnable: Runnable? = null
    private var breakExpiryRunnable: Runnable? = null
    private var lastBlockedPkg: String? = null
    private var lastBlockedTimestamp: Long = 0L
    private var closedDismissTargetPkg: String? = null
    private var closedDismissDomain: String? = null
    private var closedDismissUntilMs: Long = 0L
    private var lastForegroundPkg: String? = null
    private var lastBrowserCheckTimestamp: Long = 0L
    private var lastGeminiTrampolineAt: Long = 0L
    private var cachedExemptPackages: Set<String> = emptySet()
    private val hiddenPillPackagesThisVisit = HashSet<String>()
    private var lastLiveTransitionAt: Long = 0L

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val app = applicationContext as OpalFocusApp
        if (!app.repository.protectionConfig.value.autofocusOverlayEnabled && ::overlayManager.isInitialized) {
            handler.post { overlayManager.dismissFloatingPill() }
        }
    }

    private lateinit var overlayManager: BlockOverlayManager

    private val powerManager by lazy {
        getSystemService(Context.POWER_SERVICE) as PowerManager
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                cancelPendingLimitCheck()
                cancelPendingBreakExpiryCheck()
                hiddenPillPackagesThisVisit.clear()
                if (::overlayManager.isInitialized) {
                    overlayManager.dismissFloatingPill()
                    overlayManager.dismiss()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        ServiceStatusMonitor.markConnected()
        BrowserRegistry.ensureLoaded(this)
        val app = applicationContext as OpalFocusApp
        overlayManager = BlockOverlayManager(
            context = this,
            onCloseAppAction = { isWebsiteBlock, targetPkg, closedDomain ->
                val dismissNow = System.currentTimeMillis()
                closedDismissTargetPkg = targetPkg
                closedDismissDomain = if (isWebsiteBlock) closedDomain?.lowercase() else null
                closedDismissUntilMs = dismissNow + 1400L
                lastBlockedPkg = null
                cancelPendingLimitCheck()
                browserRecheckRunnable?.let { handler.removeCallbacks(it) }
                browserRecheckRunnable = null

                if (isWebsiteBlock) {
                    // Navigate back INSIDE Chrome/Brave without kicking the user out of the browser.
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    handler.postDelayed({
                        if (!powerManager.isInteractive) return@postDelayed
                        val latestRoot = rootInActiveWindow ?: return@postDelayed
                        val latestPkg = latestRoot.packageName?.toString().orEmpty()
                        if (latestPkg == targetPkg) {
                            val detection = BrowserUrlDetector.extractCandidates(
                                context = this,
                                browserPkg = latestPkg,
                                eventSource = null,
                                rootNode = latestRoot,
                                windows = runCatching { windows }.getOrDefault(emptyList())
                            )
                            val cfg = app.repository.protectionConfig.value
                            val nowCheck = System.currentTimeMillis()
                            val stillBlocked = RuleEvaluator.evaluateWebsite(
                                browserPackage = latestPkg,
                                detectedCandidates = detection.candidates,
                                nowMillis = nowCheck,
                                activeSession = app.repository.activeSession.value,
                                schedules = app.repository.schedules.value,
                                appLimits = app.repository.appLimits.value,
                                blockExplicitSites = false,
                                neverAllowedDomains = app.repository.activeBlockedDomains(cfg.blockedDomains, nowCheck),
                                alwaysAllowedDomains = cfg.alwaysAllowedDomains
                            ) is BlockDecision.Blocked
                            if (stillBlocked) {
                                // Single-tab / desktop-shortcut case: open blank tab inside same browser cleanly
                                runCatching {
                                    startActivity(
                                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse("about:blank")).apply {
                                            setPackage(targetPkg)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            }
                        }
                    }, 180L)
                } else {
                    val wentHome = performGlobalAction(GLOBAL_ACTION_HOME)
                    if (!wentHome) {
                        runCatching {
                            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                            }
                            startActivity(homeIntent)
                        }
                    }
                }
            },
            onTakeBreakAction = { decision ->
                closedDismissTargetPkg = null
                closedDismissDomain = null
                closedDismissUntilMs = 0L
                cancelPendingLimitCheck()
                browserRecheckRunnable?.let { handler.removeCallbacks(it) }
                browserRecheckRunnable = null
                lastBlockedPkg = null
                val breakUntil = app.repository.grantBreakForTarget(
                    ruleName = decision.ruleName,
                    targetPackage = decision.targetPackage,
                    domain = decision.customTargetLabel,
                    minutes = 5
                )
                scheduleBreakExpiryRecheck(decision.targetPackage, breakUntil)
            }
        )
        refreshExemptPackages()
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenOffReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenOffReceiver, filter)
        }
        getSharedPreferences("opal_focus_prefs", Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(prefsListener)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!powerManager.isInteractive) return
        ServiceStatusMonitor.recordEventHeartbeat()

        val eventType = event.eventType
        val isWindowState = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val isWindowsChanged = eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        val activeRoot = rootInActiveWindow
        val rawPkg = if (isWindowsChanged) {
            activeRoot?.packageName?.toString()?.takeIf { it.isNotBlank() }
                ?: event.packageName?.toString()?.takeIf { it.isNotBlank() }
        } else {
            event.packageName?.toString()?.takeIf { it.isNotBlank() }
                ?: activeRoot?.packageName?.toString()?.takeIf { it.isNotBlank() }
        } ?: return

        val knownBrowser = rawPkg in WebBlocker.BROWSER_PACKAGES || BrowserRegistry.isKnownBrowser(this, rawPkg)
        val isBrowserContent = (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) && knownBrowser
        if (!isWindowState && !isWindowsChanged && !isBrowserContent) return

        // Own overlay / system bars / IME keyboards / transient dialogs must NOT reset pill or re-trigger block
        if (rawPkg == packageName || UsageStatsHelper.isTransientSystemOrImePackage(rawPkg)) {
            if (isWindowState && rawPkg == packageName) cancelPendingLimitCheck()
            return
        }

        val now = System.currentTimeMillis()
        // As soon as Android genuinely moves foreground to Launcher or another app, clear close-suppression
        // so re-opening the blocked app triggers the shield immediately (0ms delay).
        if (closedDismissTargetPkg != null && rawPkg != closedDismissTargetPkg) {
            closedDismissTargetPkg = null
            closedDismissDomain = null
            closedDismissUntilMs = 0L
        }

        if (cachedExemptPackages.isEmpty()) {
            refreshExemptPackages()
        }

        val app = applicationContext as OpalFocusApp
        val repo = app.repository
        val config = repo.protectionConfig.value

        val sessionSnapshot = repo.activeSession.value
        val schedulesSnapshot = repo.schedules.value
        val limitsSnapshot = repo.appLimits.value
        val anyWebsiteRuleActive = RuleEvaluator.hasAnyActiveWebsiteRule(
            nowMillis = now,
            activeSession = sessionSnapshot,
            schedules = schedulesSnapshot,
            neverAllowedDomains = repo.activeBlockedDomains(config.blockedDomains, now),
            blockExplicitSites = false,
            appLimits = limitsSnapshot
        )

        // Optional Layer 6: Block unsupported browsers while website rules are active
        if (config.blockUnsupportedBrowsers && anyWebsiteRuleActive && !knownBrowser) {
            val installedBrowsers = BrowserRegistry.getInstalledBrowserPackages(this)
            if (rawPkg in installedBrowsers) {
                performGlobalAction(GLOBAL_ACTION_HOME)
                triggerBlockScreen(
                    decision = BlockDecision.Blocked(
                        reasonTitle = "Unsupported Browser Blocked",
                        reasonSubtitle = "Unsupported browser blocked while website protection rules are active.",
                        ruleName = "Website Guard",
                        difficulty = DifficultyLevel.DEEP_FOCUS,
                        unlockAtMillis = 0L,
                        targetPackage = rawPkg
                    ),
                    recordAttempt = true
                )
                return
            }
        }

        // 0. Unified Website Blocker (Never Allowed, Adult Filter, Schedules, Sessions, Limits, Allow-Only)
        if (knownBrowser && anyWebsiteRuleActive) {
            val eventTexts = event.text.mapNotNull { it?.toString() }
            val clsName = event.className?.toString()
            fun inspectAndBlockBrowser(
                src: AccessibilityNodeInfo?,
                root: AccessibilityNodeInfo?,
                texts: List<String>,
                evalNow: Long = now,
                evalSession: com.opalfocus.app.domain.model.FocusSession? = sessionSnapshot,
                evalSchedules: List<com.opalfocus.app.domain.model.ScheduleRule> = schedulesSnapshot,
                evalLimits: List<com.opalfocus.app.domain.model.AppLimitRule> = limitsSnapshot
            ): Boolean {
                BrowserUrlDetector.debugDumpWindowIfDebug(eventType, rawPkg, root)
                val detection = BrowserUrlDetector.extractCandidates(
                    context = this,
                    browserPkg = rawPkg,
                    eventSource = src,
                    rootNode = root,
                    windows = runCatching { windows }.getOrDefault(emptyList()),
                    eventTexts = texts,
                    className = clsName
                )
                val latestCfg = repo.protectionConfig.value
                val webDecision = RuleEvaluator.evaluateWebsite(
                    browserPackage = rawPkg,
                    detectedCandidates = detection.candidates,
                    nowMillis = evalNow,
                    activeSession = evalSession,
                    schedules = evalSchedules,
                    appLimits = evalLimits,
                    blockExplicitSites = false,
                    neverAllowedDomains = repo.activeBlockedDomains(latestCfg.blockedDomains, evalNow),
                    alwaysAllowedDomains = latestCfg.alwaysAllowedDomains,
                    usageMinutesProvider = { repo.usageHelper.getTodayUsageMinutes(it) },
                    openCountProvider = { repo.usageHelper.getTodayOpenCount(it) },
                    openCountSinceProvider = { target, sinceMs ->
                        repo.usageHelper.getOpenCountSince(target, sinceMs, 0L)
                    }
                )
                if (webDecision is BlockDecision.Blocked) {
                    val suppressedWebsiteClose = closedDismissTargetPkg == rawPkg &&
                        evalNow < closedDismissUntilMs &&
                        closedDismissDomain != null &&
                        webDecision.customTargetLabel?.lowercase() == closedDismissDomain
                    if (!suppressedWebsiteClose) {
                        triggerBlockScreen(decision = webDecision, recordAttempt = true)
                        return true
                    }
                    return false
                } else if (closedDismissTargetPkg == rawPkg && closedDismissDomain != null && detection.candidates.isNotEmpty()) {
                    // Browser successfully navigated back to a non-blocked URL / about:blank
                    closedDismissTargetPkg = null
                    closedDismissDomain = null
                    closedDismissUntilMs = 0L
                }
                return false
            }

            if (isWindowState || isWindowsChanged || (now - lastBrowserCheckTimestamp) >= 180L) {
                lastBrowserCheckTimestamp = now
                if (inspectAndBlockBrowser(event.source, activeRoot, eventTexts)) {
                    browserRecheckRunnable?.let { handler.removeCallbacks(it) }
                    return
                }
                // Schedule one deferred re-check after 220ms using FRESH repository snapshots
                if (isWindowState || isWindowsChanged) {
                    browserRecheckRunnable?.let { handler.removeCallbacks(it) }
                    val delayedCheck = Runnable {
                        if (!powerManager.isInteractive) return@Runnable
                        val latestRoot = rootInActiveWindow ?: return@Runnable
                        val latestPkg = latestRoot.packageName?.toString().orEmpty()
                        if (latestPkg in WebBlocker.BROWSER_PACKAGES || BrowserRegistry.isKnownBrowser(this, latestPkg)) {
                            inspectAndBlockBrowser(
                                src = null,
                                root = latestRoot,
                                texts = emptyList(),
                                evalNow = System.currentTimeMillis(),
                                evalSession = repo.activeSession.value,
                                evalSchedules = repo.schedules.value,
                                evalLimits = repo.appLimits.value
                            )
                        }
                    }
                    browserRecheckRunnable = delayedCheck
                    handler.postDelayed(delayedCheck, 220L)
                }
            }
        }

        if (!isWindowState && !isWindowsChanged) return

        // Resolve stub/host packages (e.g., Gemini icon `bard` delegating to `googlequicksearchbox`)
        val pkg = resolveTargetPackage(
            rawPackage = rawPkg,
            className = event.className?.toString(),
            nowMillis = now,
            rootNode = activeRoot
        )

        // Ignore trailing exit-transition window events for the exact app whose Close button was just tapped
        if (closedDismissTargetPkg == pkg && closedDismissDomain == null && now < closedDismissUntilMs) {
            return
        }

        // If our overlay is already up for this exact app, skip teardown/rebuild to prevent flicker
        if (::overlayManager.isInitialized && overlayManager.isShowingFor(pkg)) {
            return
        }

        repo.checkAndExpireSessionIfNeeded()
        val session = repo.activeSession.value
        val schedules = repo.schedules.value
        val limits = repo.appLimits.value

        // 1. Settings & Anti-Uninstall Guard (only during active Hard Mode or Always-On Shield)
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
            lastLiveTransitionAt = now
            repo.usageHelper.invalidateCache()
        }

        val alwaysAllowedPkgs = repo.appGroups.value
            .firstOrNull { it.id == "group_always_allowed" }
            ?.packages
            .orEmpty()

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
            exemptPackages = cachedExemptPackages,
            neverAllowedPackages = emptySet(),
            alwaysAllowedPackages = alwaysAllowedPkgs,
            openCountSinceProvider = { target, sinceMs ->
                if (needsUsageCheck) {
                    repo.usageHelper.getOpenCountSince(
                        packageName = target,
                        sinceMillis = sinceMs,
                        currentTransitionAtMillis = if (switchedIntoLimitedApp && target == pkg) now else 0L
                    )
                } else 0
            }
        )

        when (decision) {
            is BlockDecision.Blocked -> {
                cancelPendingLimitCheck()
                triggerBlockScreen(decision, recordAttempt = true)
            }
            BlockDecision.Allowed -> {
                scheduleSingleLimitExpirationIfNeeded(pkg)
                updateAutofocusFloatingPill(pkg, alwaysAllowedPkgs)
            }
        }
    }

    private fun updateAutofocusFloatingPill(pkg: String, alwaysAllowedPkgs: Set<String>) {
        if (!::overlayManager.isInitialized) return
        val app = applicationContext as OpalFocusApp
        val repo = app.repository
        val config = repo.protectionConfig.value
        if (!config.autofocusOverlayEnabled || !overlayManager.canUseOverlay()) {
            overlayManager.dismissFloatingPill()
            return
        }
        val distractingPkgs = repo.appGroups.value
            .firstOrNull { it.id == "group_social" }
            ?.packages
            .orEmpty()
        val isDistracting = pkg in distractingPkgs &&
            pkg !in alwaysAllowedPkgs &&
            pkg !in cachedExemptPackages

        if (!isDistracting) {
            overlayManager.dismissFloatingPill()
            hiddenPillPackagesThisVisit.removeAll { it != pkg }
            return
        }
        if (pkg in hiddenPillPackagesThisVisit) {
            return
        }
        val isArabic = repo.appLanguage.value == AppLanguage.AR
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val isoDay = RuleEvaluator.calendarDayToIso(cal.get(java.util.Calendar.DAY_OF_WEEK))
        val activeSess = repo.activeSession.value
        val activeBreakLeftSec = activeSess
            ?.takeIf {
                it.isActive && now < it.breakEndMillis && now < it.endTimeMillis &&
                    (it.blockMode == com.opalfocus.app.domain.model.BlockMode.ALLOW_ONLY || pkg in it.targetPackages)
            }
            ?.let { ((it.breakEndMillis - now) / 1000L).coerceAtLeast(1L) }

        val activeSnoozedSchedSec = repo.schedules.value
            .filter {
                it.isEnabled && now < it.snoozedUntilMillis && isoDay in it.daysOfWeek &&
                    (it.blockMode == com.opalfocus.app.domain.model.BlockMode.ALLOW_ONLY || pkg in it.targetPackages)
            }
            .minOfOrNull { ((it.snoozedUntilMillis - now) / 1000L).coerceAtLeast(1L) }

        val matchingLimitSec = repo.appLimits.value.filter {
            it.isEnabled && now >= it.snoozedUntilMillis && isoDay in it.daysOfWeek && pkg in it.targetPackages
        }.mapNotNull { lim ->
            when {
                lim.dailyOpenLimit > 0 && lim.perOpenLimitMinutes > 0 -> lim.perOpenLimitMinutes * 60L
                lim.dailyTimeLimitMinutes > 0 -> {
                    val used = repo.usageHelper.getTodayUsageMinutes(pkg)
                    ((lim.dailyTimeLimitMinutes - used).coerceAtLeast(1)) * 60L
                }
                else -> null
            }
        }.minOrNull()

        val activeCountdownSec = listOfNotNull(activeBreakLeftSec, activeSnoozedSchedSec, matchingLimitSec).minOrNull()
        val isCountUp = activeCountdownSec == null
        overlayManager.showFloatingPill(
            packageName = pkg,
            isArabic = isArabic,
            countdownSeconds = activeCountdownSec ?: 0L,
            countUpMode = isCountUp
        ) { hiddenPkg ->
            hiddenPillPackagesThisVisit.add(hiddenPkg)
        }
    }

    private fun resolveTargetPackage(
        rawPackage: String,
        className: String?,
        nowMillis: Long,
        rootNode: AccessibilityNodeInfo?
    ): String {
        if (rawPackage == GEMINI_PKG) {
            lastGeminiTrampolineAt = nowMillis
            return GEMINI_PKG
        }
        if (rawPackage == GOOGLE_APP_PKG) {
            val clsLower = className?.lowercase().orEmpty()
            val classLooksLikeGemini = "robin" in clsLower ||
                "bard" in clsLower ||
                "gemini" in clsLower ||
                "opa" in clsLower ||
                "assistant" in clsLower
            val fromRecentTrampoline = (nowMillis - lastGeminiTrampolineAt) in 0..5000L
            if (classLooksLikeGemini || fromRecentTrampoline || nodeContainsGeminiMarker(rootNode)) {
                return GEMINI_PKG
            }
        }
        return rawPackage
    }

    private fun nodeContainsGeminiMarker(rootNode: AccessibilityNodeInfo?): Boolean {
        if (rootNode == null) return false
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(rootNode)
        var visited = 0
        while (stack.isNotEmpty() && visited < 24) {
            val node = stack.removeLast()
            visited++
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            if ("robin" in viewId || "gemini" in viewId || "bard" in viewId) return true
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let(stack::addLast)
            }
        }
        return false
    }

    override fun onInterrupt() {
        cancelPendingLimitCheck()
        cancelPendingBreakExpiryCheck()
        browserRecheckRunnable?.let { handler.removeCallbacks(it) }
        if (::overlayManager.isInitialized) {
            overlayManager.dismissFloatingPill()
            overlayManager.dismiss()
        }
    }

    override fun onDestroy() {
        ServiceStatusMonitor.markDisconnected()
        cancelPendingLimitCheck()
        cancelPendingBreakExpiryCheck()
        browserRecheckRunnable?.let { handler.removeCallbacks(it) }
        if (::overlayManager.isInitialized) {
            overlayManager.dismissFloatingPill()
            overlayManager.dismiss()
        }
        runCatching { unregisterReceiver(screenOffReceiver) }
        runCatching {
            getSharedPreferences("opal_focus_prefs", Context.MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(prefsListener)
        }
        super.onDestroy()
    }

    private fun cancelPendingBreakExpiryCheck() {
        breakExpiryRunnable?.let { handler.removeCallbacks(it) }
        breakExpiryRunnable = null
    }

    /**
     * Zero-polling one-shot wakeup right when a 5-min break ends: if the user is still inside
     * [targetPackage], re-evaluate immediately so the shield locks again on time.
     */
    private fun scheduleBreakExpiryRecheck(targetPackage: String, breakUntilMillis: Long) {
        cancelPendingBreakExpiryCheck()
        val delayMs = (breakUntilMillis - System.currentTimeMillis()).coerceAtLeast(1000L) + 250L
        val runnable = Runnable {
            if (!powerManager.isInteractive) return@Runnable
            val fgPkg = rootInActiveWindow?.packageName?.toString() ?: lastForegroundPkg ?: return@Runnable
            if (targetPackage.isNotBlank() && fgPkg != targetPackage && lastForegroundPkg != targetPackage) return@Runnable

            val app = applicationContext as OpalFocusApp
            val repo = app.repository
            repo.checkAndExpireSessionIfNeeded()
            val alwaysAllowedPkgs = repo.appGroups.value
                .firstOrNull { it.id == "group_always_allowed" }
                ?.packages
                .orEmpty()
            val decision = RuleEvaluator.evaluatePackage(
                packageName = fgPkg,
                nowMillis = System.currentTimeMillis(),
                activeSession = repo.activeSession.value,
                schedules = repo.schedules.value,
                appLimits = repo.appLimits.value,
                usageMinutesProvider = { repo.usageHelper.getTodayUsageMinutes(it) },
                openCountProvider = { repo.usageHelper.getTodayOpenCount(it) },
                exemptPackages = cachedExemptPackages,
                neverAllowedPackages = emptySet(),
                alwaysAllowedPackages = alwaysAllowedPkgs
            )
            if (decision is BlockDecision.Blocked) {
                triggerBlockScreen(decision, recordAttempt = true)
            }
        }
        breakExpiryRunnable = runnable
        handler.postDelayed(runnable, delayMs)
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
        if (::overlayManager.isInitialized && overlayManager.isShowingFor(decision.targetPackage, decision.customTargetLabel)) {
            return
        }
        val isDuplicate = lastBlockedPkg == decision.targetPackage && (now - lastBlockedTimestamp) < 250L
        lastBlockedPkg = decision.targetPackage
        lastBlockedTimestamp = now

        val app = applicationContext as OpalFocusApp
        val repo = app.repository
        if (recordAttempt && !isDuplicate) {
            repo.recordBlockedAttempt()
        }

        val appLabel = when {
            !decision.customTargetLabel.isNullOrBlank() -> decision.customTargetLabel
            decision.isSettingsGuard -> "Settings"
            decision.targetPackage == GEMINI_PKG -> "Gemini"
            else -> repo.usageHelper.getAppLabel(decision.targetPackage)
        }
        val isArabic = repo.appLanguage.value == AppLanguage.AR
        val today = repo.todayStats.value
        val activeSess = repo.activeSession.value
        val isSession = activeSess != null && activeSess.isActive && now < activeSess.endTimeMillis

        val hasPinLock = !repo.protectionConfig.value.pinCode.isNullOrBlank()

        // Prefer instant edge-to-edge blurred WindowManager overlay
        if (::overlayManager.isInitialized && overlayManager.canUseOverlay()) {
            overlayManager.show(
                decision = decision,
                appLabel = appLabel,
                isArabic = isArabic,
                isActiveSession = isSession,
                savedMinutesToday = today.savedMinutes,
                blockedAttemptsToday = today.blockedAttempts,
                hasPinLock = hasPinLock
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

    companion object {
        private const val GEMINI_PKG = "com.google.android.apps.bard"
        private const val GOOGLE_APP_PKG = "com.google.android.googlequicksearchbox"
    }
}
