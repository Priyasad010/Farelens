package com.rideprofitanalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WeeklyReportTest {

    private val zone = ZoneId.of("Asia/Colombo")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0) =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private fun local(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone)

    // 2026-11-12 is a Thursday, so the next Monday is 2026-11-16.

    @Test
    fun `from midweek the next run is the coming Monday at 8`() {
        val next = local(WeeklyReport.nextRunMillis(at(2026, 11, 12, 15, 0), zone))
        assertEquals(DayOfWeek.MONDAY, next.dayOfWeek)
        assertEquals(LocalDate.of(2026, 11, 16), next.toLocalDate())
        assertEquals(8, next.hour)
        assertEquals(0, next.minute)
    }

    @Test
    fun `on Monday before 8 the run is that same morning`() {
        val next = local(WeeklyReport.nextRunMillis(at(2026, 11, 16, 6, 30), zone))
        assertEquals(LocalDate.of(2026, 11, 16), next.toLocalDate())
    }

    @Test
    fun `on Monday at or after 8 the run is next week, never doubled`() {
        assertEquals(LocalDate.of(2026, 11, 23), local(WeeklyReport.nextRunMillis(at(2026, 11, 16, 8, 0), zone)).toLocalDate())
        assertEquals(LocalDate.of(2026, 11, 23), local(WeeklyReport.nextRunMillis(at(2026, 11, 16, 20, 0), zone)).toLocalDate())
    }

    @Test
    fun `the report ends just before midnight of the run day`() {
        val run = at(2026, 11, 16, 8, 0)
        val end = WeeklyReport.reportEndMillis(run, zone)
        assertEquals(at(2026, 11, 16, 0, 0) - 1, end)
        assertEquals(LocalDate.of(2026, 11, 15), local(end).toLocalDate()) // the Sunday
    }

    private fun stats(requests: Int, taken: Int, profit: Double, daily: List<DayStats>) = HistoryStats(
        requestCount = requests,
        takenCount = taken,
        avgNetPerKmAll = null,
        avgNetPerKmTaken = null,
        takenProfitLkr = profit,
        takenWithoutProfit = 0,
        takenProfitHasEstimates = false,
        takenProfitPerHour = null,
        levelCounts = ProfitabilityLevel.entries.associateWith { 0 },
        platforms = emptyList(),
        daily = daily,
        bestTaken = null,
        worstTaken = null,
    )

    @Test
    fun `nothing is reported when no ride was even rated`() {
        assertNull(WeeklyReport.summarize(stats(0, 0, 0.0, emptyList())))
    }

    @Test
    fun `the best day is the one with the most profit among days with taken rides`() {
        val summary = WeeklyReport.summarize(
            stats(
                requests = 40, taken = 12, profit = 9000.0,
                daily = listOf(
                    DayStats(LocalDate.of(2026, 11, 10), 10, 3, 2500.0),
                    DayStats(LocalDate.of(2026, 11, 11), 20, 6, 5000.0),
                    DayStats(LocalDate.of(2026, 11, 12), 10, 3, 1500.0),
                    DayStats(LocalDate.of(2026, 11, 13), 5, 0, 0.0),
                ),
            ),
        )!!
        assertEquals(LocalDate.of(2026, 11, 11), summary.bestDay)
        assertEquals(5000.0, summary.bestDayProfitLkr, 1e-9)
        assertEquals(12, summary.takenCount)
    }

    @Test
    fun `a week with requests but no taken rides has no best day`() {
        val summary = WeeklyReport.summarize(
            stats(15, 0, 0.0, listOf(DayStats(LocalDate.of(2026, 11, 10), 15, 0, 0.0))),
        )!!
        assertNull(summary.bestDay)
        assertEquals(15, summary.requestCount)
        assertEquals(0, summary.takenCount)
    }
}
