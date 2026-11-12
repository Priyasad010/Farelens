package com.rideprofitanalyzer.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** What the weekly notification says about the week that just ended. */
data class WeeklySummary(
    val requestCount: Int,
    val takenCount: Int,
    val takenProfitLkr: Double,
    /** The day with the most profit among days with taken rides, or null if none were taken. */
    val bestDay: LocalDate?,
    val bestDayProfitLkr: Double,
)

/**
 * Pure rules for the weekly summary notification (Pro): when it fires, which week it covers and
 * what it says. Android only schedules it and shows it (WeeklyReportWorker).
 */
object WeeklyReport {

    /** The notification arrives on Monday at this local hour: after the night shift, before the day starts. */
    const val SEND_HOUR = 8

    /**
     * The next Monday at [SEND_HOUR]:00 strictly after [nowMillis]. A time exactly at Monday 08:00
     * counts as already sent, so the following week is returned and the notification is not doubled.
     */
    fun nextRunMillis(nowMillis: Long, zone: ZoneId): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        var run = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(SEND_HOUR, 0).atZone(zone)
        if (!run.toInstant().isAfter(now.toInstant())) run = run.plusWeeks(1)
        return run.toInstant().toEpochMilli()
    }

    /**
     * The last instant of the week the report covers: just before local midnight of the run day.
     * Run on a Monday morning, the 7 days ending here are the Monday to Sunday that just finished.
     */
    fun reportEndMillis(runMillis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(runMillis).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli() - 1

    /** The week's numbers, or null when there was nothing to report (no ride was even rated). */
    fun summarize(stats: HistoryStats): WeeklySummary? {
        if (stats.requestCount == 0) return null
        val best = stats.daily.filter { it.takenCount > 0 }.maxByOrNull { it.takenProfitLkr }
        return WeeklySummary(
            requestCount = stats.requestCount,
            takenCount = stats.takenCount,
            takenProfitLkr = stats.takenProfitLkr,
            bestDay = best?.date,
            bestDayProfitLkr = best?.takenProfitLkr ?: 0.0,
        )
    }
}
