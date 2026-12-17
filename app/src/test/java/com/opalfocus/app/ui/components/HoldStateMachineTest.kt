package com.opalfocus.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldStateMachineTest {

    @Test
    fun idleToHoldingToCompletedFlow() {
        val sm = HoldButtonStateMachine()
        assertTrue(sm.state is HoldState.Idle)

        assertTrue(sm.onPressDown() is HoldState.Holding)
        val mid = sm.onProgressTick(0.45f)
        assertTrue(mid is HoldState.Holding)
        assertEquals(0.45f, (mid as HoldState.Holding).progress, 0.001f)

        assertTrue(sm.onProgressTick(1.0f) is HoldState.Completed)
        assertTrue(sm.onReset() is HoldState.Idle)
    }

    @Test
    fun earlyReleaseTransitionsToCancelledAndDoesNotComplete() {
        val sm = HoldButtonStateMachine()
        sm.onPressDown()
        sm.onProgressTick(0.62f)
        val afterRelease = sm.onReleaseBeforeComplete()
        assertTrue(afterRelease is HoldState.Cancelled)
        assertTrue(sm.onProgressTick(1.0f) is HoldState.Cancelled)
        assertTrue(sm.onReset() is HoldState.Idle)
    }
}
