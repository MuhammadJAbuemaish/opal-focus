package com.opalfocus.app.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestoneEngineTest {

    @Test
    fun zeroProgressShowsZeroPercentAcrossAll25Milestones() {
        val snapshot = MilestoneEngine.evaluate(streak = 0, cumulativeFocusMinutes = 0, todayFocusMinutes = 0)
        assertEquals(25, snapshot.totalCount)
        assertEquals(13, snapshot.streakStones.size)
        assertEquals(12, snapshot.focusHourStones.size)
        assertEquals(0, snapshot.collectedCount)
        assertTrue(snapshot.allStones.all { !it.unlocked && it.ratio == 0f })
    }

    @Test
    fun subHourSessionSmoothlyAdvancesFirstAndDrivenProgress() {
        val snapshot = MilestoneEngine.evaluate(streak = 0, cumulativeFocusMinutes = 45, todayFocusMinutes = 45)
        val first = snapshot.streakStones.first()
        val driven = snapshot.focusHourStones.first()

        assertTrue(first.unlocked)
        assertEquals(1f, first.ratio, 0.0001f)
        assertEquals("First", first.title)

        // 45m out of 10 hours (600m) = 0.075 smooth progress
        assertFalse(driven.unlocked)
        assertEquals(0.075f, driven.ratio, 0.0005f)
        assertEquals("0/10 hours", driven.progressText)
        assertEquals(1, snapshot.collectedCount)
    }

    @Test
    fun dayOneAndTwoFocusHoursMatchesExactScreenshotProgression() {
        val snapshot = MilestoneEngine.evaluate(streak = 1, cumulativeFocusMinutes = 120)
        val invested = snapshot.streakStones[1]
        val steadfast = snapshot.streakStones[2]
        val driven = snapshot.focusHourStones[0]

        assertEquals(1, snapshot.collectedCount) // First unlocked
        assertEquals("1/3 days", invested.progressText)
        assertEquals(1f / 3f, invested.ratio, 0.001f)
        assertEquals("1/7 days", steadfast.progressText)
        assertEquals(1f / 7f, steadfast.ratio, 0.001f)
        assertEquals("2/10 hours", driven.progressText)
        assertEquals(0.2f, driven.ratio, 0.001f)
    }

    @Test
    fun everyStreakMilestoneUnlocksSequentiallyThroughImmortal1000Days() {
        val thresholds = listOf(1, 3, 7, 30, 60, 90, 100, 150, 200, 300, 365, 500, 1000)
        thresholds.forEachIndexed { index, dayReq ->
            val before = MilestoneEngine.evaluate(streak = dayReq - 1, cumulativeFocusMinutes = 0)
            if (dayReq > 1) {
                assertFalse("Expected streak milestone ${index} locked at ${dayReq - 1}d", before.streakStones[index].unlocked)
            }
            val atThreshold = MilestoneEngine.evaluate(streak = dayReq, cumulativeFocusMinutes = 0)
            for (i in 0..index) {
                assertTrue("Expected streak milestone $i unlocked at ${dayReq}d", atThreshold.streakStones[i].unlocked)
                assertEquals(1f, atThreshold.streakStones[i].ratio, 0.0001f)
            }
        }
    }

    @Test
    fun everyFocusHourMilestoneUnlocksSequentiallyThroughMasterful10000Hours() {
        val thresholds = listOf(10, 24, 50, 100, 250, 500, 1000, 2000, 3000, 5000, 8760, 10000)
        thresholds.forEachIndexed { index, hourReq ->
            val oneMinuteBefore = MilestoneEngine.evaluate(streak = 1, cumulativeFocusMinutes = hourReq * 60 - 1)
            assertFalse("Expected hours milestone $index locked 1m before ${hourReq}h", oneMinuteBefore.focusHourStones[index].unlocked)

            val atThreshold = MilestoneEngine.evaluate(streak = 1, cumulativeFocusMinutes = hourReq * 60)
            for (i in 0..index) {
                assertTrue("Expected hours milestone $i unlocked at ${hourReq}h", atThreshold.focusHourStones[i].unlocked)
                assertEquals(1f, atThreshold.focusHourStones[i].ratio, 0.0001f)
            }
        }
    }

    @Test
    fun fullCompletionUnlocksAll25Milestones() {
        val maxSnapshot = MilestoneEngine.evaluate(
            streak = 1000,
            cumulativeFocusMinutes = 10_000 * 60
        )
        assertEquals(25, maxSnapshot.totalCount)
        assertEquals(25, maxSnapshot.collectedCount)
        assertTrue(maxSnapshot.allStones.all { it.unlocked && it.ratio == 1f })
    }
}
