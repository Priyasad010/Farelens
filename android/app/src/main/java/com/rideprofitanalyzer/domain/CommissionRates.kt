package com.rideprofitanalyzer.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** The two commission rates as percent text, ready for input fields: "15", "12.5". */
data class CommissionPercents(val pickme: String, val uber: String)

/**
 * Commission is the share of each fare the ride app keeps, so a wrong rate means
 * every profit figure on the overlay is wrong. This parses what the driver types
 * and turns stored fractions back into text. Pure Kotlin, unit-tested on the JVM.
 */
object CommissionRates {

    /** Upper bound that catches typos like "150"; no ride app keeps half the fare. */
    const val MAX_PERCENT = 50.0

    /**
     * "15", "12.5" or "12,5" -> the fraction 0.15 / 0.125, or null when it is not
     * a number from 0 to [MAX_PERCENT].
     */
    fun parsePercent(text: String): Double? {
        val value = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < 0.0 || value > MAX_PERCENT) return null
        return value / PERCENT
    }

    /** 0.15 -> "15", 0.125 -> "12.5", without float noise like 14.999999. */
    fun toPercentText(fraction: Double): String =
        BigDecimal(fraction * PERCENT).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    fun toPercents(pickmeFraction: Double, uberFraction: Double) =
        CommissionPercents(toPercentText(pickmeFraction), toPercentText(uberFraction))

    private const val PERCENT = 100.0
}
