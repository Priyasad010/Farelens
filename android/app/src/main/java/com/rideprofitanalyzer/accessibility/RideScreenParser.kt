package com.rideprofitanalyzer.accessibility

import com.rideprofitanalyzer.data.model.VehicleType

/**
 * Finds the fare, distances and vehicle category in the text of a
 * ride-request screen. Pure Kotlin (no Android types), so it can be
 * unit-tested on the JVM.
 *
 * Works on the whole screen joined line by line, because apps often split
 * one visual line into several views. A real PickMe Driver request
 * (com.pickme.driver.byod, Nov 2026) reads, top to bottom:
 * ```
 * Google Map | Trip Declining Button
 * 26,762.45            <- big number view
 * LKR                  <- small currency view next to it
 * BIKE                 <- vehicle category of the request
 * Cash icon | Tap to accept | Circle Image
 * 2 min away (0.3 km)  <- distance to the pickup (NOT the trip)
 * Lower Street, Badulla | Circle Image
 * 7 hr 53 min  (394.19 km)  <- trip distance
 * Jaffna, Sri Lanka
 * ```
 */
object RideScreenParser {

    /** A vehicle category label found on the card, and what it maps to. */
    data class ServiceMatch(val label: String, val vehicleType: VehicleType)

    /** An amount with optional thousands separators and up to 2 decimals. */
    private const val AMOUNT = """(\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)"""
    private const val CURRENCY = """(?:LKR|Rs\.?|රු\.?)"""

    /** "26,762.45 LKR" / "26,762.45\nLKR": PickMe ride card (currency after). */
    private val FARE_CURRENCY_AFTER = Regex(
        """(?<![\d.,])$AMOUNT\s*$CURRENCY(?![A-Za-z])""",
        RegexOption.IGNORE_CASE,
    )

    /** "LKR 1,250.00" / "Rs.1250" (currency before). */
    private val FARE_CURRENCY_BEFORE = Regex(
        """$CURRENCY\s*$AMOUNT(?![\d,])""",
        RegexOption.IGNORE_CASE,
    )

    /** "394.19 km", "(0.3 km)", "12km". Group 1 = number. */
    private val DISTANCE = Regex("""(?<![\d.])(\d+(?:\.\d+)?)\s*km\b""", RegexOption.IGNORE_CASE)

    /**
     * Words near an amount that mean it is the driver's earnings or wallet,
     * not a ride fare (e.g. PickMe's "LKR 0.00 / Today's earnings" pill).
     */
    private val NOT_A_FARE = Regex("""today|earning|wallet|balance|commission""", RegexOption.IGNORE_CASE)

    /** Marks the pickup distance ("2 min away (0.3 km)"). */
    private val PICKUP_MARKER = Regex("""away""", RegexOption.IGNORE_CASE)

    /**
     * Vehicle category labels as shown on ride cards (matched as a whole
     * line, case-insensitive). Only PickMe's "BIKE" has been seen on a real
     * screen so far; the others are best guesses at PickMe / Uber service
     * names. TODO(calibration): confirm with real requests of each type.
     */
    private val SERVICE_LABELS: Map<String, VehicleType> = mapOf(
        "BIKE" to VehicleType.BIKE,
        "MOTO" to VehicleType.BIKE,
        "TUK" to VehicleType.TUK_TUK,
        "TUK TUK" to VehicleType.TUK_TUK,
        "TUKTUK" to VehicleType.TUK_TUK,
        "THREE WHEELER" to VehicleType.TUK_TUK,
        "FLEX" to VehicleType.ZIP,
        "ZIP" to VehicleType.ZIP,
        "NANO" to VehicleType.ZIP,
        "MINI" to VehicleType.CAR,
        "CAR" to VehicleType.CAR,
        "UBERX" to VehicleType.CAR,
        "SEDAN" to VehicleType.SEDAN,
        "PREMIER" to VehicleType.SEDAN,
        "COMFORT" to VehicleType.SEDAN,
        "MINIVAN" to VehicleType.VAN_XL,
        "VAN" to VehicleType.VAN_XL,
        "XL" to VehicleType.VAN_XL,
        "UBERXL" to VehicleType.VAN_XL,
        "DELIVERY" to VehicleType.COURIER,
        "COURIER" to VehicleType.COURIER,
        "PARCEL" to VehicleType.COURIER,
    )

    // Sanity bounds; values outside are treated as misreads.
    const val MIN_FARE_LKR = 50.0
    const val MAX_FARE_LKR = 500_000.0
    const val MIN_DISTANCE_KM = 0.1
    const val MAX_DISTANCE_KM = 1_000.0

    /**
     * The ride fare in LKR, or null if none is on screen.
     *
     * Prefers the "amount then currency" form used by PickMe's ride card,
     * then falls back to "currency then amount". Skips amounts next to
     * earnings words such as "Today".
     *
     * TODO(calibration): Uber Driver's format is not verified yet. Fare
     *  ranges ("LKR 1,200-1,400") currently give the lower bound.
     */
    fun findFare(texts: List<String>): Double? {
        val screen = texts.joinToString("\n")
        for (pattern in listOf(FARE_CURRENCY_AFTER, FARE_CURRENCY_BEFORE)) {
            for (match in pattern.findAll(screen)) {
                if (NOT_A_FARE.containsMatchIn(screen.linesWithNext(match.range))) continue
                val value = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: continue
                if (value in MIN_FARE_LKR..MAX_FARE_LKR) return value
            }
        }
        return null
    }

