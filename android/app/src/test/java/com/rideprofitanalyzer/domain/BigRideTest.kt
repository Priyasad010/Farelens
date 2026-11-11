package com.rideprofitanalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BigRideTest {

    private val rule = BigRideRule(enabled = true, minTripKm = 25.0, minFareLkr = 5000.0, minProfitPerKm = 80.0)

    @Test
    fun `a long ride matches on distance alone`() {
        assertTrue(BigRide.matches(rule, tripKm = 30.0, fareLkr = 2000.0, profitPerKmDriven = 20.0))
    }

    @Test
    fun `a high fare matches on fare alone`() {
        assertTrue(BigRide.matches(rule, tripKm = 10.0, fareLkr = 5000.0, profitPerKmDriven = 20.0))
    }

    @Test
    fun `a high profit per km matches on profit alone`() {
        assertTrue(BigRide.matches(rule, tripKm = 5.0, fareLkr = 900.0, profitPerKmDriven = 80.0))
    }

    @Test
    fun `a limit is inclusive`() {
        assertTrue(BigRide.matches(rule, tripKm = 25.0, fareLkr = 0.0, profitPerKmDriven = 0.0))
        assertFalse(BigRide.matches(rule, tripKm = 24.9, fareLkr = 4999.0, profitPerKmDriven = 79.9))
    }

    @Test
    fun `a rule that is off never matches`() {
        assertFalse(BigRide.matches(rule.copy(enabled = false), 99.0, 99_999.0, 999.0))
    }

    @Test
    fun `a rule with no limits never matches`() {
        assertFalse(BigRide.matches(BigRideRule(enabled = true), 99.0, 99_999.0, 999.0))
    }

    @Test
    fun `an unused limit of zero is ignored`() {
        val onlyDistance = BigRideRule(enabled = true, minTripKm = 25.0)
        assertFalse(BigRide.matches(onlyDistance, tripKm = 5.0, fareLkr = 99_999.0, profitPerKmDriven = 999.0))
        assertTrue(BigRide.matches(onlyDistance, tripKm = 26.0, fareLkr = 0.0, profitPerKmDriven = 0.0))
    }

    @Test
    fun `limits are parsed from what the driver types`() {
        assertEquals(25.0, BigRide.parseLimit("25")!!, 1e-9)
        assertEquals(12.5, BigRide.parseLimit("12.5")!!, 1e-9)
        assertEquals(12.5, BigRide.parseLimit("12,5")!!, 1e-9)
        assertEquals(5000.0, BigRide.parseLimit("5,000")!!, 1e-9)
        assertEquals(12500.0, BigRide.parseLimit("12,500")!!, 1e-9)
        assertEquals(0.0, BigRide.parseLimit("  ")!!, 1e-9)
    }

    @Test
    fun `nonsense and out of range limits are rejected`() {
        assertNull(BigRide.parseLimit("abc"))
        assertNull(BigRide.parseLimit("-5"))
        assertNull(BigRide.parseLimit("2000000"))
        assertNull(BigRide.parseLimit("1.2.3"))
    }

    @Test
    fun `limit text is clean`() {
        assertEquals("25", BigRide.limitText(25.0))
        assertEquals("12.5", BigRide.limitText(12.5))
        assertEquals("", BigRide.limitText(0.0))
    }
}
