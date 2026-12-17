package com.opalfocus.app.domain.engine

import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.SavedSessionRule
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.data.usage.UsageStatsHelper
import android.app.usage.UsageEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RuleEvaluatorTest {

    private val exempt = setOf("com.opalfocus.app", "com.android.systemui", "com.android.dialer")

    private fun timeAt(hour: Int, minute: Int, dayOfWeek: Int = Calendar.MONDAY): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 14) // Monday
            while (get(Calendar.DAY_OF_WEEK) != dayOfWeek) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `block list session blocks target package and allows others`() {
        val now = timeAt(10, 0)
        val session = FocusSession(
            id = "s1",
            name = "Deep Work",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startTimeMillis = now - 60_000,
            endTimeMillis = now + 600_000
        )

        val blocked = RuleEvaluator.evaluatePackage(
            packageName = "com.instagram.android",
            nowMillis = now,
            activeSession = session,
            schedules = emptyList(),
            appLimits = emptyList(),
            usageMinutesProvider = { 0 },
            openCountProvider = { 0 },
            exemptPackages = exempt
        )
        assertTrue(blocked is BlockDecision.Blocked)

        val allowed = RuleEvaluator.evaluatePackage(
            packageName = "com.whatsapp",
            nowMillis = now,
            activeSession = session,
            schedules = emptyList(),
            appLimits = emptyList(),
            usageMinutesProvider = { 0 },
            openCountProvider = { 0 },
            exemptPackages = exempt
        )
        assertEquals(BlockDecision.Allowed, allowed)
    }

    @Test
    fun `allow only session never blocks core system emergency or MIUI launcher packages`() {
        val now = timeAt(10, 0)
        val session = FocusSession(
            id = "s2",
            name = "Exam Mode",
            blockMode = BlockMode.ALLOW_ONLY,
            targetPackages = setOf("com.google.android.apps.docs"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startTimeMillis = now - 60_000,
            endTimeMillis = now + 600_000
        )

        val blocked = RuleEvaluator.evaluatePackage(
            "com.google.android.youtube", now, session, emptyList(), emptyList(),
            { 0 }, { 0 }, exempt
        )
        assertTrue(blocked is BlockDecision.Blocked)

        val criticalPackages = listOf(
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.phone",
            "com.android.emergency",
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.miui.home",
            "com.android.settings",
            "com.opalfocus.app"
        )
        for (pkg in criticalPackages) {
            assertEquals(
                "Critical package $pkg must NEVER be blocked",
                BlockDecision.Allowed,
                RuleEvaluator.evaluatePackage(pkg, now, session, emptyList(), emptyList(), { 0 }, { 0 }, exempt)
            )
        }
    }

    @Test
    fun `empty allow only whitelist fails safe and does not brick phone`() {
        val now = timeAt(10, 0)
        val emptyWhitelistSession = FocusSession(
            id = "s_empty",
            name = "Empty",
            blockMode = BlockMode.ALLOW_ONLY,
            targetPackages = emptySet(),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startTimeMillis = now - 60_000,
            endTimeMillis = now + 600_000
        )
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluatePackage(
                "com.whatsapp", now, emptyWhitelistSession, emptyList(), emptyList(),
                { 0 }, { 0 }, exempt
            )
        )
    }

    @Test
    fun `overlapping rules pick strictest difficulty deterministically`() {
        val now = timeAt(11, 0, Calendar.MONDAY)
        val normalSchedule = ScheduleRule(
            id = "r1",
            name = "Light Focus",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.NORMAL,
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 13 * 60,
            daysOfWeek = setOf(1),
            isEnabled = true
        )
        val deepSchedule = ScheduleRule(
            id = "r2",
            name = "Hard Work Block",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 10 * 60,
            endMinuteOfDay = 15 * 60,
            daysOfWeek = setOf(1),
            isEnabled = true
        )

        val decision = RuleEvaluator.evaluatePackage(
            packageName = "com.instagram.android",
            nowMillis = now,
            activeSession = null,
            schedules = listOf(normalSchedule, deepSchedule),
            appLimits = emptyList(),
            usageMinutesProvider = { 0 },
            openCountProvider = { 0 },
            exemptPackages = exempt
        )
        assertTrue(decision is BlockDecision.Blocked)
        val blocked = decision as BlockDecision.Blocked
        assertEquals(DifficultyLevel.DEEP_FOCUS, blocked.difficulty)
        assertEquals("Hard Work Block", blocked.ruleName)
    }

    @Test
    fun `expired session and break window unlock immediately`() {
        val now = timeAt(12, 0)
        val expiredSession = FocusSession(
            id = "s_exp",
            name = "Ended",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startTimeMillis = now - 3600_000,
            endTimeMillis = now - 1000
        )
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluatePackage(
                "com.instagram.android", now, expiredSession, emptyList(), emptyList(),
                { 0 }, { 0 }, exempt
            )
        )

        val breakSession = FocusSession(
            id = "s_brk",
            name = "Break",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.NORMAL,
            startTimeMillis = now - 60_000,
            endTimeMillis = now + 600_000,
            breakEndMillis = now + 180_000
        )
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluatePackage(
                "com.instagram.android", now, breakSession, emptyList(), emptyList(),
                { 0 }, { 0 }, exempt
            )
        )
    }

    @Test
    fun `overnight schedule enforces block across midnight`() {
        val sleepRule = ScheduleRule(
            id = "sleep",
            name = "Sleep Wind-Down",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.zhiliaoapp.musically"),
            difficulty = DifficultyLevel.TIMEOUT,
            startMinuteOfDay = 23 * 60,
            endMinuteOfDay = 7 * 60,
            daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
            isEnabled = true
        )

        val at1130pm = timeAt(23, 30, Calendar.MONDAY)
        val at0300am = timeAt(3, 0, Calendar.TUESDAY)
        val at1000am = timeAt(10, 0, Calendar.TUESDAY)

        assertTrue(
            RuleEvaluator.evaluatePackage(
                "com.zhiliaoapp.musically", at1130pm, null, listOf(sleepRule), emptyList(),
                { 0 }, { 0 }, exempt
            ) is BlockDecision.Blocked
        )
        assertTrue(
            RuleEvaluator.evaluatePackage(
                "com.zhiliaoapp.musically", at0300am, null, listOf(sleepRule), emptyList(),
                { 0 }, { 0 }, exempt
            ) is BlockDecision.Blocked
        )
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluatePackage(
                "com.zhiliaoapp.musically", at1000am, null, listOf(sleepRule), emptyList(),
                { 0 }, { 0 }, exempt
            )
        )
    }

    @Test
    fun `identical start and end schedule never creates accidental 24-7 lockout`() {
        val now = timeAt(12, 0, Calendar.MONDAY)
        val invalidSchedule = ScheduleRule(
            id = "same",
            name = "Accidental Same Time",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.whatsapp"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 600,
            endMinuteOfDay = 600,
            daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
            isEnabled = true
        )
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluatePackage(
                "com.whatsapp", now, null, listOf(invalidSchedule), emptyList(),
                { 0 }, { 0 }, exempt
            )
        )
        assertNull(RuleEvaluator.computeNextScheduleTransitionMillis(now, listOf(invalidSchedule)))
    }

    @Test
    fun `daily time and open limits trigger block when exceeded`() {
        val now = timeAt(14, 0)
        val limit = AppLimitRule(
            id = "lim1",
            name = "Social Cap",
            targetPackages = setOf("com.instagram.android"),
            dailyTimeLimitMinutes = 30,
            dailyOpenLimit = 5,
            difficulty = DifficultyLevel.DEEP_FOCUS,
            isEnabled = true
        )

        val underLimit = RuleEvaluator.evaluatePackage(
            "com.instagram.android", now, null, emptyList(), listOf(limit),
            { 15 }, { 3 }, exempt
        )
        assertEquals(BlockDecision.Allowed, underLimit)

        val overTime = RuleEvaluator.evaluatePackage(
            "com.instagram.android", now, null, emptyList(), listOf(limit),
            { 30 }, { 2 }, exempt
        )
        assertTrue(overTime is BlockDecision.Blocked)

        val overOpens = RuleEvaluator.evaluatePackage(
            "com.instagram.android", now, null, emptyList(), listOf(limit),
            { 10 }, { 6 }, exempt
        )
        assertTrue(overOpens is BlockDecision.Blocked)
    }

    @Test
    fun `next schedule transition returns exact future boundary`() {
        val now = timeAt(8, 30, Calendar.MONDAY)
        val workRule = ScheduleRule(
            id = "work",
            name = "Work",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60,
            daysOfWeek = setOf(1),
            isEnabled = true
        )

        val next = RuleEvaluator.computeNextScheduleTransitionMillis(now, listOf(workRule))
        assertNotNull(next)
        assertEquals(timeAt(9, 0, Calendar.MONDAY), next)
        assertFalse(RuleEvaluator.hasActiveStrictLock(now, null, listOf(workRule)))
        assertTrue(RuleEvaluator.hasActiveStrictLock(timeAt(9, 5, Calendar.MONDAY), null, listOf(workRule)))
    }

    @Test
    fun `work time weekdays vs weekend zen schedules and pause toggle behave accurately`() {
        val workTime = ScheduleRule(
            id = "sched_work",
            name = "Work Time",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60,
            daysOfWeek = setOf(1, 2, 3, 4, 5),
            isEnabled = true
        )
        val weekendZen = ScheduleRule(
            id = "sched_weekend",
            name = "Weekend Zen",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.NORMAL,
            startMinuteOfDay = 10 * 60,
            endMinuteOfDay = 18 * 60,
            daysOfWeek = setOf(6, 7),
            isEnabled = true
        )

        val wednesdayNoon = timeAt(12, 0, Calendar.WEDNESDAY)
        val saturdayNoon = timeAt(12, 0, Calendar.SATURDAY)

        val wedDecision = RuleEvaluator.evaluatePackage(
            "com.instagram.android", wednesdayNoon, null, listOf(workTime, weekendZen), emptyList(),
            { 0 }, { 0 }, exempt
        ) as BlockDecision.Blocked
        assertEquals("Work Time", wedDecision.ruleName)
        assertEquals(DifficultyLevel.DEEP_FOCUS, wedDecision.difficulty)

        val satDecision = RuleEvaluator.evaluatePackage(
            "com.instagram.android", saturdayNoon, null, listOf(workTime, weekendZen), emptyList(),
            { 0 }, { 0 }, exempt
        ) as BlockDecision.Blocked
        assertEquals("Weekend Zen", satDecision.ruleName)
        assertEquals(DifficultyLevel.NORMAL, satDecision.difficulty)

        // Pausing the rule unlocks immediately
        val pausedSat = RuleEvaluator.evaluatePackage(
            "com.instagram.android", saturdayNoon, null, listOf(workTime, weekendZen.copy(isEnabled = false)), emptyList(),
            { 0 }, { 0 }, exempt
        )
        assertEquals(BlockDecision.Allowed, pausedSat)
    }

    @Test
    fun `active overnight schedule computes today morning as next transition`() {
        val sleepRule = ScheduleRule(
            id = "sleep",
            name = "Bedtime",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 23 * 60,
            endMinuteOfDay = 7 * 60,
            daysOfWeek = setOf(1), // Monday night -> Tuesday 07:00 AM
            isEnabled = true
        )
        val tuesday2am = timeAt(2, 0, Calendar.TUESDAY)
        val next = RuleEvaluator.computeNextScheduleTransitionMillis(tuesday2am, listOf(sleepRule))
        assertEquals(timeAt(7, 0, Calendar.TUESDAY), next)
    }

    @Test
    fun `progressive session and time limit presets cover Opal bounds`() {
        assertEquals(5, RuleEvaluator.SESSION_DURATIONS_MINUTES.first())
        assertEquals(14 * 1440, RuleEvaluator.SESSION_DURATIONS_MINUTES.last())
        assertEquals(5, RuleEvaluator.TIME_LIMIT_MINUTES.first())
        assertEquals(23 * 60 + 55, RuleEvaluator.TIME_LIMIT_MINUTES.last())
        assertTrue(35 in RuleEvaluator.SESSION_DURATIONS_MINUTES)
        assertEquals("14 days", RuleEvaluator.formatDurationLabel(14 * 1440, isArabic = false))
    }

    @Test
    fun `schedule countdown pill computes active remaining progress and snoozed state`() {
        val work = ScheduleRule(
            id = "sched_work",
            name = "Work Time",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60,
            daysOfWeek = setOf(1, 2, 3, 4, 5),
            isEnabled = true
        )
        val elevenAm = timeAt(11, 0, Calendar.WEDNESDAY)
        val (activeLabel, activeRatio) = RuleEvaluator.computeSchedulePillProgress(elevenAm, work)
        assertEquals("6h 0m left", activeLabel)
        assertTrue(activeRatio in 0.7f..0.8f)

        val paused = work.copy(isEnabled = false)
        val (pausedLabel, pausedRatio) = RuleEvaluator.computeSchedulePillProgress(elevenAm, paused)
        assertEquals("Paused", pausedLabel)
        assertEquals(0f, pausedRatio)

        val snoozed = work.copy(snoozedUntilMillis = elevenAm + 5 * 60_000L)
        val (snoozedLabel, _) = RuleEvaluator.computeSchedulePillProgress(elevenAm, snoozed)
        assertEquals("Unblocked 5m", snoozedLabel)
    }

    @Test
    fun `taking 5-min break unlocks overlapping non-strict rules and leaves Deep Focus untouched`() {
        val now = timeAt(14, 0, Calendar.WEDNESDAY)
        val session = FocusSession(
            id = "sess1",
            name = "Afternoon Focus",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.google.android.youtube"),
            difficulty = DifficultyLevel.NORMAL,
            startTimeMillis = now - 600_000L,
            endTimeMillis = now + 3_600_000L
        )
        val overlappingSchedule = ScheduleRule(
            id = "sched1",
            name = "Study Window",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.google.android.youtube"),
            difficulty = DifficultyLevel.TIMEOUT,
            startMinuteOfDay = 12 * 60,
            endMinuteOfDay = 18 * 60,
            daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
            isEnabled = true
        )
        val overlappingLimit = AppLimitRule(
            id = "lim1",
            name = "Video Cap",
            targetPackages = setOf("com.google.android.youtube"),
            dailyTimeLimitMinutes = 10,
            dailyOpenLimit = 0,
            difficulty = DifficultyLevel.NORMAL,
            isEnabled = true
        )
        val strictSchedule = ScheduleRule(
            id = "sched_strict",
            name = "Midnight Vault",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 12 * 60,
            endMinuteOfDay = 18 * 60,
            daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
            isEnabled = true
        )

        val beforeBreak = RuleEvaluator.evaluatePackage(
            packageName = "com.google.android.youtube",
            nowMillis = now,
            activeSession = session,
            schedules = listOf(overlappingSchedule, strictSchedule),
            appLimits = listOf(overlappingLimit),
            usageMinutesProvider = { 25 },
            openCountProvider = { 0 },
            exemptPackages = exempt
        ) as BlockDecision.Blocked
        assertEquals("Study Window", beforeBreak.ruleName)

        val plan = RuleEvaluator.planBreakForBlockedTarget(
            ruleName = beforeBreak.ruleName,
            targetPackage = "com.google.android.youtube",
            targetDomain = null,
            nowMillis = now,
            durationMillis = 5 * 60_000L,
            activeSession = session,
            schedules = listOf(overlappingSchedule, strictSchedule),
            appLimits = listOf(overlappingLimit)
        )
        assertTrue(plan.snoozeSession)
        assertTrue("sched1" in plan.scheduleIdsToSnooze)
        assertTrue("lim1" in plan.appLimitIdsToSnooze)
        assertFalse("sched_strict" in plan.scheduleIdsToSnooze)

        val snoozedSession = session.copy(breakEndMillis = plan.breakUntilMillis)
        val snoozedSched = overlappingSchedule.copy(snoozedUntilMillis = plan.breakUntilMillis)
        val snoozedLimit = overlappingLimit.copy(snoozedUntilMillis = plan.breakUntilMillis)

        // Immediately unlocked across all non-strict rules (100ms after tapping break)
        val duringBreak = RuleEvaluator.evaluatePackage(
            packageName = "com.google.android.youtube",
            nowMillis = now + 100L,
            activeSession = snoozedSession,
            schedules = listOf(snoozedSched, strictSchedule),
            appLimits = listOf(snoozedLimit),
            usageMinutesProvider = { 25 },
            openCountProvider = { 0 },
            exemptPackages = exempt
        )
        assertEquals(BlockDecision.Allowed, duringBreak)

        // Re-locks deterministically once the 5-minute break ends
        val afterBreak = RuleEvaluator.evaluatePackage(
            packageName = "com.google.android.youtube",
            nowMillis = plan.breakUntilMillis + 1L,
            activeSession = snoozedSession,
            schedules = listOf(snoozedSched, strictSchedule),
            appLimits = listOf(snoozedLimit),
            usageMinutesProvider = { 25 },
            openCountProvider = { 0 },
            exemptPackages = exempt
        )
        assertTrue(afterBreak is BlockDecision.Blocked)
    }

    @Test
    fun `collectVisibleRules includes all 4 rule types without truncation and drops expired sessions`() {
        val now = timeAt(15, 0, Calendar.WEDNESDAY)
        val activeSession = FocusSession(
            id = "sess_active",
            name = "Deep Sprint",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.zhiliaoapp.musically"),
            difficulty = DifficultyLevel.NORMAL,
            startTimeMillis = now - 60_000L,
            endTimeMillis = now + 1_800_000L
        )
        val sched1 = ScheduleRule(
            id = "s1", name = "Work Time", blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android"), difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 9 * 60, endMinuteOfDay = 17 * 60, daysOfWeek = setOf(1, 2, 3, 4, 5), isEnabled = true
        )
        val sched2 = sched1.copy(id = "s2", name = "Weekend Zen", daysOfWeek = setOf(6, 7), isEnabled = false)
        val sched3 = sched1.copy(id = "s3", name = "Night Study", startMinuteOfDay = 20 * 60, endMinuteOfDay = 22 * 60)
        val timeLimit = AppLimitRule(
            id = "lim_time", name = "YouTube 45m", targetPackages = setOf("com.google.android.youtube"),
            dailyTimeLimitMinutes = 45, dailyOpenLimit = 0, difficulty = DifficultyLevel.NORMAL, isEnabled = true
        )
        val openLimit = AppLimitRule(
            id = "lim_open", name = "TikTok 5 opens", targetPackages = setOf("com.zhiliaoapp.musically"),
            dailyTimeLimitMinutes = 0, dailyOpenLimit = 5, perOpenLimitMinutes = 5,
            difficulty = DifficultyLevel.NORMAL, isEnabled = true
        )

        val visible = RuleEvaluator.collectVisibleRules(
            nowMillis = now,
            activeSession = activeSession,
            schedules = listOf(sched1, sched2, sched3),
            appLimits = listOf(timeLimit, openLimit)
        )
        assertEquals(6, visible.size)
        assertTrue(visible[0] is RuleEvaluator.VisibleRuleEntry.SessionEntry)
        assertEquals(3, visible.count { it is RuleEvaluator.VisibleRuleEntry.ScheduleEntry })
        assertEquals(2, visible.count { it is RuleEvaluator.VisibleRuleEntry.LimitEntry })

        val expired = activeSession.copy(endTimeMillis = now - 1L)
        val withoutExpiredSession = RuleEvaluator.collectVisibleRules(
            nowMillis = now,
            activeSession = expired,
            schedules = listOf(sched1, sched2, sched3),
            appLimits = listOf(timeLimit, openLimit)
        )
        assertEquals(5, withoutExpiredSession.size)
        assertFalse(withoutExpiredSession.any { it is RuleEvaluator.VisibleRuleEntry.SessionEntry })
    }

    @Test
    fun `always allowed domain overrides distracting blocked domain cleanly`() {
        val now = timeAt(15, 30, Calendar.WEDNESDAY)
        val distractingDomains = setOf("youtube.com", "google.com")
        val alwaysAllowed = setOf("docs.google.com")

        val allowed = RuleEvaluator.evaluateWebsite(
            browserPackage = "com.android.chrome",
            detectedCandidates = listOf("https://docs.google.com/document/d/1"),
            nowMillis = now,
            activeSession = null,
            schedules = emptyList(),
            appLimits = emptyList(),
            blockExplicitSites = false,
            neverAllowedDomains = distractingDomains,
            alwaysAllowedDomains = alwaysAllowed
        )
        assertEquals(BlockDecision.Allowed, allowed)

        val blocked = RuleEvaluator.evaluateWebsite(
            browserPackage = "com.android.chrome",
            detectedCandidates = listOf("https://www.youtube.com/watch?v=abc"),
            nowMillis = now,
            activeSession = null,
            schedules = emptyList(),
            appLimits = emptyList(),
            blockExplicitSites = false,
            neverAllowedDomains = distractingDomains,
            alwaysAllowedDomains = alwaysAllowed
        )
        assertTrue(blocked is BlockDecision.Blocked)
        assertEquals("youtube.com", (blocked as BlockDecision.Blocked).customTargetLabel)
    }

    @Test
    fun `overlapping normal session and deep focus schedule enforces hard mode`() {
        val now = timeAt(10, 30, Calendar.MONDAY)
        val pkg = "com.zhiliaoapp.musically"
        val normalSession = FocusSession(
            id = "sess_norm",
            name = "Morning Flow",
            blockMode = BlockMode.BLOCK_LIST,
            difficulty = DifficultyLevel.NORMAL,
            targetPackages = setOf(pkg),
            startTimeMillis = now - 10 * 60_000L,
            endTimeMillis = now + 50 * 60_000L,
            isActive = true
        )
        val strictSchedule = ScheduleRule(
            id = "sched_deep",
            name = "Deep Work Block",
            daysOfWeek = setOf(1),
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60,
            blockMode = BlockMode.BLOCK_LIST,
            difficulty = DifficultyLevel.DEEP_FOCUS,
            targetPackages = setOf(pkg),
            isEnabled = true
        )

        val decision = RuleEvaluator.evaluatePackage(
            packageName = pkg,
            nowMillis = now,
            activeSession = normalSession,
            schedules = listOf(strictSchedule),
            appLimits = emptyList(),
            usageMinutesProvider = { 0 },
            openCountProvider = { 0 },
            exemptPackages = exempt
        )
        assertTrue(decision is BlockDecision.Blocked)
        val b = decision as BlockDecision.Blocked
        assertEquals("Deep Work Block", b.ruleName)
        assertEquals(DifficultyLevel.DEEP_FOCUS, b.difficulty)

        // Break planner must never snooze the DEEP_FOCUS schedule when overlapping a NORMAL session
        val breakPlan = RuleEvaluator.planBreakForBlockedTarget(
            ruleName = b.ruleName,
            targetPackage = pkg,
            targetDomain = null,
            nowMillis = now,
            durationMillis = 5 * 60_000L,
            activeSession = normalSession,
            schedules = listOf(strictSchedule),
            appLimits = emptyList()
        )
        assertTrue(breakPlan.snoozeSession)
        assertTrue(breakPlan.scheduleIdsToSnooze.isEmpty())
    }

    @Test
    fun `overlapping time limit and open limit trigger on first violated threshold`() {
        val now = timeAt(14, 0, Calendar.TUESDAY)
        val pkg = "com.instagram.android"
        val timeLimit = AppLimitRule(
            id = "lim_time",
            name = "IG Daily Time",
            targetPackages = setOf(pkg),
            dailyTimeLimitMinutes = 30,
            dailyOpenLimit = 0,
            difficulty = DifficultyLevel.NORMAL,
            daysOfWeek = setOf(2),
            isEnabled = true
        )
        val openLimit = AppLimitRule(
            id = "lim_open",
            name = "IG Open Cap",
            targetPackages = setOf(pkg),
            dailyTimeLimitMinutes = 0,
            dailyOpenLimit = 5,
            difficulty = DifficultyLevel.DEEP_FOCUS,
            daysOfWeek = setOf(2),
            isEnabled = true
        )

        // Case A: Time limit exceeded while open count is under limit -> NORMAL Time Limit blocks
        val timeOnlyBlock = RuleEvaluator.evaluatePackage(
            packageName = pkg,
            nowMillis = now,
            activeSession = null,
            schedules = emptyList(),
            appLimits = listOf(timeLimit, openLimit),
            usageMinutesProvider = { 30 },
            openCountProvider = { 2 },
            exemptPackages = exempt
        ) as BlockDecision.Blocked
        assertEquals("IG Daily Time", timeOnlyBlock.ruleName)
        assertEquals(DifficultyLevel.NORMAL, timeOnlyBlock.difficulty)

        // Case B: Both thresholds violated -> DEEP_FOCUS Open Limit wins
        val bothBlock = RuleEvaluator.evaluatePackage(
            packageName = pkg,
            nowMillis = now,
            activeSession = null,
            schedules = emptyList(),
            appLimits = listOf(timeLimit, openLimit),
            usageMinutesProvider = { 35 },
            openCountProvider = { 6 },
            exemptPackages = exempt
        ) as BlockDecision.Blocked
        assertEquals("IG Open Cap", bothBlock.ruleName)
        assertEquals(DifficultyLevel.DEEP_FOCUS, bothBlock.difficulty)
    }

    @Test
    fun `four-way normal overlap unlocks cleanly together on 5-minute break and allow-only respects whitelist`() {
        val now = timeAt(11, 0, Calendar.WEDNESDAY)
        val target = "com.google.android.youtube"
        val essential = "com.whatsapp"
        val session = FocusSession(
            id = "s4",
            name = "Session 4-Way",
            blockMode = BlockMode.ALLOW_ONLY,
            difficulty = DifficultyLevel.NORMAL,
            targetPackages = setOf("com.slack"),
            startTimeMillis = now - 5 * 60_000L,
            endTimeMillis = now + 55 * 60_000L,
            isActive = true
        )
        val schedule = ScheduleRule(
            id = "sc4",
            name = "Schedule 4-Way",
            daysOfWeek = setOf(3),
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60,
            blockMode = BlockMode.BLOCK_LIST,
            difficulty = DifficultyLevel.NORMAL,
            targetPackages = setOf(target),
            isEnabled = true
        )
        val timeLimit = AppLimitRule(
            id = "tl4",
            name = "Time 4-Way",
            targetPackages = setOf(target),
            dailyTimeLimitMinutes = 10,
            dailyOpenLimit = 0,
            difficulty = DifficultyLevel.NORMAL,
            daysOfWeek = setOf(3),
            isEnabled = true
        )
        val openLimit = AppLimitRule(
            id = "ol4",
            name = "Open 4-Way",
            targetPackages = setOf(target),
            dailyTimeLimitMinutes = 0,
            dailyOpenLimit = 3,
            difficulty = DifficultyLevel.NORMAL,
            daysOfWeek = setOf(3),
            isEnabled = true
        )

        // Always Allowed bypasses Allow-Only session + overlaps
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluatePackage(
                packageName = essential,
                nowMillis = now,
                activeSession = session,
                schedules = listOf(schedule),
                appLimits = listOf(timeLimit, openLimit),
                usageMinutesProvider = { 0 },
                openCountProvider = { 0 },
                exemptPackages = exempt,
                alwaysAllowedPackages = setOf(essential)
            )
        )

        // Taking a 5-min break unlocks ALL four overlapping non-strict rules simultaneously
        val plan = RuleEvaluator.planBreakForBlockedTarget(
            ruleName = "Schedule 4-Way",
            targetPackage = target,
            targetDomain = null,
            nowMillis = now,
            durationMillis = 5 * 60_000L,
            activeSession = session,
            schedules = listOf(schedule),
            appLimits = listOf(timeLimit, openLimit)
        )
        assertTrue(plan.snoozeSession)
        assertEquals(setOf("sc4"), plan.scheduleIdsToSnooze)
        assertEquals(setOf("tl4", "ol4"), plan.appLimitIdsToSnooze)

        val decisionAfterBreak = RuleEvaluator.evaluatePackage(
            packageName = target,
            nowMillis = now + 60_000L,
            activeSession = session.copy(breakEndMillis = plan.breakUntilMillis),
            schedules = listOf(schedule.copy(snoozedUntilMillis = plan.breakUntilMillis)),
            appLimits = listOf(
                timeLimit.copy(snoozedUntilMillis = plan.breakUntilMillis),
                openLimit.copy(snoozedUntilMillis = plan.breakUntilMillis)
            ),
            usageMinutesProvider = { 20 },
            openCountProvider = { 8 },
            exemptPackages = exempt
        )
        assertEquals(BlockDecision.Allowed, decisionAfterBreak)
    }

    @Test
    fun `open limit uses baseline timestamp so morning opens do not block newly created rule`() {
        val now = timeAt(20, 0, Calendar.WEDNESDAY)
        val pkg = "com.instagram.android"
        val limit = AppLimitRule(
            id = "open_2",
            name = "Stop By 2x",
            targetPackages = setOf(pkg),
            dailyTimeLimitMinutes = 0,
            dailyOpenLimit = 2,
            difficulty = DifficultyLevel.DEEP_FOCUS,
            isEnabled = true,
            perOpenLimitMinutes = 5,
            daysOfWeek = setOf(3),
            openBaselineMillis = now - 60_000L
        )

        var simulatedOpensSinceBaseline = 1
        val open1 = RuleEvaluator.evaluatePackage(
            packageName = pkg,
            nowMillis = now,
            activeSession = null,
            schedules = emptyList(),
            appLimits = listOf(limit),
            usageMinutesProvider = { 45 },
            openCountProvider = { 12 }, // Morning history before rule should NOT lock new Open Limit
            exemptPackages = exempt,
            openCountSinceProvider = { _, _ -> simulatedOpensSinceBaseline }
        )
        assertEquals(BlockDecision.Allowed, open1)

        simulatedOpensSinceBaseline = 2
        val open2 = RuleEvaluator.evaluatePackage(
            packageName = pkg,
            nowMillis = now + 5 * 60_000L,
            activeSession = null,
            schedules = emptyList(),
            appLimits = listOf(limit),
            usageMinutesProvider = { 48 },
            openCountProvider = { 13 },
            exemptPackages = exempt,
            openCountSinceProvider = { _, _ -> simulatedOpensSinceBaseline }
        )
        assertEquals(BlockDecision.Allowed, open2)

        simulatedOpensSinceBaseline = 3
        val open3 = RuleEvaluator.evaluatePackage(
            packageName = pkg,
            nowMillis = now + 10 * 60_000L,
            activeSession = null,
            schedules = emptyList(),
            appLimits = listOf(limit),
            usageMinutesProvider = { 50 },
            openCountProvider = { 14 },
            exemptPackages = exempt,
            openCountSinceProvider = { _, _ -> simulatedOpensSinceBaseline }
        )
        assertTrue(open3 is BlockDecision.Blocked)
        assertEquals(DifficultyLevel.DEEP_FOCUS, (open3 as BlockDecision.Blocked).difficulty)
    }

    @Test
    fun `allow-only schedule isolates websites cleanly while leaving whitelisted and always-allowed accessible`() {
        val now = timeAt(11, 0, Calendar.WEDNESDAY)
        val allowOnlySchedule = ScheduleRule(
            id = "sched_allow_only",
            name = "Deep Study Web",
            blockMode = BlockMode.ALLOW_ONLY,
            targetPackages = setOf("com.slack"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60,
            daysOfWeek = setOf(3),
            isEnabled = true,
            targetDomains = setOf("docs.google.com")
        )

        // Browser itself allowed unless explicitly blocked; whitelisted domain opens freely
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluateWebsite(
                browserPackage = "com.android.chrome",
                detectedCandidates = listOf("https://docs.google.com/document/d/1"),
                nowMillis = now,
                activeSession = null,
                schedules = listOf(allowOnlySchedule),
                appLimits = emptyList(),
                blockExplicitSites = false,
                neverAllowedDomains = emptySet(),
                alwaysAllowedDomains = setOf("wikipedia.org")
            )
        )
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluateWebsite(
                browserPackage = "com.android.chrome",
                detectedCandidates = listOf("https://en.wikipedia.org/wiki/Focus"),
                nowMillis = now,
                activeSession = null,
                schedules = listOf(allowOnlySchedule),
                appLimits = emptyList(),
                blockExplicitSites = false,
                neverAllowedDomains = emptySet(),
                alwaysAllowedDomains = setOf("wikipedia.org")
            )
        )
        // Non-whitelisted domain blocked strictly by domain, keeping Chrome alive
        val nonAllowed = RuleEvaluator.evaluateWebsite(
            browserPackage = "com.android.chrome",
            detectedCandidates = listOf("https://youtube.com/watch?v=123"),
            nowMillis = now,
            activeSession = null,
            schedules = listOf(allowOnlySchedule),
            appLimits = emptyList(),
            blockExplicitSites = false,
            neverAllowedDomains = emptySet(),
            alwaysAllowedDomains = setOf("wikipedia.org")
        )
        assertTrue(nonAllowed is BlockDecision.Blocked)
        assertEquals("youtube.com", (nonAllowed as BlockDecision.Blocked).customTargetLabel)
    }

    @Test
    fun `saved session rules persist in collectVisibleRules and hard limit locks on active weekday`() {
        val wednesday = timeAt(15, 0, Calendar.WEDNESDAY) // isoDay = 3
        val saved = SavedSessionRule(
            id = "saved_1",
            name = "Evening Detox",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.google.android.youtube"),
            durationMinutes = 45,
            difficulty = DifficultyLevel.DEEP_FOCUS
        )

        // When no session is active, SavedSessionEntry remains visible
        val visibleIdle = RuleEvaluator.collectVisibleRules(
            nowMillis = wednesday,
            activeSession = null,
            schedules = emptyList(),
            appLimits = emptyList(),
            savedSessions = listOf(saved)
        )
        assertEquals(1, visibleIdle.size)
        assertTrue(visibleIdle.first() is RuleEvaluator.VisibleRuleEntry.SavedSessionEntry)

        // While running with same name, live SessionEntry replaces duplicate card cleanly
        val running = FocusSession(
            id = "run_1",
            name = "Evening Detox",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = saved.targetPackages,
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startTimeMillis = wednesday - 60_000L,
            endTimeMillis = wednesday + 44 * 60_000L,
            isActive = true
        )
        val visibleRunning = RuleEvaluator.collectVisibleRules(
            nowMillis = wednesday,
            activeSession = running,
            schedules = emptyList(),
            appLimits = emptyList(),
            savedSessions = listOf(saved)
        )
        assertEquals(1, visibleRunning.size)
        assertTrue(visibleRunning.first() is RuleEvaluator.VisibleRuleEntry.SessionEntry)

        val wedLimit = AppLimitRule(
            id = "hl_1",
            name = "IG Deep Cap",
            targetPackages = setOf("com.instagram.android"),
            dailyTimeLimitMinutes = 0,
            dailyOpenLimit = 2,
            difficulty = DifficultyLevel.DEEP_FOCUS,
            isEnabled = true,
            daysOfWeek = setOf(3)
        )
        assertTrue(RuleEvaluator.isLimitHardModeLocked(wedLimit, wednesday))
        assertFalse(RuleEvaluator.isLimitHardModeLocked(wedLimit.copy(isEnabled = false), wednesday))
        assertFalse(RuleEvaluator.isLimitHardModeLocked(wedLimit.copy(daysOfWeek = setOf(6)), wednesday))
    }

    @Test
    fun `usage accumulator ignores IME keyboard and transient system dialogs when counting opens`() {
        val base = 1_765_000_000_000L
        val res = UsageStatsHelper.computeDailyStatsFromEvents(
            events = listOf(
                UsageStatsHelper.ParsedUsageEvent("com.google.android.youtube", UsageEvents.Event.ACTIVITY_RESUMED, base + 1_000L),
                UsageStatsHelper.ParsedUsageEvent("com.google.android.inputmethod.latin", UsageEvents.Event.ACTIVITY_RESUMED, base + 15_000L),
                UsageStatsHelper.ParsedUsageEvent("com.google.android.youtube", UsageEvents.Event.ACTIVITY_RESUMED, base + 25_000L),
                UsageStatsHelper.ParsedUsageEvent("com.android.systemui", UsageEvents.Event.ACTIVITY_RESUMED, base + 40_000L),
                UsageStatsHelper.ParsedUsageEvent("com.google.android.youtube", UsageEvents.Event.ACTIVITY_RESUMED, base + 45_000L)
            ),
            nowMillis = base + 60_000L,
            isScreenInteractive = true,
            dayStartMillis = base
        )
        assertEquals(1, res.openCountsByPkg["com.google.android.youtube"])
    }

    @Test
    fun `blocking an app in session schedule or limit automatically blocks its websites and surfaces them in MyApps`() {
        val now = timeAt(10, 46, Calendar.WEDNESDAY)
        val youtube = "com.google.android.youtube"
        val linkedin = "com.linkedin.android"
        val news = "com.google.android.apps.magazines"

        val schedule = ScheduleRule(
            id = "sched_work",
            name = "Work Time",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf(linkedin, news, youtube),
            difficulty = DifficultyLevel.NORMAL,
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60,
            daysOfWeek = setOf(3),
            isEnabled = true
        )

        // Even with empty targetDomains, linkedin.com, news.google.com, youtube.com, youtu.be are blocked
        assertTrue(
            RuleEvaluator.hasAnyActiveWebsiteRule(
                nowMillis = now,
                activeSession = null,
                schedules = listOf(schedule),
                neverAllowedDomains = emptySet(),
                blockExplicitSites = false
            )
        )
        val ytWebBlock = RuleEvaluator.evaluateWebsite(
            browserPackage = "com.android.chrome",
            detectedCandidates = listOf("https://youtube.com/watch?v=abc"),
            nowMillis = now,
            activeSession = null,
            schedules = listOf(schedule),
            appLimits = emptyList(),
            blockExplicitSites = false,
            neverAllowedDomains = emptySet()
        )
        assertTrue(ytWebBlock is BlockDecision.Blocked)
        assertEquals("youtube.com", (ytWebBlock as BlockDecision.Blocked).customTargetLabel)

        val liWebBlock = RuleEvaluator.evaluateWebsite(
            browserPackage = "com.android.chrome",
            detectedCandidates = listOf("https://www.linkedin.com/feed/"),
            nowMillis = now,
            activeSession = null,
            schedules = listOf(schedule),
            appLimits = emptyList(),
            blockExplicitSites = false,
            neverAllowedDomains = emptySet()
        )
        assertTrue(liWebBlock is BlockDecision.Blocked)
        assertEquals("linkedin.com", (liWebBlock as BlockDecision.Blocked).customTargetLabel)

        // Active blocked summary matches screenshot: 3 apps + 4 derived websites
        val summary = RuleEvaluator.collectActiveBlockedTargets(
            nowMillis = now,
            activeSession = null,
            schedules = listOf(schedule),
            appLimits = emptyList()
        )
        assertEquals(setOf(linkedin, news, youtube), summary.packages)
        assertEquals(setOf("linkedin.com", "news.google.com", "youtu.be", "youtube.com"), summary.domains)

        // Time Limit violated on Instagram app also blocks instagram.com in browser
        val ig = "com.instagram.android"
        val igLimit = AppLimitRule(
            id = "lim_ig",
            name = "IG 15m",
            targetPackages = setOf(ig),
            dailyTimeLimitMinutes = 15,
            dailyOpenLimit = 0,
            difficulty = DifficultyLevel.DEEP_FOCUS,
            daysOfWeek = setOf(3),
            isEnabled = true
        )
        assertTrue(
            RuleEvaluator.hasAnyActiveWebsiteRule(
                nowMillis = now,
                activeSession = null,
                schedules = emptyList(),
                neverAllowedDomains = emptySet(),
                blockExplicitSites = false,
                appLimits = listOf(igLimit)
            )
        )
        val igWebBlock = RuleEvaluator.evaluateWebsite(
            browserPackage = "com.android.chrome",
            detectedCandidates = listOf("https://instagram.com/reels"),
            nowMillis = now,
            activeSession = null,
            schedules = emptyList(),
            appLimits = listOf(igLimit),
            blockExplicitSites = false,
            neverAllowedDomains = emptySet(),
            usageMinutesProvider = { pkg -> if (pkg == ig) 16 else 1 }
        )
        assertTrue(igWebBlock is BlockDecision.Blocked)
        assertEquals("instagram.com", (igWebBlock as BlockDecision.Blocked).customTargetLabel)
    }
}
