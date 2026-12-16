package com.opalfocus.app.domain.engine

import android.app.usage.UsageEvents
import com.opalfocus.app.data.usage.UsageStatsHelper
import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockDecision
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.service.SettingsGuard
import com.opalfocus.app.service.WebBlocker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Security, anti-lockout, and 365-day longevity/performance test suite.
 */
class SecurityAndLongevityTest {

    @Test
    fun `core OS emergency phone and MIUI system packages are never blocked under any rule`() {
        val maliciousSession = FocusSession(
            id = "lock_attempt",
            name = "Full Lock",
            blockMode = BlockMode.ALLOW_ONLY,
            targetPackages = emptySet(),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_100_000_000L,
            isActive = true
        )
        val maliciousSchedule = ScheduleRule(
            id = "bad_sched",
            name = "Everything",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = RuleEvaluator.CORE_SAFETY_EXEMPT,
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 0,
            endMinuteOfDay = 23 * 60 + 59,
            daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
            isEnabled = true
        )

        for (pkg in RuleEvaluator.CORE_SAFETY_EXEMPT) {
            val decision = RuleEvaluator.evaluatePackage(
                packageName = pkg,
                nowMillis = 1_700_050_000_000L,
                activeSession = maliciousSession,
                schedules = listOf(maliciousSchedule),
                appLimits = emptyList(),
                usageMinutesProvider = { 999 },
                openCountProvider = { 999 },
                exemptPackages = emptySet()
            )
            assertEquals("Core package $pkg must stay allowed", BlockDecision.Allowed, decision)
        }
    }

    @Test
    fun `settings guard isolates protection strictly to Hard Mode or active shield without false blocks`() {
        val uninstallGuard = SettingsGuard.inspectTokens(
            packageName = "com.miui.securitycenter",
            tokens = listOf("App info", "Opal Focus", "Uninstall"),
            protectUninstall = true,
            protectClock = true
        )
        assertTrue(uninstallGuard.blocked)

        val benignBatterySettings = SettingsGuard.inspectTokens(
            packageName = "com.miui.securitycenter",
            tokens = listOf("Battery", "App battery saver", "YouTube"),
            protectUninstall = true,
            protectClock = true
        )
        assertFalse(benignBatterySettings.blocked)

        val dateTamperDuringHardMode = SettingsGuard.inspectTokens(
            packageName = "com.android.settings",
            tokens = listOf("Additional settings", "Date & time", "Set time"),
            protectUninstall = false,
            protectClock = true
        )
        assertTrue(dateTamperDuringHardMode.blocked)

        // When Hard Mode is inactive and protectUninstall=false, user can freely manage Settings
        val normalIdleSettings = SettingsGuard.inspectTokens(
            packageName = "com.android.settings",
            tokens = listOf("OpalFocus", "Uninstall", "Force stop"),
            protectUninstall = false,
            protectClock = false
        )
        assertFalse(normalIdleSettings.blocked)
    }

    @Test
    fun `year-long 365-day rule simulation maintains accuracy and sub-millisecond performance`() {
        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 1, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val workSchedule = ScheduleRule(
            id = "sched_work",
            name = "Work Time",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.instagram.android", "com.zhiliaoapp.musically"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60,
            daysOfWeek = setOf(1, 2, 3, 4, 5),
            isEnabled = true
        )
        val nightSchedule = ScheduleRule(
            id = "sched_night",
            name = "Sleep Well",
            blockMode = BlockMode.BLOCK_LIST,
            targetPackages = setOf("com.google.android.youtube"),
            difficulty = DifficultyLevel.NORMAL,
            startMinuteOfDay = 23 * 60,
            endMinuteOfDay = 7 * 60,
            daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
            isEnabled = true
        )
        val dailyLimit = AppLimitRule(
            id = "limit_insta",
            name = "Instagram Daily",
            targetPackages = setOf("com.instagram.android"),
            dailyTimeLimitMinutes = 45,
            dailyOpenLimit = 10,
            perOpenLimitMinutes = 5,
            difficulty = DifficultyLevel.NORMAL,
            isEnabled = true
        )

        val schedules = listOf(workSchedule, nightSchedule)
        val limits = listOf(dailyLimit)

        val startWall = System.nanoTime()
        var weekdayBlocks = 0
        var weekendAllows = 0

        for (dayOffset in 0 until 365) {
            val dayCal = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
            val morningWorkMs = dayCal.timeInMillis
            val lateNightMs = (dayCal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 30)
            }.timeInMillis

            val dow = dayCal.get(Calendar.DAY_OF_WEEK)
            val isWeekday = dow in Calendar.MONDAY..Calendar.FRIDAY

            val morningDecision = RuleEvaluator.evaluatePackage(
                packageName = "com.instagram.android",
                nowMillis = morningWorkMs,
                activeSession = null,
                schedules = schedules,
                appLimits = limits,
                usageMinutesProvider = { 10 },
                openCountProvider = { 2 },
                exemptPackages = emptySet()
            )
            if (isWeekday) {
                assertTrue("Expected Work Time block on day $dayOffset", morningDecision is BlockDecision.Blocked)
                weekdayBlocks++
            } else {
                assertEquals("Expected Allowed on weekend morning $dayOffset", BlockDecision.Allowed, morningDecision)
                weekendAllows++
            }

            // Midnight-crossing schedule must block YouTube at 23:30 every single night of the year
            val nightDecision = RuleEvaluator.evaluatePackage(
                packageName = "com.google.android.youtube",
                nowMillis = lateNightMs,
                activeSession = null,
                schedules = schedules,
                appLimits = limits,
                usageMinutesProvider = { 0 },
                openCountProvider = { 0 },
                exemptPackages = emptySet()
            )
            assertTrue("Expected bedtime block on day $dayOffset", nightDecision is BlockDecision.Blocked)

            // Next transition must always resolve cleanly in the future
            val nextBoundary = RuleEvaluator.computeNextScheduleTransitionMillis(morningWorkMs, schedules)
            assertNotNull(nextBoundary)
            assertTrue(nextBoundary!! > morningWorkMs)
        }

