package com.rideprofitanalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfitGoalTest {

    private fun progress(goal: Long, taken: Double, adjustments: Double = 0.0, count: Int = 0) =
        ProfitGoal.progress(goal, taken, adjustments, count)!!

    @Test
    fun `no goal means no progress`() {
        assertNull(ProfitGoal.progress(0, 500.0, 0.0, 0))
        assertNull(ProfitGoal.progress(-1, 500.0, 0.0, 0))
    }

    @Test
    fun `earned counts taken profit plus hand entries`() {
        val p = progress(8_000, taken = 3_000.0, adjustments = 200.0, count = 1)
        assertEquals(3_200.0, p.earnedLkr, 0.001)
        assertEquals(40, p.percent)
        assertEquals(4_800.0, p.remainingLkr, 0.001)
        assertFalse(p.reached)
        assertEquals(0.4f, p.fraction, 0.001f)
    }

    @Test
    fun `reaching the goal exactly counts as reached`() {
        val p = progress(8_000, taken = 8_000.0)
        assertTrue(p.reached)
        assertEquals(100, p.percent)
        assertEquals(0.0, p.remainingLkr, 0.0)
    }

    @Test
    fun `beating the goal keeps the bar full but the percent can pass 100`() {
        val p = progress(8_000, taken = 10_000.0)
        assertEquals(1f, p.fraction, 0f)
        assertEquals(125, p.percent)
        assertEquals(0.0, p.remainingLkr, 0.0)
    }

    @Test
    fun `a negative day shows an empty bar, not a negative one`() {
        val p = progress(8_000, taken = -300.0)
        assertEquals(0f, p.fraction, 0f)
        assertEquals(0, p.percent)
        assertEquals(8_300.0, p.remainingLkr, 0.001)
    }

    @Test
    fun `a negative hand entry corrects the total downwards`() {
        val p = progress(1_000, taken = 600.0, adjustments = -150.0, count = 1)
        assertEquals(450.0, p.earnedLkr, 0.001)
    }

    @Test
    fun `percent is rounded to a whole number`() {
        assertEquals(33, progress(3_000, taken = 1_000.0).percent)
        assertEquals(67, progress(3_000, taken = 2_000.0).percent)
    }

    @Test
    fun `a goal is parsed from what the driver typed`() {
        assertEquals(8_000L, ProfitGoal.parseGoal("8000"))
        assertEquals(8_000L, ProfitGoal.parseGoal(" 8,000 "))
        assertEquals(0L, ProfitGoal.parseGoal(""))
        assertEquals(0L, ProfitGoal.parseGoal("   "))
        assertEquals(ProfitGoal.MAX_GOAL_LKR, ProfitGoal.parseGoal("1000000"))
    }

    @Test
    fun `an invalid goal is rejected`() {
        assertNull(ProfitGoal.parseGoal("abc"))
        assertNull(ProfitGoal.parseGoal("-5"))
        assertNull(ProfitGoal.parseGoal("12.5"))
        assertNull(ProfitGoal.parseGoal("1000001"))
    }

    @Test
    fun `a hand entry may be positive or negative but not zero or absurd`() {
        assertEquals(500.0, ProfitGoal.parseAdjustment("500")!!, 0.0)
        assertEquals(-200.0, ProfitGoal.parseAdjustment("-200")!!, 0.0)
        assertEquals(1_250.5, ProfitGoal.parseAdjustment("1,250.5")!!, 0.0)
        assertNull(ProfitGoal.parseAdjustment("0"))
        assertNull(ProfitGoal.parseAdjustment(""))
        assertNull(ProfitGoal.parseAdjustment("abc"))
        assertNull(ProfitGoal.parseAdjustment("NaN"))
        assertNull(ProfitGoal.parseAdjustment("5000000"))
        assertNotNull(ProfitGoal.parseAdjustment("+75"))
    }
}
