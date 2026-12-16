package com.opalfocus.app.data.usage

import android.app.usage.UsageEvents
import com.opalfocus.app.data.usage.UsageStatsHelper.ParsedUsageEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageStatsHelperTest {

    @Test
    fun excludesPreMidnightMinutesAndCountsOnlyTodayPortion() {
        val midnight = 1_700_000_000_000L
        val events = listOf(
            // User opened TikTok 15m before midnight, paused 25m after midnight
            ParsedUsageEvent("com.zhiliaoapp.musically", UsageEvents.Event.ACTIVITY_RESUMED, midnight - 15 * 60_000L),
            ParsedUsageEvent("com.zhiliaoapp.musically", UsageEvents.Event.ACTIVITY_PAUSED, midnight + 25 * 60_000L)
        )

        val result = UsageStatsHelper.computeDailyStatsFromEvents(
            events = events,
            nowMillis = midnight + 60 * 60_000L,
            isScreenInteractive = true,
            dayStartMillis = midnight
        )

        assertEquals(25, result.usageMinutesByPkg["com.zhiliaoapp.musically"])
        // Open happened before today's midnight, so today's open count is 0
        assertNull(result.openCountsByPkg["com.zhiliaoapp.musically"])
    }

    @Test
    fun closesActiveAttributionOnScreenLockAndNonInteractive() {
        val t0 = 1_700_000_000_000L
        val events = listOf(
            ParsedUsageEvent("com.whatsapp", UsageEvents.Event.ACTIVITY_RESUMED, t0 + 1 * 60_000L),
            ParsedUsageEvent("com.miui.home", UsageEvents.Event.SCREEN_NON_INTERACTIVE, t0 + 11 * 60_000L)
        )

        val result = UsageStatsHelper.computeDailyStatsFromEvents(
            events = events,
            nowMillis = t0 + 240 * 60_000L,
            isScreenInteractive = false,
            dayStartMillis = t0
        )

        // Screen off stopped timing at 10 minutes even though hours passed afterward
        assertEquals(10, result.usageMinutesByPkg["com.whatsapp"])
        assertEquals(1, result.openCountsByPkg["com.whatsapp"])
    }

    @Test
    fun tracksSequentialAppSwitchesAccurately() {
        val t0 = 1_700_000_000_000L
        val events = listOf(
            ParsedUsageEvent("com.google.android.youtube", UsageEvents.Event.ACTIVITY_RESUMED, t0 + 0L),
            ParsedUsageEvent("com.whatsapp", UsageEvents.Event.ACTIVITY_RESUMED, t0 + 12 * 60_000L),
            ParsedUsageEvent("com.google.android.youtube", UsageEvents.Event.ACTIVITY_RESUMED, t0 + 20 * 60_000L),
            ParsedUsageEvent("com.google.android.youtube", UsageEvents.Event.ACTIVITY_PAUSED, t0 + 28 * 60_000L)
        )

        val result = UsageStatsHelper.computeDailyStatsFromEvents(
            events = events,
            nowMillis = t0 + 30 * 60_000L,
            isScreenInteractive = true,
            dayStartMillis = t0
        )

        assertEquals(20, result.usageMinutesByPkg["com.google.android.youtube"])
        assertEquals(8, result.usageMinutesByPkg["com.whatsapp"])
        assertEquals(2, result.openCountsByPkg["com.google.android.youtube"])
        assertEquals(1, result.openCountsByPkg["com.whatsapp"])
    }
}
