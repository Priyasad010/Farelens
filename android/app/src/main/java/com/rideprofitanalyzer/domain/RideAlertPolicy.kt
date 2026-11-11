package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.domain.model.RideData
import kotlin.math.roundToInt

/** What the driver chose to be told about each new ride request. */
data class RideAlertSettings(
    val vibrate: Boolean = true,
    val voice: Boolean = true,
    /** Voice also says profit per km, not just "good" / "loss". */
    val voiceSaysAmount: Boolean = true,
) {
    val anyEnabled: Boolean get() = vibrate || voice
}

/**
 * Pure rules for eyes-free ride alerts (no Android types, unit-tested on the
 * JVM). RideAlerter does the vibrating and speaking.
 */
object RideAlertPolicy {

    /**
     * A ride re-published within this window with the same platform, fare and
     * trip distance is the same request (e.g. its pickup distance updated as
     * the driver moved) and is not announced again.
     */
    const val REPEAT_WINDOW_MS = 60_000L

    /** Three long buzzes: unmistakable next to the one- and two-buzz rating rhythms. */
    val BIG_RIDE_VIBRATION: LongArray = longArrayOf(0, 500, 150, 500, 150, 500)

    /**
     * Vibration waveform (off/on millis, starting with a delay) for [level].
     * Distinct by rhythm, not strength, so it can be told apart in a pocket
     * or a phone mount:
     * - GREEN: one short buzz
     * - AMBER: two short buzzes
     * - RED:   one long buzz
     */
    fun vibrationPattern(level: ProfitabilityLevel): LongArray = when (level) {
        ProfitabilityLevel.GREEN -> longArrayOf(0, 150)
        ProfitabilityLevel.AMBER -> longArrayOf(0, 150, 150, 150)
        ProfitabilityLevel.RED -> longArrayOf(0, 700)
    }

    /**
     * What a driver actually gets: Pro hears the rating (and the amount),
     * Free only feels a vibration. Applied wherever an alert is played, so a
     * saved "voice on" setting does nothing after Pro ends.
     */
    fun effectiveSettings(settings: RideAlertSettings, isPro: Boolean): RideAlertSettings =
        if (isPro) settings else settings.copy(voice = false, voiceSaysAmount = false)

    /**
     * The buzz for [level]. Free drivers always get the same single short
     * buzz; the three distinct rhythms are part of Pro.
     */
    fun vibrationPattern(level: ProfitabilityLevel, simple: Boolean): LongArray =
        vibrationPattern(if (simple) ProfitabilityLevel.GREEN else level)

    /** True if [next] is the same request as [previous] and was already announced. */
    fun isRepeat(previous: RideData?, next: RideData): Boolean =
        previous != null &&
            previous.platform == next.platform &&
            previous.fare == next.fare &&
            previous.distanceKm == next.distanceKm &&
            next.capturedAtMillis - previous.capturedAtMillis in 0..REPEAT_WINDOW_MS

    /**
     * Whole rupees per km to speak, or null to say the rating only. Losses
     * (zero or negative) are never read out as a number: "loss" is clearer
     * than "minus twelve rupees per kilometre" while driving.
     */
    fun spokenAmount(profitPerKmDriven: Double, settings: RideAlertSettings): Int? {
        if (!settings.voiceSaysAmount) return null
        val rounded = profitPerKmDriven.roundToInt()
        return rounded.takeIf { it > 0 }
    }
}
