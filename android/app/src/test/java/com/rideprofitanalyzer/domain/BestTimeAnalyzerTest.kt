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
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class BestTimeAnalyzerTest {

    private val colombo = ZoneId.of("Asia/Colombo")

    /** Wed 11 Nov 2026, 20:00 in Sri Lanka. Mondays before that: 9 Nov, 2 Nov, 26 Oct. */
    private val now = at(2026, 11, 11, 20, 0)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, colombo).toInstant().toEpochMilli()

    private var nextId = 1L

    private fun ride(
        capturedAt: Long,
        perKm: Double,
        profit: Double? = null,
        tripMinutes: Int? = null,
        pickupMinutes: Int? = null,
    ) = TripLog(
        id = nextId++,
        platform = RidePlatform.PICKME,
        vehicleType = VehicleType.TUK_TUK,
        fare = 500.0,
        distanceKm = 5.0,
        netProfitPerKm = perKm,
        profitabilityLevel = ProfitabilityLevel.GREEN,
        capturedAtMillis = capturedAt,
        profitLkr = profit,
        tripMinutes = tripMinutes,
        pickupMinutes = pickupMinutes,
    )

    /** [count] rides spread over the first minutes of [hour] on a date. */
    private fun ridesAt(year: Int, month: Int, day: Int, hour: Int, count: Int, perKm: Double) =
        (0 until count).map { ride(at(year, month, day, hour, it % 50), perKm) }

    /**
     * 30 rides at 80/km on three Mondays at 08:xx, and 36 rides at 40/km on six
     * other days at 14:xx. 66 rides over 9 days; overall mean = 3840 / 66.
     */
    private fun readyLog(): List<TripLog> {
        val mondays = listOf(9 to 11, 2 to 11, 26 to 10)
        val good = mondays.flatMap { (day, month) -> ridesAt(2026, month, day, 8, 10, perKm = 80.0) }
        val ordinary = (3..8).flatMap { day -> ridesAt(2026, 11, day, 14, 6, perKm = 40.0) }
        return good + ordinary
    }

    @Test
    fun `an empty log is not ready and has no average`() {
        val r = BestTimeAnalyzer.analyze(emptyList(), now, colombo)
        assertFalse(r.ready)
        assertEquals(0.0, r.progress, 0.0)
        assertNull(r.overallAvgNetPerKm)
        assertTrue(r.topSlots.isEmpty())
        assertEquals(24, r.byHour.size)
        assertEquals(7, r.byDay.size)
        assertTrue(r.byHour.all { it.avgNetPerKm == null && !it.reliable })
    }

    @Test
    fun `too few rides or too few days is not ready, with progress`() {
        // 30 rides on 3 days: half the rides needed, under half the days.
        val log = (1..3).flatMap { day -> ridesAt(2026, 11, day, 9, 10, perKm = 50.0) }
        val r = BestTimeAnalyzer.analyze(log, now, colombo)
        assertFalse(r.ready)
        assertEquals(30, r.totalRequests)
        assertEquals(3, r.distinctDays)
        assertEquals(3.0 / 7.0, r.progress, 0.001) // days are the slower of the two
        assertTrue(r.topSlots.isEmpty())
    }

    @Test
    fun `plenty of rides on one day is still not ready`() {
        val log = ridesAt(2026, 11, 10, 9, 80, perKm = 50.0)
        assertFalse(BestTimeAnalyzer.analyze(log, now, colombo).ready)
    }

    @Test
    fun `a clearly better block is the best time`() {
        val r = BestTimeAnalyzer.analyze(readyLog(), now, colombo)
        assertTrue(r.ready)
        assertEquals(66, r.totalRequests)
        assertEquals(9, r.distinctDays)
        assertEquals(3840.0 / 66.0, r.overallAvgNetPerKm!!, 0.001)

        val best = r.topSlots.first()
        assertEquals(DayOfWeek.MONDAY, best.day)
        assertEquals(8, best.startHour)
        assertEquals(10, best.endHour)
        assertEquals(30, best.requestCount)
        assertEquals(80.0, best.avgNetPerKm, 0.001)
        assertTrue(best.liftNetPerKm > 15)
    }

    @Test
    fun `blocks that do not beat the driver's own average are never listed`() {
        val r = BestTimeAnalyzer.analyze(readyLog(), now, colombo)
        // The 14:00 blocks have 6 rides each at 40/km: enough samples, but below average.
        assertEquals(1, r.topSlots.size)
        assertTrue(r.topSlots.none { it.startHour == 14 })
    }

    @Test
    fun `a handful of lucky rides is smoothed, and too few are ignored`() {
        // 4 rides at 500/km on a Friday 03:xx (under the 5-ride minimum) must not win.
        val lucky4 = ridesAt(2026, 11, 6, 3, 4, perKm = 500.0)
        val r = BestTimeAnalyzer.analyze(readyLog() + lucky4, now, colombo)
        assertTrue(r.topSlots.none { it.startHour == 2 && it.day == DayOfWeek.FRIDAY })

        // 5 rides at 200/km: counted, but pulled towards the overall mean, so well below 200.
        val lucky5 = ridesAt(2026, 11, 6, 3, 5, perKm = 200.0)
        val withLucky5 = BestTimeAnalyzer.analyze(readyLog() + lucky5, now, colombo)
        val slot = withLucky5.topSlots.first { it.day == DayOfWeek.FRIDAY && it.startHour == 2 }
        assertEquals(200.0, slot.avgNetPerKm, 0.001)
        assertTrue(slot.shrunkNetPerKm < 140.0)
        assertTrue(slot.shrunkNetPerKm > withLucky5.overallAvgNetPerKm!!)
    }

    @Test
    fun `at most three blocks are listed, best first`() {
        val extra = listOf(
            ridesAt(2026, 11, 4, 18, 6, perKm = 70.0), // Wed 18:xx
            ridesAt(2026, 11, 5, 20, 6, perKm = 75.0), // Thu 20:xx
            ridesAt(2026, 11, 6, 22, 6, perKm = 90.0), // Fri 22:xx
        ).flatten()
        val top = BestTimeAnalyzer.analyze(readyLog() + extra, now, colombo).topSlots
        assertEquals(3, top.size)
        assertEquals(top.sortedByDescending { it.shrunkNetPerKm }, top)
    }

    @Test
    fun `the hour comes from local time, not UTC`() {
        // 00:15 on 11 Nov in Sri Lanka is 18:45 on 10 Nov UTC.
        val log = listOf(ride(at(2026, 11, 11, 0, 15), perKm = 50.0))
        val r = BestTimeAnalyzer.analyze(log, now, colombo)
        assertEquals(1, r.byHour[0].requestCount)
        assertEquals(0, r.byHour[18].requestCount)
        assertEquals(1, r.byDay[DayOfWeek.WEDNESDAY.value - 1].requestCount)
    }

    @Test
    fun `buckets are reliable only with enough requests`() {
        val log = ridesAt(2026, 11, 10, 9, 5, perKm = 60.0) + ridesAt(2026, 11, 10, 10, 4, perKm = 60.0)
        val r = BestTimeAnalyzer.analyze(log, now, colombo)
        assertTrue(r.byHour[9].reliable)
        assertFalse(r.byHour[10].reliable)
        assertNotNull(r.byHour[10].avgNetPerKm)
    }

    @Test
    fun `weekdays run Monday to Sunday`() {
        val r = BestTimeAnalyzer.analyze(emptyList(), now, colombo)
        assertEquals((1..7).toList(), r.byDay.map { it.key })
    }

    @Test
    fun `profit per hour needs at least three timed requests in the block`() {
        fun timed(count: Int) = (0 until count).map {
            ride(at(2026, 11, 9, 8, it), perKm = 80.0, profit = 300.0, tripMinutes = 20, pickupMinutes = 10)
        }
        val others = readyLog().filterNot { it.capturedAtMillis in at(2026, 11, 9, 8, 0)..at(2026, 11, 9, 8, 59) }

        val enough = BestTimeAnalyzer.analyze(others + timed(10), now, colombo).topSlots.first { it.startHour == 8 }
        // 300 over 30 minutes = 600 per hour.
        assertEquals(600.0, enough.profitPerHour!!, 0.001)

        val twoTimed = timed(2) + (0 until 8).map { ride(at(2026, 11, 9, 8, 10 + it), perKm = 80.0) }
        val few = BestTimeAnalyzer.analyze(others + twoTimed, now, colombo).topSlots.first { it.startHour == 8 }
        assertNull(few.profitPerHour)
    }

    @Test
    fun `rides older than the window and in the future are ignored`() {
        val old = ride(at(2026, 11, 11, 9, 0) - 100L * 24 * 60 * 60 * 1000, perKm = 50.0)
        val future = ride(now + 60_000, perKm = 50.0)
        assertEquals(0, BestTimeAnalyzer.analyze(listOf(old, future), now, colombo).totalRequests)
    }
}
