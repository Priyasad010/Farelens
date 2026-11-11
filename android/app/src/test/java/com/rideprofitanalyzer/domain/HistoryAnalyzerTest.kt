package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.domain.model.RidePlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class HistoryAnalyzerTest {

    private val colombo = ZoneId.of("Asia/Colombo") // UTC+5:30, no daylight saving

    /** Wed 11 Nov 2026, 20:00 in Sri Lanka. */
    private val now = at(2026, 11, 11, 20, 0)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, colombo).toInstant().toEpochMilli()

    private var nextId = 1L

    private fun trip(
        capturedAt: Long,
        perKm: Double = 50.0,
        level: ProfitabilityLevel = ProfitabilityLevel.GREEN,
        platform: RidePlatform = RidePlatform.PICKME,
        accepted: Boolean = false,
        profit: Double? = null,
        estimated: Boolean = false,
        tripMinutes: Int? = null,
        pickupMinutes: Int? = null,
    ) = TripLog(
        id = nextId++,
        platform = platform,
        vehicleType = VehicleType.TUK_TUK,
        fare = 500.0,
        distanceKm = 5.0,
        netProfitPerKm = perKm,
        profitabilityLevel = level,
        capturedAtMillis = capturedAt,
        profitLkr = profit,
        profitEstimated = estimated,
        tripMinutes = tripMinutes,
        pickupMinutes = pickupMinutes,
        accepted = accepted,
    )

    private fun analyze(trips: List<TripLog>, period: HistoryPeriod = HistoryPeriod.DAY) =
        HistoryAnalyzer.analyze(trips, period, now, colombo)

    @Test
    fun `no rides gives zeros and nulls, and one empty bar per day`() {
        val s = analyze(emptyList(), HistoryPeriod.WEEK)
        assertEquals(0, s.requestCount)
        assertEquals(0, s.takenCount)
        assertNull(s.takenPercent)
        assertNull(s.avgNetPerKmAll)
        assertNull(s.avgNetPerKmTaken)
        assertNull(s.takenProfitPerHour)
        assertNull(s.bestTaken)
        assertEquals(0.0, s.takenProfitLkr, 0.0)
        assertEquals(7, s.daily.size)
        assertTrue(s.daily.all { it.requestCount == 0 })
        assertEquals(ProfitabilityLevel.entries.toSet(), s.levelCounts.keys)
        assertTrue(s.platforms.isEmpty())
    }

    @Test
    fun `requests and taken rides are counted separately`() {
        val trips = listOf(
            trip(at(2026, 11, 11, 8, 0), accepted = true),
            trip(at(2026, 11, 11, 9, 0)),
            trip(at(2026, 11, 11, 10, 0)),
            trip(at(2026, 11, 11, 11, 0), accepted = true),
        )
        val s = analyze(trips)
        assertEquals(4, s.requestCount)
        assertEquals(2, s.takenCount)
        assertEquals(50, s.takenPercent)
    }

    @Test
    fun `averages per km use requests for the offer and taken rides for what was done`() {
        val trips = listOf(
            trip(at(2026, 11, 11, 8, 0), perKm = 80.0, accepted = true),
            trip(at(2026, 11, 11, 9, 0), perKm = 20.0),
            trip(at(2026, 11, 11, 10, 0), perKm = 50.0),
        )
        val s = analyze(trips)
        assertEquals(50.0, s.avgNetPerKmAll!!, 0.001)
        assertEquals(80.0, s.avgNetPerKmTaken!!, 0.001)
    }

    @Test
    fun `taken profit sums rupees and reports rides with no known profit`() {
        val trips = listOf(
            trip(at(2026, 11, 11, 8, 0), accepted = true, profit = 400.0),
            trip(at(2026, 11, 11, 9, 0), accepted = true, profit = 150.5),
            trip(at(2026, 11, 11, 10, 0), accepted = true, profit = null),
            trip(at(2026, 11, 11, 11, 0), accepted = false, profit = 999.0), // not taken: not counted
        )
        val s = analyze(trips)
        assertEquals(550.5, s.takenProfitLkr, 0.001)
        assertEquals(1, s.takenWithoutProfit)
        assertFalse(s.takenProfitHasEstimates)
    }

    @Test
    fun `an estimated profit is flagged`() {
        val s = analyze(listOf(trip(at(2026, 11, 11, 8, 0), accepted = true, profit = 300.0, estimated = true)))
        assertTrue(s.takenProfitHasEstimates)
    }

    @Test
    fun `profit per hour uses only taken rides that have a trip time`() {
        val trips = listOf(
            trip(at(2026, 11, 11, 8, 0), accepted = true, profit = 400.0, tripMinutes = 20, pickupMinutes = 10),
            trip(at(2026, 11, 11, 9, 0), accepted = true, profit = 200.0, tripMinutes = 30, pickupMinutes = null),
            trip(at(2026, 11, 11, 10, 0), accepted = true, profit = 5_000.0, tripMinutes = null), // no time: left out
            trip(at(2026, 11, 11, 11, 0), accepted = false, profit = 5_000.0, tripMinutes = 10),
        )
        // (400 + 200) over (30 + 30) minutes = 1 hour.
        assertEquals(600.0, analyze(trips).takenProfitPerHour!!, 0.001)
    }

    @Test
    fun `no timed taken ride means no profit per hour`() {
        val s = analyze(listOf(trip(at(2026, 11, 11, 8, 0), accepted = true, profit = 400.0, tripMinutes = null)))
        assertNull(s.takenProfitPerHour)
    }

    @Test
    fun `ratings are counted over all requests`() {
        val trips = listOf(
            trip(at(2026, 11, 11, 8, 0), level = ProfitabilityLevel.GREEN),
            trip(at(2026, 11, 11, 9, 0), level = ProfitabilityLevel.GREEN),
            trip(at(2026, 11, 11, 10, 0), level = ProfitabilityLevel.AMBER),
        )
        val c = analyze(trips).levelCounts
        assertEquals(2, c[ProfitabilityLevel.GREEN])
        assertEquals(1, c[ProfitabilityLevel.AMBER])
        assertEquals(0, c[ProfitabilityLevel.RED])
    }

    @Test
    fun `platforms are compared`() {
        val trips = listOf(
            trip(at(2026, 11, 11, 8, 0), platform = RidePlatform.PICKME, perKm = 60.0, accepted = true),
            trip(at(2026, 11, 11, 9, 0), platform = RidePlatform.PICKME, perKm = 40.0),
            trip(at(2026, 11, 11, 10, 0), platform = RidePlatform.UBER, perKm = 30.0),
        )
        val p = analyze(trips).platforms
        assertEquals(listOf(RidePlatform.PICKME, RidePlatform.UBER), p.map { it.platform })
        assertEquals(2, p[0].requestCount)
        assertEquals(1, p[0].takenCount)
        assertEquals(50.0, p[0].avgNetPerKm!!, 0.001)
        assertEquals(30.0, p[1].avgNetPerKm!!, 0.001)
    }

    @Test
    fun `a platform with no requests is not listed`() {
        val p = analyze(listOf(trip(at(2026, 11, 11, 8, 0), platform = RidePlatform.UBER))).platforms
        assertEquals(listOf(RidePlatform.UBER), p.map { it.platform })
    }

    @Test
    fun `days change at local midnight, not at UTC midnight`() {
        // 23:50 on the 10th and 00:15 on the 11th in Sri Lanka are 18:20Z and 18:45Z on the 10th.
        val late10th = trip(at(2026, 11, 10, 23, 50), accepted = true, profit = 100.0)
        val early11th = trip(at(2026, 11, 11, 0, 15), accepted = true, profit = 200.0)
        val daily = analyze(listOf(late10th, early11th), HistoryPeriod.WEEK).daily
        assertEquals(LocalDate.of(2026, 11, 11), daily.last().date)
        assertEquals(1, daily.last().takenCount)
        assertEquals(200.0, daily.last().takenProfitLkr, 0.001)
        assertEquals(LocalDate.of(2026, 11, 10), daily[daily.size - 2].date)
        assertEquals(100.0, daily[daily.size - 2].takenProfitLkr, 0.001)
    }

    @Test
    fun `the day period only covers today`() {
        val trips = listOf(
            trip(at(2026, 11, 10, 22, 0)), // yesterday
            trip(at(2026, 11, 11, 7, 0)),
        )
        val s = analyze(trips, HistoryPeriod.DAY)
        assertEquals(1, s.requestCount)
        assertEquals(1, s.daily.size)
    }

    @Test
    fun `the week is the last 7 days including today, the month the last 30`() {
        val sixDaysAgo = trip(at(2026, 11, 5, 6, 0))
        val sevenDaysAgo = trip(at(2026, 11, 4, 23, 0))
        val twentyNineDaysAgo = trip(at(2026, 10, 13, 6, 0))
        val thirtyDaysAgo = trip(at(2026, 10, 12, 23, 0))
        val all = listOf(sixDaysAgo, sevenDaysAgo, twentyNineDaysAgo, thirtyDaysAgo)

        val week = analyze(all, HistoryPeriod.WEEK)
        assertEquals(1, week.requestCount)
        assertEquals(7, week.daily.size)
        assertEquals(LocalDate.of(2026, 11, 5), week.daily.first().date)

        val month = analyze(all, HistoryPeriod.MONTH)
        assertEquals(3, month.requestCount)
        assertEquals(30, month.daily.size)
        assertEquals(LocalDate.of(2026, 10, 13), month.daily.first().date)
    }

    @Test
    fun `rides in the future are not counted`() {
        assertEquals(0, analyze(listOf(trip(now + 60_000))).requestCount)
    }

    @Test
    fun `best and worst taken rides ignore requests that were not taken`() {
        val best = trip(at(2026, 11, 11, 8, 0), perKm = 90.0, accepted = true)
        val worst = trip(at(2026, 11, 11, 9, 0), perKm = 10.0, accepted = true)
        val skippedGem = trip(at(2026, 11, 11, 10, 0), perKm = 200.0, accepted = false)
        val s = analyze(listOf(best, worst, skippedGem))
        assertEquals(best.id, s.bestTaken!!.id)
        assertEquals(worst.id, s.worstTaken!!.id)
        assertNotNull(s.bestTaken)
    }

    @Test
    fun `period start is local midnight`() {
        assertEquals(at(2026, 11, 11, 0, 0), HistoryAnalyzer.periodStartMillis(HistoryPeriod.DAY, now, colombo))
        assertEquals(at(2026, 11, 5, 0, 0), HistoryAnalyzer.periodStartMillis(HistoryPeriod.WEEK, now, colombo))
    }
}
