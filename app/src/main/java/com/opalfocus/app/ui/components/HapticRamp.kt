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

        // Ramping steps (>=1.4x factor per step: 33 -> 51 -> 75 -> 113 -> 170 -> 255) with narrowing wave gaps
        val levels = intArrayOf(33, 51, 75, 113, 170, 255)
        val timings = ArrayList<Long>()
        val amplitudes = ArrayList<Int>()
        var elapsed = 0L
        val target = durationMillis.toLong().coerceAtLeast(600L)
        var stepIdx = 0

        while (elapsed < target) {
            val amp = levels[stepIdx.coerceAtMost(levels.lastIndex)]
            val pulseMs = 46L
            // Shrinking gap creates a tangible wave-acceleration sensation as fill advances
            val gapMs = when {
                stepIdx == 0 -> 140L
                stepIdx == 1 -> 110L
                stepIdx == 2 -> 80L
                stepIdx == 3 -> 55L
                stepIdx == 4 -> 35L
                else -> 20L
            }
            val subPulses = 2
            repeat(subPulses) {
                if (elapsed >= target) return@repeat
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
                // Fallback binary ON/OFF escalating cadence for devices without amplitude control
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
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                vib.vibrate(VibrationEffect.createOneShot(45L, 255))
            }
        }
    }

    fun cancel() {
        runCatching { vibrator?.cancel() }
    }
}
