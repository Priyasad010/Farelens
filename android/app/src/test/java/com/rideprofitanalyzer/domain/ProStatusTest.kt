package com.rideprofitanalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProStatusTest {

    private val day = ProStatus.MS_PER_DAY
    private val now = 1_800_000_000_000L

    private fun status(source: PlanSource, untilOffsetDays: Double?, hasKey: Boolean = true) = ProStatus(
        hasApiKey = hasKey,
        cached = CachedPlan(
            source = source,
            proUntilMillis = untilOffsetDays?.let { now + (it * day).toLong() },
            checkedAtMillis = now,
        ),
    )

    @Test
    fun `no api key means no account and no Pro`() {
        val s = ProStatus(hasApiKey = false, cached = null)
        assertEquals(ProPhase.NO_ACCOUNT, s.phase(now))
        assertFalse(s.isPro(now))
        assertNull(s.daysLeft(now))
    }

    @Test
    fun `a key with no server answer yet is not Pro`() {
        val s = ProStatus(hasApiKey = true, cached = null)
        assertEquals(ProPhase.NOT_CHECKED, s.phase(now))
        assertFalse(s.isPro(now))
    }

    @Test
    fun `a leftover cached plan is ignored without a key`() {
        // Removing the key must switch Pro off even if a plan is still cached.
        val s = status(PlanSource.PAID, 20.0, hasKey = false)
        assertEquals(ProPhase.NO_ACCOUNT, s.phase(now))
        assertFalse(s.isPro(now))
    }

    @Test
    fun `running trial is Pro and counts whole days`() {
        val s = status(PlanSource.TRIAL, 9.0)
        assertEquals(ProPhase.TRIAL, s.phase(now))
        assertTrue(s.isPro(now))
        assertEquals(9, s.daysLeft(now))
    }

    @Test
    fun `a partial day counts as a full day`() {
        assertEquals(1, status(PlanSource.TRIAL, 0.2).daysLeft(now))
        assertEquals(10, status(PlanSource.TRIAL, 9.01).daysLeft(now))
    }

    @Test
    fun `paid plan is Pro until its end`() {
        val s = status(PlanSource.PAID, 30.0)
        assertEquals(ProPhase.PAID, s.phase(now))
        assertTrue(s.isPro(now))
        assertEquals(30, s.daysLeft(now))
    }

    @Test
    fun `Pro ends exactly at the server given end time`() {
        val until = now + day
        val s = ProStatus(true, CachedPlan(PlanSource.PAID, until, now))
        assertTrue(s.isPro(until - 1))
        assertFalse(s.isPro(until))
        assertEquals(ProPhase.EXPIRED, s.phase(until))
        assertNull(s.daysLeft(until))
    }

    @Test
    fun `an expired trial is the Free plan`() {
        val s = status(PlanSource.TRIAL, -1.0)
        assertEquals(ProPhase.EXPIRED, s.phase(now))
        assertFalse(s.isPro(now))
    }

    @Test
    fun `the Free plan from the server is expired`() {
        val s = status(PlanSource.NONE, null)
        assertEquals(ProPhase.EXPIRED, s.phase(now))
        assertFalse(s.isPro(now))
    }

    @Test
    fun `a timed plan with no end date never grants Pro`() {
        assertFalse(status(PlanSource.PAID, null).isPro(now))
        assertFalse(status(PlanSource.TRIAL, null).isPro(now))
    }

    @Test
    fun `admin is always Pro and has no day count`() {
        val s = status(PlanSource.ADMIN, null)
        assertEquals(ProPhase.ADMIN, s.phase(now))
        assertTrue(s.isPro(now))
        assertTrue(s.isPro(now + 10_000 * day))
        assertNull(s.daysLeft(now))
    }

    @Test
    fun `every Pro feature follows isPro`() {
        val pro = status(PlanSource.TRIAL, 5.0)
        val free = status(PlanSource.NONE, null)
        ProFeature.entries.forEach { feature ->
            assertTrue(pro.allows(feature, now))
            assertFalse(free.allows(feature, now))
        }
    }

    @Test
    fun `unknown plan names from the server mean no Pro`() {
        assertEquals(PlanSource.NONE, PlanSource.fromWire("SOMETHING_NEW"))
        assertEquals(PlanSource.NONE, PlanSource.fromWire(null))
        assertEquals(PlanSource.PAID, PlanSource.fromWire("PAID"))
    }
}
