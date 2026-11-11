package com.rideprofitanalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommissionRatesTest {

    @Test
    fun `a percent is parsed to a fraction`() {
        assertEquals(0.15, CommissionRates.parsePercent("15")!!, 1e-9)
        assertEquals(0.125, CommissionRates.parsePercent("12.5")!!, 1e-9)
        assertEquals(0.0, CommissionRates.parsePercent("0")!!, 1e-9)
        assertEquals(0.5, CommissionRates.parsePercent("50")!!, 1e-9)
    }

    @Test
    fun `a comma decimal and spaces are accepted`() {
        assertEquals(0.125, CommissionRates.parsePercent("12,5")!!, 1e-9)
        assertEquals(0.2, CommissionRates.parsePercent("  20 ")!!, 1e-9)
    }

    @Test
    fun `values outside 0 to 50 or not numbers are rejected`() {
        assertNull(CommissionRates.parsePercent("-1"))
        assertNull(CommissionRates.parsePercent("50.1"))
        assertNull(CommissionRates.parsePercent("150"))
        assertNull(CommissionRates.parsePercent(""))
        assertNull(CommissionRates.parsePercent("abc"))
        assertNull(CommissionRates.parsePercent("NaN"))
        assertNull(CommissionRates.parsePercent("1e400"))
    }

    @Test
    fun `fractions are shown as clean percent text`() {
        assertEquals("15", CommissionRates.toPercentText(0.15))
        assertEquals("12.5", CommissionRates.toPercentText(0.125))
        assertEquals("20", CommissionRates.toPercentText(0.2))
        assertEquals("0", CommissionRates.toPercentText(0.0))
    }

    @Test
    fun `float noise does not leak into the text`() {
        assertEquals("15", CommissionRates.toPercentText(0.15000000000000002))
        assertEquals("14.5", CommissionRates.toPercentText(0.145))
    }

    @Test
    fun `text round-trips through parse`() {
        listOf("0", "7.5", "12", "15", "20", "33.33").forEach { text ->
            val fraction = CommissionRates.parsePercent(text)!!
            assertEquals(text, CommissionRates.toPercentText(fraction))
        }
    }

    @Test
    fun `both rates become percents together`() {
        assertEquals(CommissionPercents("15", "20"), CommissionRates.toPercents(0.15, 0.20))
    }
}
