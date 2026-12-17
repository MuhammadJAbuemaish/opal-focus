package com.opalfocus.app.domain.engine

import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.SavedSessionRule
import com.opalfocus.app.domain.model.ScheduleRule
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin rule evaluation engine (zero Android framework dependency, 100% unit-testable).
 */
object RuleEvaluator {

    const val MAX_SESSION_MINUTES = 14 * 1440 // Up to 14 days for Digital Detox presets

    /** Opal's exact progressive session durations: 5m steps -> 15m steps -> hours -> days (up to 14d). */
    val SESSION_DURATIONS_MINUTES: List<Int> = buildList {
        for (m in 5..55 step 5) add(m)
        for (m in 60..225 step 15) add(m)
        for (h in listOf(4, 5, 6, 7, 8, 9, 10, 12, 14, 16, 18, 20, 22)) add(h * 60)
        for (d in 1..12) add(d * 1440)
        add(14 * 1440)
    }

    /** Opal's exact Time Limit progression ("Time Allowed"): 5m up to 23h 55m (1435 min). */
    val TIME_LIMIT_MINUTES: List<Int> = buildList {
        for (m in 5..55 step 5) add(m)
        for (m in 60..225 step 15) add(m)
        for (h in 4..23) add(h * 60)
        add(23 * 60 + 55)
    }

