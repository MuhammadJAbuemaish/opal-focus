package com.opalfocus.app.domain.engine

import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.ScheduleRule
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin rule evaluation engine (zero Android framework dependency, 100% unit-testable).
 */
object RuleEvaluator {

    /**
     * Evaluates whether [packageName] should be blocked at [nowMillis].
     * Priority order:
     * 1. Active Focus Session (unless currently in an active break window)
     * 2. Active Recurring Schedule
     * 3. Daily App Time / Open Limits
     */
    fun evaluatePackage(
        packageName: String,
        nowMillis: Long,
        activeSession: FocusSession?,
        schedules: List<ScheduleRule>,
        appLimits: List<AppLimitRule>,
        usageMinutesProvider: (String) -> Int,
        openCountProvider: (String) -> Int,
        exemptPackages: Set<String>
    ): BlockDecision {
        if (packageName in exemptPackages) {
            return BlockDecision.Allowed
        }

        // 1. Active Focus Session
        if (activeSession != null && activeSession.isActive && nowMillis < activeSession.endTimeMillis) {
            if (nowMillis < activeSession.breakEndMillis) {
                return BlockDecision.Allowed
            }
            val shouldBlock = when (activeSession.blockMode) {
                BlockMode.BLOCK_LIST -> packageName in activeSession.targetPackages
                BlockMode.ALLOW_ONLY -> packageName !in activeSession.targetPackages
            }
            if (shouldBlock) {
                return BlockDecision.Blocked(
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
            }
        }

        // 2. Active Recurring Schedules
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
                    BlockMode.ALLOW_ONLY -> packageName !in schedule.targetPackages
                }
                if (shouldBlock) {
                    return BlockDecision.Blocked(
                        reasonTitle = "Scheduled Block Active",
                        reasonSubtitle = "Protected by your '${schedule.name}' schedule.",
                        ruleName = schedule.name,
                        difficulty = schedule.difficulty,
                        unlockAtMillis = windowEndMillis,
                        targetPackage = packageName
                    )
                }
            }
        }

        // 3. Daily App Limits (Time & Open Count)
        for (limit in appLimits) {
            if (!limit.isEnabled) continue
            if (packageName !in limit.targetPackages) continue

            val usedMinutes = usageMinutesProvider(packageName)
            val opensToday = openCountProvider(packageName)

            val timeExceeded = limit.dailyTimeLimitMinutes > 0 && usedMinutes >= limit.dailyTimeLimitMinutes
            val opensExceeded = limit.dailyOpenLimit > 0 && opensToday > limit.dailyOpenLimit

            if (timeExceeded || opensExceeded) {
                val subtitle = when {
                    timeExceeded -> "Daily limit reached ($usedMinutes / ${limit.dailyTimeLimitMinutes} min)."
                    else -> "Daily open limit reached ($opensToday / ${limit.dailyOpenLimit} opens)."
                }
                return BlockDecision.Blocked(
                    reasonTitle = "Daily Limit Reached",
                    reasonSubtitle = subtitle,
                    ruleName = limit.name,
                    difficulty = limit.difficulty,
                    unlockAtMillis = nextMidnightMillis(nowMillis),
                    targetPackage = packageName
                )
            }
        }

        return BlockDecision.Allowed
    }

    /**
     * Checks if ANY rule (session or active schedule) currently enforces Deep Focus or strict protection.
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
        val enabled = schedules.filter { it.isEnabled }
        if (enabled.isEmpty()) return null

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        var earliest: Long? = null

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
                    if (schedule.endMinuteOfDay <= schedule.startMinuteOfDay) {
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
     * Computes Opal-style Focus Score (0..100) from today's screen time vs focus minutes and adherence.
     */
    fun calculateFocusScore(
        totalScreenTimeMinutes: Int,
        focusMinutes: Int,
        blockedAttempts: Int
    ): Int {
        // Base score starts at 75; focus time boosts up to +25; excessive screen time reduces gently.
        val focusBonus = min(25, focusMinutes / 4)
        val screenPenalty = max(0, (totalScreenTimeMinutes - 120) / 15)
        val disciplineBonus = min(10, blockedAttempts / 2)
        return (70 + focusBonus + disciplineBonus - screenPenalty).coerceIn(10, 100)
    }

    /**
     * Returns the exact end timestamp if [schedule] is active at [cal], or null if inactive.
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

        return if (start < end) {
            // Same-day schedule (e.g., 09:00 -> 17:00)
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
        } else if (start > end) {
            // Overnight schedule (e.g., 22:30 -> 07:00)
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
        } else {
            // start == end -> 24-hour full day block when day matches
            if (isoDay in schedule.daysOfWeek) {
                (cal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            } else {
                null
            }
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
