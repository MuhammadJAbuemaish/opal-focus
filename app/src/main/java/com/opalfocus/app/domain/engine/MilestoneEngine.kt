package com.opalfocus.app.domain.engine

import java.text.NumberFormat
import java.util.Locale

enum class MilestoneCategory {
    DAY_STREAK,
    FOCUS_HOURS
}

enum class MilestoneRevealState {
    LOCKED,
    EARNED_UNREVEALED,
    REVEALED
}

data class MilestoneDefinition(
    val id: String,
    val title: String,
    val titleAr: String,
    val category: MilestoneCategory,
    val threshold: Int,
    val variantIndex: Int
)

data class MilestoneProgress(
    val definition: MilestoneDefinition,
    val title: String,
    val currentValue: Int,
    val threshold: Int,
    val ratio: Float,
    val unlocked: Boolean,
    val revealState: MilestoneRevealState,
    val dimAlpha: Float,
    val progressText: String
)

data class MilestoneSnapshot(
    val streakStones: List<MilestoneProgress>,
    val focusHourStones: List<MilestoneProgress>,
    val summaryStrip: List<MilestoneProgress>,
    val allStones: List<MilestoneProgress>,
    val collectedCount: Int,
    val unrevealedCount: Int,
    val totalCount: Int,
    val effectiveStreak: Int,
    val effectiveFocusMinutes: Int,
    val effectiveHoursInt: Int
)

/**
 * Pure Kotlin Milestone & Gem state machine:
 * - 13 Day Streak stones: First (1d) -> Immortal (1,000d)
 * - 12 Focus Hours stones: Driven (10h) -> Masterful (10,000h)
 * Supports LOCKED -> EARNED_UNREVEALED ("Tap to reveal") -> REVEALED with progressive tier dimming.
 */
object MilestoneEngine {

    val DAY_STREAK_DEFINITIONS: List<MilestoneDefinition> = listOf(
        MilestoneDefinition("streak_1", "First", "الأول", MilestoneCategory.DAY_STREAK, 1, 0),
        MilestoneDefinition("streak_3", "Invested", "مستثمر", MilestoneCategory.DAY_STREAK, 3, 1),
        MilestoneDefinition("streak_7", "Steadfast", "ثابت", MilestoneCategory.DAY_STREAK, 7, 2),
        MilestoneDefinition("streak_30", "Radiant", "متألق", MilestoneCategory.DAY_STREAK, 30, 0),
        MilestoneDefinition("streak_60", "Prismatic", "منشوري", MilestoneCategory.DAY_STREAK, 60, 1),
        MilestoneDefinition("streak_90", "Legendary", "أسطوري", MilestoneCategory.DAY_STREAK, 90, 2),
        MilestoneDefinition("streak_100", "Consistent", "منتظم", MilestoneCategory.DAY_STREAK, 100, 0),
        MilestoneDefinition("streak_150", "Disciplined", "منضبط", MilestoneCategory.DAY_STREAK, 150, 1),
        MilestoneDefinition("streak_200", "Intentional", "واعي", MilestoneCategory.DAY_STREAK, 200, 2),
        MilestoneDefinition("streak_300", "Dedicated", "متفاني", MilestoneCategory.DAY_STREAK, 300, 0),
        MilestoneDefinition("streak_365", "Tenacious", "صلب", MilestoneCategory.DAY_STREAK, 365, 1),
        MilestoneDefinition("streak_500", "Transcendent", "متجاوز", MilestoneCategory.DAY_STREAK, 500, 2),
        MilestoneDefinition("streak_1000", "Immortal", "خالد", MilestoneCategory.DAY_STREAK, 1000, 0)
    )

    val FOCUS_HOUR_DEFINITIONS: List<MilestoneDefinition> = listOf(
        MilestoneDefinition("hours_10", "Driven", "شغوف", MilestoneCategory.FOCUS_HOURS, 10, 0),
        MilestoneDefinition("hours_24", "Persevering", "مثابر", MilestoneCategory.FOCUS_HOURS, 24, 1),
        MilestoneDefinition("hours_50", "Determined", "عازم", MilestoneCategory.FOCUS_HOURS, 50, 2),
        MilestoneDefinition("hours_100", "Diligent", "مجتهد", MilestoneCategory.FOCUS_HOURS, 100, 0),
        MilestoneDefinition("hours_250", "Resolute", "حازم", MilestoneCategory.FOCUS_HOURS, 250, 1),
        MilestoneDefinition("hours_500", "Dutiful", "ملتزم", MilestoneCategory.FOCUS_HOURS, 500, 2),
        MilestoneDefinition("hours_1000", "Devoted", "مخلص", MilestoneCategory.FOCUS_HOURS, 1000, 0),
        MilestoneDefinition("hours_2000", "Empowered", "ممكن", MilestoneCategory.FOCUS_HOURS, 2000, 1),
        MilestoneDefinition("hours_3000", "Awakened", "مستنير", MilestoneCategory.FOCUS_HOURS, 3000, 2),
        MilestoneDefinition("hours_5000", "Mythical", "ملحمي", MilestoneCategory.FOCUS_HOURS, 5000, 0),
        MilestoneDefinition("hours_8760", "Full Year", "عام كامل", MilestoneCategory.FOCUS_HOURS, 8760, 1),
        MilestoneDefinition("hours_10000", "Masterful", "متقن", MilestoneCategory.FOCUS_HOURS, 10000, 2)
    )

    private fun tierDimAlpha(indexInSection: Int): Float = when (indexInSection / 3) {
        0 -> 1.0f
        1 -> 0.85f
        2 -> 0.65f
        else -> 0.45f
    }

