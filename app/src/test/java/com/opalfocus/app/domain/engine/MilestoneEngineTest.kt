package com.opalfocus.app.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestoneEngineTest {

    @Test
    fun zeroProgressShowsZeroPercentAcrossAll25MilestonesAndProgressiveDimming() {
        val snapshot = MilestoneEngine.evaluate(streak = 0, cumulativeFocusMinutes = 0, todayFocusMinutes = 0)
        assertEquals(25, snapshot.totalCount)
        assertEquals(13, snapshot.streakStones.size)
        assertEquals(12, snapshot.focusHourStones.size)
        assertEquals(0, snapshot.collectedCount)
        assertEquals(0, snapshot.unrevealedCount)
        assertTrue(snapshot.allStones.all { it.revealState == MilestoneRevealState.LOCKED && !it.unlocked && it.ratio == 0f })

        // Progressive tier dimming: rows 0..3 -> 1.0, 0.85, 0.65, 0.45
        assertEquals(1.0f, snapshot.streakStones[0].dimAlpha, 0.001f)
        assertEquals(0.85f, snapshot.streakStones[3].dimAlpha, 0.001f)
        assertEquals(0.65f, snapshot.streakStones[6].dimAlpha, 0.001f)
        assertEquals(0.45f, snapshot.streakStones[9].dimAlpha, 0.001f)
    }

    @Test
    fun earnedMilestoneStaysUnrevealedUntilUserRevealsAndSupportsPluralLabels() {
        val unrevealed = MilestoneEngine.evaluate(streak = 0, cumulativeFocusMinutes = 45, todayFocusMinutes = 45)
        val first = unrevealed.streakStones.first()
        val driven = unrevealed.focusHourStones.first()

        assertTrue(first.unlocked)
        assertEquals(MilestoneRevealState.EARNED_UNREVEALED, first.revealState)
        assertEquals("Tap to reveal", first.progressText)
        assertEquals(1, unrevealed.unrevealedCount)

        // Reveal "First" manually
        val revealed = MilestoneEngine.evaluate(
            streak = 1,
            cumulativeFocusMinutes = 45,
            revealedIds = setOf("streak_1")
        )
        assertEquals(MilestoneRevealState.REVEALED, revealed.streakStones.first().revealState)
        assertEquals("1 day", revealed.streakStones.first().progressText)
        assertEquals(0, revealed.unrevealedCount)

        // Smooth sub-hour progression on "Driven" (45m / 600m = 0.075)
        assertFalse(driven.unlocked)
        assertEquals(0.075f, driven.ratio, 0.0005f)
        assertEquals("0/10 hours", driven.progressText)
    }

    @Test
    fun dayOneAndTwoFocusHoursMatchesExactProgressionAndPlurals() {
        val snapshot = MilestoneEngine.evaluate(streak = 1, cumulativeFocusMinutes = 120)
        val invested = snapshot.streakStones[1]
        val steadfast = snapshot.streakStones[2]
        val driven = snapshot.focusHourStones[0]

        assertEquals(1, snapshot.collectedCount)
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
                assertFalse("Expected streak milestone $index locked at ${dayReq - 1}d", before.streakStones[index].unlocked)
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
    fun fullCompletionAndRestoreRevealsAll25Milestones() {
        val unrevealedMax = MilestoneEngine.evaluate(streak = 1000, cumulativeFocusMinutes = 10_000 * 60)
        assertEquals(25, unrevealedMax.collectedCount)
        assertEquals(25, unrevealedMax.unrevealedCount)

        val allIds = unrevealedMax.allStones.map { it.definition.id }.toSet()
        val revealedMax = MilestoneEngine.evaluate(
            streak = 1000,
            cumulativeFocusMinutes = 10_000 * 60,
            revealedIds = allIds
        )
        assertEquals(25, revealedMax.collectedCount)
        assertEquals(0, revealedMax.unrevealedCount)
        assertTrue(revealedMax.allStones.all { it.revealState == MilestoneRevealState.REVEALED })
    }

    @Test
    fun autoCelebrationTriggersWhenSessionEndsOrAppOpensAndNeverInterruptsActiveSession() {
        val snapshot = MilestoneEngine.evaluate(
            streak = 3,
            cumulativeFocusMinutes = 180,
            revealedIds = setOf("streak_1")
        )

        // Suppressed during an active running Focus Session
        val duringActive = MilestoneEngine.findNextAutoCelebration(
            snapshot = snapshot,
            revealedIds = setOf("streak_1"),
            hasActiveSessionRunning = true
        )
        assertNull(duringActive)

        // Immediately pops on session end or app open for next unrevealed stone (streak_3),
        // carrying left (streak_1) and right (streak_7) neighbor preview stones
        val ready = MilestoneEngine.findNextAutoCelebration(
            snapshot = snapshot,
            revealedIds = setOf("streak_1"),
            hasActiveSessionRunning = false
        )
        assertNotNull(ready)
        assertEquals("streak_3", ready!!.stone.definition.id)
        assertEquals("streak_1", ready.previousUnlockedStone?.definition?.id)
        assertEquals("streak_7", ready.nextLockedStone?.definition?.id)

        // Skipping or revealing suppresses duplicate auto-pops
        assertNull(
            MilestoneEngine.findNextAutoCelebration(
                snapshot = snapshot,
                revealedIds = setOf("streak_1"),
                dismissedIds = setOf("streak_3"),
                hasActiveSessionRunning = false
            )
        )
        assertNull(
            MilestoneEngine.findNextAutoCelebration(
                snapshot = snapshot,
                revealedIds = setOf("streak_1", "streak_3"),
                hasActiveSessionRunning = false
            )
        )
    }
}