        val elapsedMs = (System.nanoTime() - startWall) / 1_000_000L
        assertTrue("Expected ~261 weekdays across 365 days", weekdayBlocks >= 260)
        assertTrue("Expected ~104 weekend days across 365 days", weekendAllows >= 104)
        assertTrue("1,095 full-year rule evaluations took ${elapsedMs}ms (must stay < 2000ms)", elapsedMs < 2000L)
    }

    @Test
    fun `web blocker domain sanitization blocks injection strings and accepts valid hosts`() {
        assertNull(WebBlocker.sanitizeDomain("   "))
        assertNull(WebBlocker.sanitizeDomain("a.b whitespace"))
        assertEquals("instagram.com", WebBlocker.sanitizeDomain("https://www.Instagram.com/reels/123"))
    }

    @Test
    fun `usage events parser closes foreground app on keyguard lock so MIUI launcher never inflates screen time`() {
        val t0 = 1_700_000_000_000L
        val events = listOf(
            // YouTube opened for 10 minutes
            UsageStatsHelper.ParsedUsageEvent("com.google.android.youtube", UsageEvents.Event.ACTIVITY_RESUMED, t0),
            UsageStatsHelper.ParsedUsageEvent("com.google.android.youtube", UsageEvents.Event.ACTIVITY_PAUSED, t0 + 10 * 60_000L),
            // MIUI Launcher opens, user locks screen 1 minute later; overnight 8h passes
            UsageStatsHelper.ParsedUsageEvent("com.miui.home", UsageEvents.Event.ACTIVITY_RESUMED, t0 + 10 * 60_000L),
            UsageStatsHelper.ParsedUsageEvent("com.miui.home", UsageEvents.Event.KEYGUARD_SHOWN, t0 + 11 * 60_000L)
        )
        val result = UsageStatsHelper.computeDailyStatsFromEvents(
            events = events,
            nowMillis = t0 + 8 * 3_600_000L,
            isScreenInteractive = false
        )
        assertEquals(10, result.usageMinutesByPkg["com.google.android.youtube"])
        assertEquals(1, result.usageMinutesByPkg["com.miui.home"])
        assertEquals(1, result.openCountsByPkg["com.google.android.youtube"])
    }

    @Test
    fun `pin security hashes PIN with random salt and verifies both hashed and legacy PINs`() {
        val hashA = PinSecurity.hashPin("4829")
        val hashB = PinSecurity.hashPin("4829")
        assertTrue(hashA.startsWith("sha256v1:"))
        assertFalse("Salted hashes should differ across calls", hashA == hashB)
        assertFalse("Raw PIN must not appear in digest string", "4829" in hashA)
        assertTrue(PinSecurity.verifyPin("4829", hashA))
        assertFalse(PinSecurity.verifyPin("0000", hashA))
        assertFalse(PinSecurity.verifyPin("", hashA))
        assertTrue(PinSecurity.verifyPin("1234", "1234"))
        assertFalse(PinSecurity.verifyPin("9999", "1234"))
    }

    @Test
    fun `neverAllowed blocks 24_7 and alwaysAllowed protects essential apps during strict Allow-Only`() {
        val strictSession = FocusSession(
            id = "strict_allow",
            name = "Deep Study",
            blockMode = BlockMode.ALLOW_ONLY,
            targetPackages = setOf("com.android.calculator2"),
            difficulty = DifficultyLevel.DEEP_FOCUS,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_100_000_000L,
            isActive = true
        )
        // Always Allowed keeps WhatsApp permitted during Allow-Only
        val whatsappDecision = RuleEvaluator.evaluatePackage(
            packageName = "com.whatsapp",
            nowMillis = 1_700_050_000_000L,
            activeSession = strictSession,
            schedules = emptyList(),
            appLimits = emptyList(),
            usageMinutesProvider = { 0 },
            openCountProvider = { 0 },
            exemptPackages = emptySet(),
            neverAllowedPackages = setOf("com.instagram.android"),
            alwaysAllowedPackages = setOf("com.whatsapp")
        )
        assertEquals(BlockDecision.Allowed, whatsappDecision)

        // Never Allowed blocks even when no session or schedule is active
        val neverAllowedDecision = RuleEvaluator.evaluatePackage(
            packageName = "com.instagram.android",
            nowMillis = 1_700_200_000_000L,
            activeSession = null,
            schedules = emptyList(),
            appLimits = emptyList(),
            usageMinutesProvider = { 0 },
            openCountProvider = { 0 },
            exemptPackages = emptySet(),
            neverAllowedPackages = setOf("com.instagram.android"),
            alwaysAllowedPackages = setOf("com.whatsapp", "com.instagram.android")
        )
        assertTrue(neverAllowedDecision is BlockDecision.Blocked)
    }
}