    fun evaluate(
        streak: Int,
        cumulativeFocusMinutes: Int,
        todayFocusMinutes: Int = 0,
        revealedIds: Set<String> = emptySet()
    ): MilestoneSnapshot {
        val effectiveFocusMinutes = maxOf(cumulativeFocusMinutes, todayFocusMinutes).coerceAtLeast(0)
        val effectiveHoursInt = effectiveFocusMinutes / 60
        val effectiveStreak = when {
            streak > 0 -> streak
            effectiveFocusMinutes > 0 -> 1
            else -> 0
        }
        val numFmt = NumberFormat.getIntegerInstance(Locale.US)

        val streakStones = DAY_STREAK_DEFINITIONS.mapIndexed { idx, def ->
            val currentDays = effectiveStreak.coerceAtMost(def.threshold)
            val earned = currentDays >= def.threshold
            val ratio = if (earned) 1f else (currentDays.toFloat() / def.threshold.toFloat()).coerceIn(0f, 1f)
            val state = when {
                !earned -> MilestoneRevealState.LOCKED
                def.id in revealedIds -> MilestoneRevealState.REVEALED
                else -> MilestoneRevealState.EARNED_UNREVEALED
            }
            val fmtCur = numFmt.format(currentDays)
            val fmtReq = numFmt.format(def.threshold)
            val label = when (state) {
                MilestoneRevealState.REVEALED -> if (def.threshold == 1) "1 day" else "$fmtReq days"
                MilestoneRevealState.EARNED_UNREVEALED -> "Tap to reveal"
                MilestoneRevealState.LOCKED -> if (def.threshold == 1) "$fmtCur/1 day" else "$fmtCur/$fmtReq days"
            }
            MilestoneProgress(
                definition = def,
                title = def.title,
                currentValue = currentDays,
                threshold = def.threshold,
                ratio = ratio,
                unlocked = earned,
                revealState = state,
                dimAlpha = if (state == MilestoneRevealState.LOCKED) tierDimAlpha(idx) else 1f,
                progressText = label
            )
        }

        val focusHourStones = FOCUS_HOUR_DEFINITIONS.mapIndexed { idx, def ->
            val targetMinutes = def.threshold.toLong() * 60L
            val earned = effectiveFocusMinutes.toLong() >= targetMinutes
            val currentHours = effectiveHoursInt.coerceAtMost(def.threshold)
            val ratio = if (earned) 1f else (effectiveFocusMinutes.toFloat() / targetMinutes.toFloat()).coerceIn(0f, 1f)
            val state = when {
                !earned -> MilestoneRevealState.LOCKED
                def.id in revealedIds -> MilestoneRevealState.REVEALED
                else -> MilestoneRevealState.EARNED_UNREVEALED
            }
            val fmtCur = numFmt.format(currentHours)
            val fmtReq = numFmt.format(def.threshold)
            val label = when (state) {
                MilestoneRevealState.REVEALED -> "$fmtReq hours"
                MilestoneRevealState.EARNED_UNREVEALED -> "Tap to reveal"
                MilestoneRevealState.LOCKED -> "$fmtCur/$fmtReq hours"
            }
            MilestoneProgress(
                definition = def,
                title = def.title,
                currentValue = currentHours,
                threshold = def.threshold,
                ratio = ratio,
                unlocked = earned,
                revealState = state,
                dimAlpha = if (state == MilestoneRevealState.LOCKED) tierDimAlpha(idx) else 1f,
                progressText = label
            )
        }

        val summaryStrip = listOf(
            streakStones[0],
            streakStones[1],
            streakStones[2],
            focusHourStones[0],
            focusHourStones[1]
        )
        val allStones = streakStones + focusHourStones

        return MilestoneSnapshot(
            streakStones = streakStones,
            focusHourStones = focusHourStones,
            summaryStrip = summaryStrip,
            allStones = allStones,
            collectedCount = allStones.count { it.unlocked },
            unrevealedCount = allStones.count { it.revealState == MilestoneRevealState.EARNED_UNREVEALED },
            totalCount = allStones.size,
            effectiveStreak = effectiveStreak,
            effectiveFocusMinutes = effectiveFocusMinutes,
            effectiveHoursInt = effectiveHoursInt
        )
    }

    data class AutoCelebrationTarget(
        val stone: MilestoneProgress,
        val previousUnlockedStone: MilestoneProgress?,
        val nextLockedStone: MilestoneProgress?
    )

    /**
     * Selects the next unrevealed earned milestone for Opal's fullscreen celebration overlay:
     * - Suppressed while a focus session is actively running so it never interrupts deep focus.
     * - Pops automatically when opening the app or immediately once an active focus session finishes.
     */
    fun findNextAutoCelebration(
        snapshot: MilestoneSnapshot,
        revealedIds: Set<String>,
        dismissedIds: Set<String> = emptySet(),
        hasActiveSessionRunning: Boolean = false
    ): AutoCelebrationTarget? {
        if (hasActiveSessionRunning) return null
        val ordered = snapshot.allStones
        val idx = ordered.indexOfFirst { stone ->
            stone.unlocked &&
                stone.definition.id !in revealedIds &&
                stone.definition.id !in dismissedIds
        }
        if (idx < 0) return null
        return AutoCelebrationTarget(
            stone = ordered[idx],
            previousUnlockedStone = ordered.take(idx).lastOrNull { it.unlocked },
            nextLockedStone = ordered.drop(idx + 1).firstOrNull { !it.unlocked }
        )
    }
}
