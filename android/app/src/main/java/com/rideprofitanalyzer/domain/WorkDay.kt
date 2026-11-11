package com.rideprofitanalyzer.domain

import java.time.Instant
import java.time.ZoneId

/**
 * The driver's "day" for the profit goal. Drivers who work past midnight want a
 * ride at 01:30 to count towards the evening they started, not the next day, so
 * a work day runs from a chosen hour (default 04:00) to the same hour the next day.
 * Pure Kotlin (time zone and clock are passed in), unit-tested on the JVM.
 */
object WorkDay {

    const val DEFAULT_START_HOUR = 4

    /**
     * When the work day containing [nowMillis] began: today at [startHour], or,
     * if it is still earlier than that today, yesterday at [startHour].
     * An out-of-range hour is clamped to 0-23.
     */
    fun startMillis(nowMillis: Long, zone: ZoneId, startHour: Int = DEFAULT_START_HOUR): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val todayStart = now.toLocalDate().atTime(startHour.coerceIn(0, 23), 0).atZone(zone)
        val start = if (now.isBefore(todayStart)) todayStart.minusDays(1) else todayStart
        return start.toInstant().toEpochMilli()
    }
}
