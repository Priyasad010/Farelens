package com.rideprofitanalyzer.domain

import kotlin.math.roundToInt

/**
 * How far the driver is towards today's profit goal.
 *
 * @property takenProfitLkr rupee profit of the rides ticked as taken in the work day.
 * @property adjustmentsLkr profit added (or corrected, if negative) by hand, same work day.
 */
data class GoalProgress(
    val goalLkr: Long,
    val takenProfitLkr: Double,
    val adjustmentsLkr: Double,
    /** How many hand entries there are today, to know whether "undo" has anything to undo. */
    val adjustmentCount: Int,
) {
    /** What counts towards the goal. Can be negative after a bad ride or a correction. */
    val earnedLkr: Double get() = takenProfitLkr + adjustmentsLkr

    /** 0.0-1.0 for the progress bar (never negative, never past full). */
    val fraction: Float get() = (earnedLkr / goalLkr).toFloat().coerceIn(0f, 1f)

    /** Whole percent, 0 or more; goes past 100 once the goal is beaten. */
    val percent: Int get() = (earnedLkr * 100.0 / goalLkr).roundToInt().coerceAtLeast(0)

    /** Rupees still missing, 0 once the goal is reached. */
    val remainingLkr: Double get() = (goalLkr - earnedLkr).coerceAtLeast(0.0)

    val reached: Boolean get() = earnedLkr >= goalLkr
}

object ProfitGoal {

    const val MAX_GOAL_LKR = 1_000_000L

    /** Largest hand entry accepted, a guard against a typo with extra zeros. */
    const val MAX_ADJUSTMENT_LKR = 1_000_000.0

    /** Progress towards [goalLkr], or null when no goal is set (0 or less). */
    fun progress(goalLkr: Long, takenProfitLkr: Double, adjustmentsLkr: Double, adjustmentCount: Int): GoalProgress? =
        if (goalLkr <= 0) null else GoalProgress(goalLkr, takenProfitLkr, adjustmentsLkr, adjustmentCount)

    /** A goal typed by the driver: blank means "off" (0), digits and commas are allowed. Null if invalid. */
    fun parseGoal(text: String): Long? {
        val cleaned = text.trim().replace(",", "")
        if (cleaned.isEmpty()) return 0L
        val value = cleaned.toLongOrNull() ?: return null
        return value.takeIf { it in 0..MAX_GOAL_LKR }
    }

    /** A hand entry typed by the driver, with an optional sign. Null if it is not a usable amount. */
    fun parseAdjustment(text: String): Double? {
        val value = text.trim().replace(",", "").toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() && it != 0.0 && kotlin.math.abs(it) <= MAX_ADJUSTMENT_LKR }
    }
}