    fun formatDurationLabel(minutes: Int, isArabic: Boolean = false): String {
        if (minutes >= 1440) {
            val days = minutes / 1440
            val remH = (minutes % 1440) / 60
            return when {
                remH > 0 -> if (isArabic) "${days}ي ${remH}س" else "${days}d ${remH}h"
                isArabic -> if (days == 1) "يوم" else "$days أيام"
                else -> if (days == 1) "1 day" else "$days days"
            }
        }
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> if (isArabic) "${h}س ${m}د" else "${h}h ${m}m"
            h > 0 -> if (isArabic) "${h}س" else if (h == 1) "1 hr" else "$h hrs"
            else -> if (isArabic) "${m}د" else "${m}m"
        }
    }

    /**
     * Critical OS, emergency, launcher, permission-dialog, and installer packages that
     * must NEVER be blocked by app rules or Allow-Only mode (Settings tampering is handled
     * separately and narrowly by SettingsGuard).
     */
    val CORE_SAFETY_EXEMPT = setOf(
        "android",
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.emergency",
        "com.android.settings",
        "com.miui.home",
        "com.miui.securitycenter",
        "com.miui.aod",
        "com.miui.notification",
        "com.xiaomi.xmsf",
        "com.google.android.gms",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller"
    )

    /**
     * Evaluates whether [packageName] should be blocked at [nowMillis].
     * Handles overlapping sessions, schedules, and limits deterministically by choosing
     * the strictest matching active block.
     */
    fun evaluatePackage(
        packageName: String,
        nowMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>,
        appLimits: List<AppLimitRule>,
        usageMinutesProvider: (String) -> Int,
        openCountProvider: (String) -> Int,
        exemptPackages: Set<String>,
        neverAllowedPackages: Set<String> = emptySet(),
        alwaysAllowedPackages: Set<String> = emptySet(),
        openCountSinceProvider: ((String, Long) -> Int)? = null
    ): BlockDecision {
        if (packageName in CORE_SAFETY_EXEMPT || packageName in exemptPackages) {
            return BlockDecision.Allowed
        }

        if (packageName in neverAllowedPackages) {
            return BlockDecision.Blocked(
                reasonTitle = "Never Allowed",
                reasonSubtitle = "This app is permanently locked in your Never Allowed list.",
                ruleName = "Never Allowed",
                difficulty = DifficultyLevel.DEEP_FOCUS,
                unlockAtMillis = 0L,
                targetPackage = packageName
            )
        }

        if (packageName in alwaysAllowedPackages) {
            return BlockDecision.Allowed
        }

        val candidates = mutableListOf<BlockDecision.Blocked>()

        // 1. Active Focus Session
        if (activeSession != null && activeSession.isActive && nowMillis < activeSession.endTimeMillis) {
            if (nowMillis >= activeSession.breakEndMillis) {
                val shouldBlock = when (activeSession.blockMode) {
                    BlockMode.BLOCK_LIST -> packageName in activeSession.targetPackages
                    BlockMode.ALLOW_ONLY ->
                        activeSession.targetPackages.isNotEmpty() && packageName !in activeSession.targetPackages
                }
                if (shouldBlock) {
                    candidates.add(
                        BlockDecision.Blocked(
                            reasonTitle = "Focus Session Active",
                            reasonSubtitle = if (activeSession.blockMode == BlockMode.ALLOW_ONLY) {
                                "Allow-Only Mode is active. Only essential apps are permitted."
                            } else {
                                "Stay locked in until your session ends."
                            },
                            ruleName = activeSession.name,
                            difficulty = activeSession.difficulty,
                            unlockAtMillis = activeSession.endTimeMillis,
                            targetPackage = packageName
                        )
                    )
                }
            }
        }

        // 2. Active Recurring Schedules (collect all matching overlapping schedules)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (isoDay == 1) 7 else isoDay - 1
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        for (schedule in schedules) {
            if (!schedule.isEnabled) continue
            if (nowMillis < schedule.snoozedUntilMillis) continue

            val windowEndMillis = activeScheduleEndMillis(schedule, cal, isoDay, prevIsoDay, minuteOfDay)
            if (windowEndMillis != null) {
                val shouldBlock = when (schedule.blockMode) {
                    BlockMode.BLOCK_LIST -> packageName in schedule.targetPackages
                    BlockMode.ALLOW_ONLY ->
                        schedule.targetPackages.isNotEmpty() && packageName !in schedule.targetPackages
                }
                if (shouldBlock) {
                    candidates.add(
                        BlockDecision.Blocked(
                            reasonTitle = "Scheduled Block Active",
                            reasonSubtitle = "Protected by your '${schedule.name}' schedule.",
                            ruleName = schedule.name,
                            difficulty = schedule.difficulty,
                            unlockAtMillis = windowEndMillis,
                            targetPackage = packageName
                        )
                    )
                }
            }
        }

        // 3. Daily App Limits (Time & Open Count, respecting daysOfWeek & snooze)
        for (limit in appLimits) {
            if (!limit.isEnabled) continue
            if (nowMillis < limit.snoozedUntilMillis) continue
            if (isoDay !in limit.daysOfWeek) continue
            if (packageName !in limit.targetPackages) continue

            val usedMinutes = usageMinutesProvider(packageName)
            val opensToday = if (limit.openBaselineMillis > 0L && openCountSinceProvider != null) {
                openCountSinceProvider(packageName, limit.openBaselineMillis)
            } else {
                openCountProvider(packageName)
            }

            val timeExceeded = limit.dailyTimeLimitMinutes > 0 && usedMinutes >= limit.dailyTimeLimitMinutes
            val opensExceeded = limit.dailyOpenLimit > 0 && opensToday > limit.dailyOpenLimit

            if (timeExceeded || opensExceeded) {
                val subtitle = when {
                    timeExceeded -> "Daily limit reached ($usedMinutes / ${limit.dailyTimeLimitMinutes} min)."
                    else -> "Daily open limit reached ($opensToday / ${limit.dailyOpenLimit} opens)."
                }
                val lockUntil = if (timeExceeded && limit.perOpenLimitMinutes > 0 && limit.dailyOpenLimit == 0) {
                    nowMillis + limit.perOpenLimitMinutes * 60_000L
                } else {
                    nextMidnightMillis(nowMillis)
                }
                candidates.add(
                    BlockDecision.Blocked(
                        reasonTitle = "Daily Limit Reached",
                        reasonSubtitle = subtitle,
                        ruleName = limit.name,
                        difficulty = limit.difficulty,
                        unlockAtMillis = lockUntil,
                        targetPackage = packageName
                    )
                )
            }
        }

        if (candidates.isEmpty()) return BlockDecision.Allowed

        // When multiple rules overlap on the same app, enforce the strictest difficulty & latest unlock
        return candidates.maxWith(
            compareBy<BlockDecision.Blocked> { it.difficulty.ordinal }
                .thenBy { it.unlockAtMillis }
        )
    }

    /**
     * Unified RuleEngine evaluation for Websites & Browsers:
     * Combines Never Allowed, Adult Filter override, Allow-Only mode, Active Focus Sessions,
     * Schedules, and App Limits cleanly with shared precedence.
     */
    fun evaluateWebsite(
        browserPackage: String,
        detectedCandidates: List<String>,
        nowMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>,
        appLimits: List<AppLimitRule>,
        blockExplicitSites: Boolean,
        neverAllowedDomains: Set<String>,
        alwaysAllowedDomains: Set<String> = emptySet(),
        usageMinutesProvider: (String) -> Int = { 0 },
        openCountProvider: (String) -> Int = { 0 },
        openCountSinceProvider: ((String, Long) -> Int)? = null
    ): BlockDecision {
        // 0. Always Allowed domains take highest priority so essential websites are never blocked
        if (alwaysAllowedDomains.isNotEmpty() &&
            DomainMatcher.findBlockedMatch(detectedCandidates, false, alwaysAllowedDomains) != null
        ) {
            return BlockDecision.Allowed
        }

        // 1. Custom distracting/blocked domains & explicit filter
        val neverMatch = DomainMatcher.findBlockedMatch(
            candidates = detectedCandidates,
            blockExplicitSites = blockExplicitSites,
            customBlockedDomains = neverAllowedDomains
        )
        if (neverMatch != null) {
            return BlockDecision.Blocked(
                reasonTitle = "Distracting Website",
                reasonSubtitle = "'$neverMatch' is blocked in your Distracting list.",
                ruleName = "Distracting",
                difficulty = DifficultyLevel.NORMAL,
                unlockAtMillis = 0L,
                targetPackage = browserPackage,
                customTargetLabel = neverMatch
            )
        }

        val candidates = mutableListOf<BlockDecision.Blocked>()

        // 2. Active Focus Session domains (or Allow-Only websites)
        if (activeSession != null && activeSession.isActive &&
            nowMillis < activeSession.endTimeMillis && nowMillis >= activeSession.breakEndMillis
        ) {
            if (activeSession.blockMode == BlockMode.ALLOW_ONLY && activeSession.targetDomains.isNotEmpty()) {
                val allowedHit = DomainMatcher.findBlockedMatch(detectedCandidates, false, activeSession.targetDomains)
                val hostLabel = DomainMatcher.extractHosts(detectedCandidates.firstOrNull()).firstOrNull()
                if (allowedHit == null && hostLabel != null) {
                    candidates.add(
                        BlockDecision.Blocked(
                            reasonTitle = "Allow-Only Website Filter",
                            reasonSubtitle = "Allow-Only Mode permits only essential websites during '${activeSession.name}'.",
                            ruleName = activeSession.name,
                            difficulty = activeSession.difficulty,
                            unlockAtMillis = activeSession.endTimeMillis,
                            targetPackage = browserPackage,
                            customTargetLabel = hostLabel
                        )
                    )
                }
            } else {
                val sessionDomains = DomainMatcher.effectiveDomains(
                    packages = activeSession.targetPackages,
                    explicitDomains = activeSession.targetDomains
                )
                if (sessionDomains.isNotEmpty()) {
                    val hit = DomainMatcher.findBlockedMatch(detectedCandidates, false, sessionDomains)
                    if (hit != null) {
                        candidates.add(
                            BlockDecision.Blocked(
                                reasonTitle = "Website Blocked in Session",
                                reasonSubtitle = "Blocked '$hit' until '${activeSession.name}' ends.",
                                ruleName = activeSession.name,
                                difficulty = activeSession.difficulty,
                                unlockAtMillis = activeSession.endTimeMillis,
                                targetPackage = browserPackage,
                                customTargetLabel = hit
                            )
                        )
                    }
                }
            }
        }

        // 3. Active Schedules with targetDomains or mapped app domains
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (isoDay == 1) 7 else isoDay - 1
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        for (schedule in schedules) {
            if (!schedule.isEnabled || nowMillis < schedule.snoozedUntilMillis) continue
            val scheduleDomains = if (schedule.blockMode == BlockMode.ALLOW_ONLY) {
                schedule.targetDomains
            } else {
                DomainMatcher.effectiveDomains(schedule.targetPackages, schedule.targetDomains)
            }
            if (scheduleDomains.isEmpty()) continue
            val windowEnd = activeScheduleEndMillis(schedule, cal, isoDay, prevIsoDay, minuteOfDay) ?: continue
            if (schedule.blockMode == BlockMode.ALLOW_ONLY) {
                val allowedHit = DomainMatcher.findBlockedMatch(detectedCandidates, false, scheduleDomains)
                val hostLabel = DomainMatcher.extractHosts(detectedCandidates.firstOrNull()).firstOrNull()
                if (allowedHit == null && hostLabel != null) {
                    candidates.add(
                        BlockDecision.Blocked(
                            reasonTitle = "Allow-Only Schedule Active",
                            reasonSubtitle = "Allow-Only schedule '${schedule.name}' permits only whitelisted domains.",
                            ruleName = schedule.name,
                            difficulty = schedule.difficulty,
                            unlockAtMillis = windowEnd,
                            targetPackage = browserPackage,
                            customTargetLabel = hostLabel
                        )
                    )
                }
            } else {
                val hit = DomainMatcher.findBlockedMatch(detectedCandidates, false, scheduleDomains)
                if (hit != null) {
                    candidates.add(
                        BlockDecision.Blocked(
                            reasonTitle = "Scheduled Website Block",
                            reasonSubtitle = "Protected by '${schedule.name}'.",
                            ruleName = schedule.name,
                            difficulty = schedule.difficulty,
                            unlockAtMillis = windowEnd,
                            targetPackage = browserPackage,
                            customTargetLabel = hit
                        )
                    )
                }
            }
        }

        // 4. App Limits covering explicit targetDomains OR mapped websites of limited apps
        for (limit in appLimits) {
            if (!limit.isEnabled || nowMillis < limit.snoozedUntilMillis || isoDay !in limit.daysOfWeek) continue
            val limitDomains = DomainMatcher.effectiveDomains(limit.targetPackages, limit.targetDomains)
            if (limitDomains.isEmpty()) continue
            val hit = DomainMatcher.findBlockedMatch(detectedCandidates, false, limitDomains) ?: continue

            val mappedPkgs = limit.targetPackages.filter { pkg ->
                val pkgDom = DomainMatcher.domainsForPackage(pkg)
                pkgDom.isNotEmpty() && DomainMatcher.findBlockedMatch(listOf(hit), false, pkgDom) != null
            }
            val pkgsToCheck = buildList {
                addAll(mappedPkgs)
                if (limit.targetDomains.isNotEmpty()) add(browserPackage)
            }.distinct()

            val exceeded = pkgsToCheck.any { targetPkg ->
                val used = usageMinutesProvider(targetPkg)
                val opens = if (limit.openBaselineMillis > 0L && openCountSinceProvider != null) {
                    openCountSinceProvider(targetPkg, limit.openBaselineMillis)
                } else {
                    openCountProvider(targetPkg)
                }
                (limit.dailyTimeLimitMinutes > 0 && used >= limit.dailyTimeLimitMinutes) ||
                    (limit.dailyOpenLimit > 0 && opens > limit.dailyOpenLimit)
            }
            if (exceeded) {
                candidates.add(
                    BlockDecision.Blocked(
                        reasonTitle = "Website Daily Limit",
                        reasonSubtitle = "Daily limit reached for '$hit'.",
                        ruleName = limit.name,
                        difficulty = limit.difficulty,
                        unlockAtMillis = nextMidnightMillis(nowMillis),
                        targetPackage = browserPackage,
                        customTargetLabel = hit
                    )
                )
            }
        }

        return candidates.maxWithOrNull(
            compareBy<BlockDecision.Blocked> { it.difficulty.ordinal }.thenBy { it.unlockAtMillis }
        ) ?: BlockDecision.Allowed
    }

    fun hasAnyActiveWebsiteRule(
        nowMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>,
        neverAllowedDomains: Set<String>,
        blockExplicitSites: Boolean,
        appLimits: List<AppLimitRule> = emptyList()
    ): Boolean {
        if (blockExplicitSites || neverAllowedDomains.isNotEmpty()) return true
        if (activeSession != null && activeSession.isActive && nowMillis < activeSession.endTimeMillis) {
            if (activeSession.blockMode == BlockMode.ALLOW_ONLY) return true
            if (DomainMatcher.effectiveDomains(activeSession.targetPackages, activeSession.targetDomains).isNotEmpty()) {
                return true
            }
        }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (isoDay == 1) 7 else isoDay - 1
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        if (schedules.any {
                if (!it.isEnabled || nowMillis < it.snoozedUntilMillis) return@any false
                if (activeScheduleEndMillis(it, cal, isoDay, prevIsoDay, minuteOfDay) == null) return@any false
                if (it.blockMode == BlockMode.ALLOW_ONLY) it.targetDomains.isNotEmpty()
                else DomainMatcher.effectiveDomains(it.targetPackages, it.targetDomains).isNotEmpty()
            }
        ) return true

        return appLimits.any {
            it.isEnabled &&
                nowMillis >= it.snoozedUntilMillis &&
                isoDay in it.daysOfWeek &&
                DomainMatcher.effectiveDomains(it.targetPackages, it.targetDomains).isNotEmpty()
        }
    }

    data class ActiveBlockedSummary(
        val packages: Set<String>,
        val domains: Set<String>
    )

    /**
     * Collects all apps and associated/explicit websites currently blocked by ANY active rule
     * (Session, Schedule, Time Limit, Open Limit) for the My Apps "Blocked apps" & "Blocked websites" UI.
     */
    fun collectActiveBlockedTargets(
        nowMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>,
        appLimits: List<AppLimitRule>,
        alwaysAllowedPackages: Set<String> = emptySet(),
        alwaysAllowedDomains: Set<String> = emptySet(),
        usageMinutesProvider: (String) -> Int = { 0 },
        openCountProvider: (String) -> Int = { 0 },
        openCountSinceProvider: ((String, Long) -> Int)? = null
    ): ActiveBlockedSummary {
        val packages = LinkedHashSet<String>()
        val domains = LinkedHashSet<String>()

        if (activeSession != null && activeSession.isActive &&
            nowMillis < activeSession.endTimeMillis && nowMillis >= activeSession.breakEndMillis
        ) {
            if (activeSession.blockMode == BlockMode.BLOCK_LIST) {
                packages.addAll(activeSession.targetPackages)
                domains.addAll(DomainMatcher.effectiveDomains(activeSession.targetPackages, activeSession.targetDomains))
            } else {
                domains.addAll(activeSession.targetDomains)
            }
        }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (isoDay == 1) 7 else isoDay - 1
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        for (sched in schedules) {
            if (!sched.isEnabled || nowMillis < sched.snoozedUntilMillis) continue
            if (activeScheduleEndMillis(sched, cal, isoDay, prevIsoDay, minuteOfDay) == null) continue
            if (sched.blockMode == BlockMode.BLOCK_LIST) {
                packages.addAll(sched.targetPackages)
                domains.addAll(DomainMatcher.effectiveDomains(sched.targetPackages, sched.targetDomains))
            } else {
                domains.addAll(sched.targetDomains)
            }
        }

        for (limit in appLimits) {
            if (!limit.isEnabled || nowMillis < limit.snoozedUntilMillis || isoDay !in limit.daysOfWeek) continue
            val violatedPkgs = limit.targetPackages.filter { pkg ->
                if (pkg in alwaysAllowedPackages) return@filter false
                val used = usageMinutesProvider(pkg)
                val opens = if (limit.openBaselineMillis > 0L && openCountSinceProvider != null) {
                    openCountSinceProvider(pkg, limit.openBaselineMillis)
                } else {
                    openCountProvider(pkg)
                }
                (limit.dailyTimeLimitMinutes > 0 && used >= limit.dailyTimeLimitMinutes) ||
                    (limit.dailyOpenLimit > 0 && opens > limit.dailyOpenLimit)
            }
            if (violatedPkgs.isNotEmpty()) {
                packages.addAll(violatedPkgs)
                domains.addAll(DomainMatcher.effectiveDomains(violatedPkgs, limit.targetDomains))
            }
        }

        packages.removeAll(alwaysAllowedPackages)
        val filteredDomains = domains.filterTo(LinkedHashSet()) { dom ->
            alwaysAllowedDomains.isEmpty() ||
                DomainMatcher.findBlockedMatch(listOf(dom), false, alwaysAllowedDomains) == null
        }
        return ActiveBlockedSummary(packages = packages, domains = filteredDomains)
    }

    data class BreakGrantPlan(
        val snoozeSession: Boolean,
        val scheduleIdsToSnooze: Set<String>,
        val appLimitIdsToSnooze: Set<String>,
        val breakUntilMillis: Long
    )

    private fun sessionMatchesTarget(
        session: FocusSession,
        targetPackage: String,
        targetDomain: String?
    ): Boolean {
        val pkgHit = targetPackage.isNotBlank() && when (session.blockMode) {
            BlockMode.BLOCK_LIST -> targetPackage in session.targetPackages
            BlockMode.ALLOW_ONLY ->
                session.targetPackages.isNotEmpty() && targetPackage !in session.targetPackages
        }
        val effDomains = if (session.blockMode == BlockMode.ALLOW_ONLY) {
            session.targetDomains
        } else {
            DomainMatcher.effectiveDomains(session.targetPackages, session.targetDomains)
        }
        val domHit = !targetDomain.isNullOrBlank() && when (session.blockMode) {
            BlockMode.ALLOW_ONLY -> effDomains.isNotEmpty() &&
                DomainMatcher.findBlockedMatch(listOf(targetDomain), false, effDomains) == null
            BlockMode.BLOCK_LIST -> effDomains.isNotEmpty() &&
                DomainMatcher.findBlockedMatch(listOf(targetDomain), false, effDomains) != null
        }
        return pkgHit || domHit
    }

    private fun scheduleMatchesTarget(
        schedule: ScheduleRule,
        targetPackage: String,
        targetDomain: String?
    ): Boolean {
        val pkgHit = targetPackage.isNotBlank() && when (schedule.blockMode) {
            BlockMode.BLOCK_LIST -> targetPackage in schedule.targetPackages
            BlockMode.ALLOW_ONLY ->
                schedule.targetPackages.isNotEmpty() && targetPackage !in schedule.targetPackages
        }
        val effDomains = if (schedule.blockMode == BlockMode.ALLOW_ONLY) {
            schedule.targetDomains
        } else {
            DomainMatcher.effectiveDomains(schedule.targetPackages, schedule.targetDomains)
        }
        val domHit = !targetDomain.isNullOrBlank() && effDomains.isNotEmpty() &&
            DomainMatcher.findBlockedMatch(listOf(targetDomain), false, effDomains) != null
        return pkgHit || domHit
    }

    private fun appLimitMatchesTarget(
        limit: AppLimitRule,
        targetPackage: String,
        targetDomain: String?
    ): Boolean {
        val pkgHit = targetPackage.isNotBlank() && targetPackage in limit.targetPackages
        val effDomains = DomainMatcher.effectiveDomains(limit.targetPackages, limit.targetDomains)
        val domHit = !targetDomain.isNullOrBlank() && effDomains.isNotEmpty() &&
            DomainMatcher.findBlockedMatch(listOf(targetDomain), false, effDomains) != null
        return pkgHit || domHit
    }

    /**
     * Plans which active non-strict rules (Session, Schedules, Daily Limits) should be snoozed
     * together when the user taps "Take 5-min break", preventing overlapping non-strict rules from
     * immediately re-blocking the target. Hard Mode (DEEP_FOCUS) rules are NEVER snoozed.
     */
    fun planBreakForBlockedTarget(
        ruleName: String,
        targetPackage: String,
        targetDomain: String?,
        nowMillis: Long,
        durationMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>,
        appLimits: List<AppLimitRule>
    ): BreakGrantPlan {
        val until = nowMillis + durationMillis
        val snoozeSession = activeSession != null &&
            activeSession.isActive &&
            nowMillis < activeSession.endTimeMillis &&
            activeSession.difficulty != DifficultyLevel.DEEP_FOCUS &&
            (activeSession.name == ruleName || sessionMatchesTarget(activeSession, targetPackage, targetDomain))

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (isoDay == 1) 7 else isoDay - 1
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val scheduleIds = schedules.asSequence()
            .filter { it.isEnabled && it.difficulty != DifficultyLevel.DEEP_FOCUS }
            .filter {
                it.name == ruleName ||
                    (activeScheduleEndMillis(it, cal, isoDay, prevIsoDay, minuteOfDay) != null &&
                        scheduleMatchesTarget(it, targetPackage, targetDomain))
            }
            .map { it.id }
            .toSet()

        val limitIds = appLimits.asSequence()
            .filter { it.isEnabled && it.difficulty != DifficultyLevel.DEEP_FOCUS }
            .filter {
                it.name == ruleName ||
                    (isoDay in it.daysOfWeek && appLimitMatchesTarget(it, targetPackage, targetDomain))
            }
            .map { it.id }
            .toSet()

        return BreakGrantPlan(
            snoozeSession = snoozeSession,
            scheduleIdsToSnooze = scheduleIds,
            appLimitIdsToSnooze = limitIds,
            breakUntilMillis = until
        )
    }

    sealed interface VisibleRuleEntry {
        data class SessionEntry(val session: FocusSession) : VisibleRuleEntry
        data class SavedSessionEntry(val saved: SavedSessionRule) : VisibleRuleEntry
        data class ScheduleEntry(val schedule: ScheduleRule) : VisibleRuleEntry
        data class LimitEntry(val limit: AppLimitRule) : VisibleRuleEntry
    }

    /**
     * Collects EVERY created/active rule across all 4 types (Session, Schedule, Time Limit, Open Limit)
     * in deterministic display order so no created rule is ever truncated or hidden.
     */
    fun collectVisibleRules(
        nowMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>,
        appLimits: List<AppLimitRule>,
        savedSessions: List<SavedSessionRule> = emptyList()
    ): List<VisibleRuleEntry> = buildList {
        val runningSession = activeSession?.takeIf { it.isActive && it.endTimeMillis > nowMillis }
        if (runningSession != null) {
            add(VisibleRuleEntry.SessionEntry(runningSession))
        }
        savedSessions.forEach { saved ->
            if (runningSession == null || !saved.name.equals(runningSession.name, ignoreCase = true)) {
                add(VisibleRuleEntry.SavedSessionEntry(saved))
            }
        }
        schedules.forEach { add(VisibleRuleEntry.ScheduleEntry(it)) }
        appLimits.forEach { add(VisibleRuleEntry.LimitEntry(it)) }
    }

    /**
     * Determines if a Time/Open limit in Hard Mode (DEEP_FOCUS) is actively locked right now
     * (enabled on today's weekday) so editing/deleting cannot bypass the cap.
     */
    fun isLimitHardModeLocked(limit: AppLimitRule, nowMillis: Long): Boolean {
        if (!limit.isEnabled || limit.difficulty != DifficultyLevel.DEEP_FOCUS) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        return isoDay in limit.daysOfWeek
    }

    /**
     * Checks if ANY rule (session or active schedule) currently enforces Deep Focus or Timeout protection.
     */
    fun hasActiveStrictLock(
        nowMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>
    ): Boolean {
        if (activeSession != null && activeSession.isActive && nowMillis < activeSession.endTimeMillis) {
            if (activeSession.difficulty == DifficultyLevel.DEEP_FOCUS ||
                activeSession.difficulty == DifficultyLevel.TIMEOUT
            ) {
                return true
            }
        }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (isoDay == 1) 7 else isoDay - 1
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        return schedules.any { schedule ->
            schedule.isEnabled &&
                nowMillis >= schedule.snoozedUntilMillis &&
                (schedule.difficulty == DifficultyLevel.DEEP_FOCUS ||
                    schedule.difficulty == DifficultyLevel.TIMEOUT) &&
                activeScheduleEndMillis(schedule, cal, isoDay, prevIsoDay, minuteOfDay) != null
        }
    }

    /**
     * Checks if ANY session or schedule is currently active (regardless of difficulty).
     */
    fun hasAnyActiveRule(
        nowMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>
    ): Boolean {
        if (activeSession != null && activeSession.isActive && nowMillis < activeSession.endTimeMillis) {
            return true
        }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (isoDay == 1) 7 else isoDay - 1
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return schedules.any {
            it.isEnabled &&
                nowMillis >= it.snoozedUntilMillis &&
                activeScheduleEndMillis(it, cal, isoDay, prevIsoDay, minuteOfDay) != null
        }
    }

    /**
     * Computes the exact next timestamp when a schedule starts or ends,
     * allowing AlarmManager to wake up ONLY at state transitions (zero polling).
     */
    fun computeNextScheduleTransitionMillis(
        nowMillis: Long,
        schedules: List<ScheduleRule>
    ): Long? {
        val enabled = schedules.filter { it.isEnabled && it.startMinuteOfDay != it.endMinuteOfDay }
        if (enabled.isEmpty()) return null

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentIsoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (currentIsoDay == 1) 7 else currentIsoDay - 1
        val currentMinuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        var earliest: Long? = null

        // Check active window ends first (handles active overnight schedules from yesterday!)
        for (schedule in enabled) {
            if (nowMillis < schedule.snoozedUntilMillis) {
                if (schedule.snoozedUntilMillis > nowMillis &&
                    (earliest == null || schedule.snoozedUntilMillis < earliest!!)
                ) {
                    earliest = schedule.snoozedUntilMillis
                }
            }
            val activeEnd = activeScheduleEndMillis(schedule, cal, currentIsoDay, prevIsoDay, currentMinuteOfDay)
            if (activeEnd != null && activeEnd > nowMillis && (earliest == null || activeEnd < earliest!!)) {
                earliest = activeEnd
            }
        }

        for (dayOffset in 0..7) {
            val dayCal = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val isoDay = calendarDayToIso(dayCal.get(Calendar.DAY_OF_WEEK))
            for (schedule in enabled) {
                if (isoDay !in schedule.daysOfWeek) continue

                val startCal = (dayCal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, schedule.startMinuteOfDay / 60)
                    set(Calendar.MINUTE, schedule.startMinuteOfDay % 60)
                }
                val endCal = (dayCal.clone() as Calendar).apply {
                    if (schedule.endMinuteOfDay < schedule.startMinuteOfDay) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                    set(Calendar.HOUR_OF_DAY, schedule.endMinuteOfDay / 60)
                    set(Calendar.MINUTE, schedule.endMinuteOfDay % 60)
                }

                listOf(startCal.timeInMillis, endCal.timeInMillis).forEach { candidate ->
                    if (candidate > nowMillis && (earliest == null || candidate < earliest!!)) {
                        earliest = candidate
                    }
                }
            }
        }
        return earliest
    }

    /**
     * Returns (statusText, fillRatio 0f..1f) for Opal's partially-filled countdown pill.
     */
    fun computeSchedulePillProgress(
        nowMillis: Long,
        schedule: ScheduleRule
    ): Pair<String, Float> {
        if (!schedule.isEnabled || schedule.startMinuteOfDay == schedule.endMinuteOfDay) {
            return "Paused" to 0f
        }
        if (nowMillis < schedule.snoozedUntilMillis) {
            val snoozeMins = ((schedule.snoozedUntilMillis - nowMillis) / 60_000L).coerceAtLeast(1L)
            return "Unblocked ${snoozeMins}m" to 0f
        }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val prevIsoDay = if (isoDay == 1) 7 else isoDay - 1
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val activeEnd = activeScheduleEndMillis(schedule, cal, isoDay, prevIsoDay, minuteOfDay)
        if (activeEnd != null && nowMillis >= schedule.snoozedUntilMillis) {
            val totalDurationMinutes = if (schedule.endMinuteOfDay > schedule.startMinuteOfDay) {
                schedule.endMinuteOfDay - schedule.startMinuteOfDay
            } else {
                (1440 - schedule.startMinuteOfDay) + schedule.endMinuteOfDay
            }.coerceAtLeast(1)
            val remainingMins = ((activeEnd - nowMillis) / 60_000L).coerceAtLeast(1L)
            val remainingRatio = (remainingMins.toFloat() / totalDurationMinutes.toFloat()).coerceIn(0.08f, 1f)
            val label = if (remainingMins >= 60) "${remainingMins / 60}h ${remainingMins % 60}m left" else "${remainingMins}m left"
            return label to remainingRatio
        }

        val nextBoundary = computeNextScheduleTransitionMillis(nowMillis, listOf(schedule))
        if (nextBoundary != null) {
            val hrs = ((nextBoundary - nowMillis) / 3_600_000L).coerceAtLeast(1L)
            val label = if (hrs >= 24) "Starts in ${hrs / 24}d" else "Starts in ${hrs}h"
            return label to 0f
        }
        return "Paused" to 0f
    }

    /**
     * Computes Opal-style Focus Score (0..100) from today's screen time vs focus minutes and adherence.
     */
    fun calculateFocusScore(
        totalScreenTimeMinutes: Int,
        focusMinutes: Int,
        blockedAttempts: Int
    ): Int {
        val focusBonus = min(25, focusMinutes / 4)
        val screenPenalty = max(0, (totalScreenTimeMinutes - 120) / 15)
        val disciplineBonus = min(10, blockedAttempts / 2)
        return (70 + focusBonus + disciplineBonus - screenPenalty).coerceIn(10, 100)
    }

    /**
     * Returns the exact end timestamp if [schedule] is active at [cal], or null if inactive.
     * Note: start == end is intentionally treated as inactive to prevent accidental 24/7 lockouts.
     */
    internal fun activeScheduleEndMillis(
        schedule: ScheduleRule,
        cal: Calendar,
        isoDay: Int,
        prevIsoDay: Int,
        minuteOfDay: Int
    ): Long? {
        val start = schedule.startMinuteOfDay
        val end = schedule.endMinuteOfDay

        return when {
            start < end -> {
                if (isoDay in schedule.daysOfWeek && minuteOfDay in start until end) {
                    (cal.clone() as Calendar).apply {
                        set(Calendar.HOUR_OF_DAY, end / 60)
                        set(Calendar.MINUTE, end % 60)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                } else {
                    null
                }
            }
            start > end -> {
                when {
                    isoDay in schedule.daysOfWeek && minuteOfDay >= start -> {
                        (cal.clone() as Calendar).apply {
                            add(Calendar.DAY_OF_YEAR, 1)
                            set(Calendar.HOUR_OF_DAY, end / 60)
                            set(Calendar.MINUTE, end % 60)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    }
                    prevIsoDay in schedule.daysOfWeek && minuteOfDay < end -> {
                        (cal.clone() as Calendar).apply {
                            set(Calendar.HOUR_OF_DAY, end / 60)
                            set(Calendar.MINUTE, end % 60)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    }
                    else -> null
                }
            }
            else -> null
        }
    }

    fun nextMidnightMillis(nowMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun calendarDayToIso(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }
}
