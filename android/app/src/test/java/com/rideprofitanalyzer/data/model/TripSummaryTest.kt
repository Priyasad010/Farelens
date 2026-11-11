package com.rideprofitanalyzer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripSummaryTest {

    private fun summary(count: Int, green: Int = 0, taken: Int = 0) = TripSummary(
        tripCount = count,
        avgNetProfitPerKm = 50.0,
        bestNetProfitPerKm = 80.0,
        greenCount = green,
        acceptedCount = taken,
    )

    @Test
    fun `no requests means no percentages`() {
        assertNull(TripSummary.EMPTY.greenPercent)
        assertNull(TripSummary.EMPTY.takenPercent)
        assertEquals(0, TripSummary.EMPTY.acceptedCount)
        assertEquals(0.0, TripSummary.EMPTY.acceptedProfitLkr, 0.0)
    }

    @Test
    fun `taken share is rounded to a whole percent`() {
        assertEquals(23, summary(count = 31, taken = 7).takenPercent) // 22.58
        assertEquals(100, summary(count = 4, taken = 4).takenPercent)
        assertEquals(0, summary(count = 9, taken = 0).takenPercent)
    }

    @Test
    fun `taken and green shares are independent`() {
        val s = summary(count = 12, green = 8, taken = 3)
        assertEquals(67, s.greenPercent)
        assertEquals(25, s.takenPercent)
    }
}
