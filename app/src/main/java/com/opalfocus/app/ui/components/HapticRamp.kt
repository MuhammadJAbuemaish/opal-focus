package com.opalfocus.app.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Real VibratorManager/Vibrator rising-intensity waveform controller for HoldToConfirmButton.
 * Plays one amplitude-ramped waveform (~2s) with shrinking pulse gaps, falling back cleanly
 * when amplitude control is absent, and cancels immediately on release or view disposal.
 */
class HapticRampController(context: Context) {

    @Suppress("DEPRECATION")
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun startRamp(durationMillis: Int = 2000) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        cancel()

        // Subtle crisp micro-ticks ramping gently (18 -> 82) with narrowing wave gaps, matching Opal's light tactile feel
        val levels = intArrayOf(18, 26, 36, 48, 64, 82)
        val timings = ArrayList<Long>()
        val amplitudes = ArrayList<Int>()
        var elapsed = 0L
        val target = durationMillis.toLong().coerceAtLeast(600L)
        var stepIdx = 0

        while (elapsed < target) {
            val amp = levels[stepIdx.coerceAtMost(levels.lastIndex)]
            val pulseMs = 12L
            // Shrinking gap creates a delicate accelerating tick sensation without heavy buzzing
            val gapMs = when {
                stepIdx == 0 -> 150L
                stepIdx == 1 -> 125L
                stepIdx == 2 -> 100L
                stepIdx == 3 -> 80L
                stepIdx == 4 -> 65L
                else -> 50L
            }
            if (elapsed < target) {
                timings.add(pulseMs)
                amplitudes.add(amp)
                elapsed += pulseMs
                if (elapsed < target) {
                    timings.add(gapMs)
                    amplitudes.add(0)
                    elapsed += gapMs
                }
            }
            stepIdx++
        }

        val timingArr = timings.toLongArray()
        val ampArr = amplitudes.toIntArray()

        runCatching {
            if (vib.hasAmplitudeControl()) {
                vib.vibrate(VibrationEffect.createWaveform(timingArr, ampArr, -1))
            } else {
                vib.vibrate(VibrationEffect.createWaveform(timingArr, -1))
            }
        }
    }

    fun playConfirmClick() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        cancel()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                vib.vibrate(VibrationEffect.createOneShot(18L, 70))
            }
        }
    }

    fun cancel() {
        runCatching { vibrator?.cancel() }
    }
}
