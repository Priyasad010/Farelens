package com.rideprofitanalyzer.domain

import kotlin.math.floor

/**
 * "Big ride" alert (Pro): the driver sets one or more limits, and a request that reaches ANY of
 * them gets a special buzz, a spoken "big ride" and a gold banner on the card, so it is noticed
 * in a second and taken by hand. A limit of 0 means that limit is not used.
 */
data class BigRideRule(
    val enabled: Boolean = false,
    /** Trip distance in km at or above which a ride counts as big. */
    val minTripKm: Double = 0.0,
    /** Total fare in LKR at or above which a ride counts as big. */
    val minFareLkr: Double = 0.0,
    /** Net profit per km driven (LKR) at or above which a ride counts as big. */
    val minProfitPerKm: Double = 0.0,
) {
    val hasLimits: Boolean get() = minTripKm > 0 || minFareLkr > 0 || minProfitPerKm > 0
}

object BigRide {
    const val MAX_LIMIT = 1_000_000.0

    private val THOUSANDS = Regex("""\d{1,3}(,\d{3})+(\.\d+)?""")

    /** True when the rule is on and the ride reaches at least one of its limits. */
    fun matches(rule: BigRideRule, tripKm: Double, fareLkr: Double, profitPerKmDriven: Double): Boolean {
        if (!rule.enabled || !rule.hasLimits) return false
        return (rule.minTripKm > 0 && tripKm >= rule.minTripKm) ||
            (rule.minFareLkr > 0 && fareLkr >= rule.minFareLkr) ||
            (rule.minProfitPerKm > 0 && profitPerKmDriven >= rule.minProfitPerKm)
    }

    /**
     * A limit typed by the driver. Blank means "not used" (0). Accepts "25", "12.5", "12,5" and
     * "5,000" (a comma followed by exactly three digits is a thousands separator). Null if invalid.
     */
    fun parseLimit(text: String): Double? {
        val cleaned = text.trim().replace(" ", "")
        if (cleaned.isEmpty()) return 0.0
        val normalized = if (THOUSANDS.matches(cleaned)) cleaned.replace(",", "") else cleaned.replace(',', '.')
        val value = normalized.toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() && it in 0.0..MAX_LIMIT }
    }

    /** A limit as clean text for a field: 25.0 -> "25", 12.5 -> "12.5", 0 -> "". */
    fun limitText(value: Double): String = when {
        value <= 0.0 -> ""
        value == floor(value) -> value.toLong().toString()
        else -> value.toString()
    }
}
