package com.opalfocus.app.ui.components

/**
 * Pure Kotlin state machine governing the tactile Hold-To-Confirm interaction lifecycle:
 * Idle -> Holding -> Completed | Cancelled -> Idle.
 */
sealed interface HoldState {
    data object Idle : HoldState
    data class Holding(val progress: Float) : HoldState
    data object Completed : HoldState
    data object Cancelled : HoldState
}

class HoldButtonStateMachine {
    var state: HoldState = HoldState.Idle
        private set

    fun onPressDown(): HoldState {
        state = HoldState.Holding(0f)
        return state
    }

    fun onProgressTick(rawProgress: Float): HoldState {
        val current = state
        if (current !is HoldState.Holding) return current
        val clamped = rawProgress.coerceIn(0f, 1f)
        state = if (clamped >= 1f) HoldState.Completed else HoldState.Holding(clamped)
        return state
    }

    fun onReleaseBeforeComplete(): HoldState {
        if (state is HoldState.Holding) {
            state = HoldState.Cancelled
        }
        return state
    }

    fun onReset(): HoldState {
        state = HoldState.Idle
        return state
    }
}