    /**
     * The trip distance in km, or null if none is on screen.
     *
     * Ride cards list the pickup first and the drop-off second, so this
     * takes the LAST km value on screen that is not the pickup distance.
     *
     * TODO(calibration): metre distances ("850 m") and Uber's "mi"/layout
     *  are not handled yet.
     */
    fun findTripDistanceKm(texts: List<String>): Double? {
        val screen = texts.joinToString("\n")
        return DISTANCE.findAll(screen)
            .filterNot { match -> screen.isPickupDistance(match.range.first) }
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .filter { it in MIN_DISTANCE_KM..MAX_DISTANCE_KM }
            .lastOrNull()
    }

    /**
     * The distance from the driver to the pickup in km ("2 min away
     * (0.3 km)"), or null if the screen doesn't show one.
     */
    fun findPickupDistanceKm(texts: List<String>): Double? {
        val screen = texts.joinToString("\n")
        return DISTANCE.findAll(screen)
            .filter { match -> screen.isPickupDistance(match.range.first) }
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .firstOrNull { it in 0.0..MAX_DISTANCE_KM }
    }

    /** "7 hr 53 min" / "1 hr" / "15 min": the hours and minutes parts of a duration. */
    private val HOURS = Regex("""(\d+)\s*(?:hrs?|hours?)\b""", RegexOption.IGNORE_CASE)
    private val MINUTES = Regex("""(\d+)\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE)

    /** A line that is only a distance, e.g. "(6.4 km)", the second half of a split trip line. */
    private val DISTANCE_ONLY_LINE = Regex("""^\(?\s*\d+(?:\.\d+)?\s*km\s*\)?$""", RegexOption.IGNORE_CASE)

    private const val MAX_TRIP_MINUTES = 24 * 60
    private const val MAX_PICKUP_MINUTES = 3 * 60

    /**
     * The trip duration in minutes ("7 hr 53 min  (394.19 km)" -> 473), or
     * null if the screen doesn't show one.
     *
     * The trip line is the last duration that is not the pickup ("... away") and
     * sits next to a distance: on the same line ("15 min (6.4 km)") or, when the
     * app splits it into two views, on the line just before the distance
     * ("15 min" / "(6.4 km)").
     */
    fun findTripMinutes(texts: List<String>): Int? {
        val lines = texts.flatMap { it.lines() }.map { it.trim() }
        var found: Int? = null
        for ((index, line) in lines.withIndex()) {
            if (PICKUP_MARKER.containsMatchIn(line)) continue
            val minutes = durationMinutes(line) ?: continue
            val distanceOnSameLine = DISTANCE.containsMatchIn(line)
            val distanceOnNextLine = lines.getOrNull(index + 1)?.let { DISTANCE_ONLY_LINE.matches(it) } == true
            if ((distanceOnSameLine || distanceOnNextLine) && minutes in 1..MAX_TRIP_MINUTES) found = minutes
        }
        return found
    }

    /**
     * Minutes until the driver reaches the pickup ("2 min away (0.3 km)" -> 2),
     * or null if the screen doesn't show one. Works when "3 min away" and its
     * distance are separate views.
     */
    fun findPickupMinutes(texts: List<String>): Int? =
        texts.asSequence()
            .flatMap { it.lineSequence() }
            .map { it.trim() }
            .filter { PICKUP_MARKER.containsMatchIn(it) }
            .mapNotNull { durationMinutes(it) }
            .firstOrNull { it in 0..MAX_PICKUP_MINUTES }

    /** Hours and minutes found in [line] as total minutes, or null if it has no duration. */
    private fun durationMinutes(line: String): Int? {
        val hours = HOURS.find(line)?.groupValues?.get(1)?.toIntOrNull()
        val minutes = MINUTES.find(line)?.groupValues?.get(1)?.toIntOrNull()
        if (hours == null && minutes == null) return null
        return (hours ?: 0) * 60 + (minutes ?: 0)
    }

    /**
     * The vehicle category the request is for, from a line that is exactly
     * a known label (e.g. "BIKE"), or null if none is found.
     */
    fun findVehicleType(texts: List<String>): ServiceMatch? =
        texts.asSequence()
            .flatMap { it.lineSequence() }
            .map { it.trim() }
            .firstNotNullOfOrNull { line ->
                SERVICE_LABELS[line.uppercase()]?.let { ServiceMatch(line, it) }
            }

    /**
     * True if the km value starting at [index] is the pickup distance:
     * "away" earlier on the same line ("2 min away (0.3 km)"), or, when the
     * app splits it into two views ("3 min away" / "(1.2 km)"), on the line
     * just before.
     */
    private fun String.isPickupDistance(index: Int): Boolean {
        val before = lineBefore(index)
        if (PICKUP_MARKER.containsMatchIn(before)) return true
        if (before.trim().isNotEmpty() && before.trim() != "(") return false
        val lineStart = lastIndexOf('\n', index - 1) + 1
        if (lineStart == 0) return false
        return PICKUP_MARKER.containsMatchIn(lineBefore(lineStart - 1))
    }

    /**
     * The whole line(s) [range] sits on, plus the line after: where a label
     * like "Today" goes under an earnings amount. The line before is left out
     * on purpose: on PickMe the earnings pill comes right before the fare.
     */
    private fun String.linesWithNext(range: IntRange): String {
        val start = lastIndexOf('\n', range.first - 1) + 1
        val matchLineEnd = indexOf('\n', range.last + 1).let { if (it == -1) length else it }
        val nextLineEnd = if (matchLineEnd >= length) length else indexOf('\n', matchLineEnd + 1).let { if (it == -1) length else it }
        return substring(start, nextLineEnd)
    }

    /** The part of the current line before [index]. */
    private fun String.lineBefore(index: Int): String =
        substring(lastIndexOf('\n', index - 1) + 1, index)
}
