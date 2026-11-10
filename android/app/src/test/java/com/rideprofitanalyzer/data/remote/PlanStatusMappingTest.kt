package com.rideprofitanalyzer.data.remote

import com.google.gson.Gson
import com.rideprofitanalyzer.data.remote.dto.BillingResponse
import com.rideprofitanalyzer.data.remote.dto.PlanStatusDto
import com.rideprofitanalyzer.data.remote.dto.TokenResponse
import com.rideprofitanalyzer.domain.PlanSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The server's plan verdict -> what the phone caches. Anything unclear must become Free. */
class PlanStatusMappingTest {

    private val now = 1_800_000_000_000L

    private fun dto(plan: String?, source: String?, proUntil: String?) =
        PlanStatusDto(plan = plan, source = source, proUntil = proUntil, daysLeft = null)

    @Test
    fun `a paid plan keeps its end instant`() {
        val cached = dto("PRO", "PAID", "2026-12-10T10:00:00.000Z").toCachedPlan(now)
        assertEquals(PlanSource.PAID, cached.source)
        assertEquals(1_796_896_800_000L, cached.proUntilMillis)
        assertEquals(now, cached.checkedAtMillis)
    }

    @Test
    fun `a trial keeps its end instant`() {
        val cached = dto("PRO", "TRIAL", "2026-11-24T00:00:00.000Z").toCachedPlan(now)
        assertEquals(PlanSource.TRIAL, cached.source)
        assertNotNull(cached.proUntilMillis)
    }

    @Test
    fun `admin has no end`() {
        val cached = dto("PRO", "ADMIN", null).toCachedPlan(now)
        assertEquals(PlanSource.ADMIN, cached.source)
        assertNull(cached.proUntilMillis)
    }

    @Test
    fun `FREE is the free plan whatever else it says`() {
        val cached = dto("FREE", "PAID", "2027-01-01T00:00:00.000Z").toCachedPlan(now)
        assertEquals(PlanSource.NONE, cached.source)
        assertNull(cached.proUntilMillis)
    }

    @Test
    fun `a timed plan without a usable end date becomes free`() {
        assertEquals(PlanSource.NONE, dto("PRO", "PAID", null).toCachedPlan(now).source)
        assertEquals(PlanSource.NONE, dto("PRO", "TRIAL", "not a date").toCachedPlan(now).source)
    }

    @Test
    fun `unknown or missing values become free`() {
        assertEquals(PlanSource.NONE, dto("PRO", "GIFT", "2027-01-01T00:00:00Z").toCachedPlan(now).source)
        assertEquals(PlanSource.NONE, dto(null, null, null).toCachedPlan(now).source)
    }

    @Test
    fun `the real backend token response parses`() {
        val json = """
            {"accessToken":"t","tokenType":"Bearer","expiresIn":43200,
             "driver":{"id":"c1","name":"Kamal","role":"DRIVER"},
             "status":{"plan":"PRO","source":"TRIAL","proUntil":"2026-11-24T10:00:00.000Z",
                       "daysLeft":14,"trialEndsAt":"2026-11-24T10:00:00.000Z","trialExpired":false}}
        """.trimIndent()
        val body = Gson().fromJson(json, TokenResponse::class.java)
        assertEquals("t", body.accessToken)
        assertEquals("TRIAL", body.status?.source)
        assertEquals(14, body.status?.daysLeft)
    }

    @Test
    fun `an old backend without status still parses`() {
        val body = Gson().fromJson("""{"accessToken":"t","tokenType":"Bearer","expiresIn":900}""", TokenResponse::class.java)
        assertNull(body.status)
    }

    @Test
    fun `the real backend billing response parses`() {
        val json = """
            {"status":{"plan":"FREE","source":"NONE","proUntil":null,"daysLeft":null,"trialEndsAt":"2026-11-01T00:00:00.000Z","trialExpired":true},
             "plans":[{"plan":"MONTHLY","priceLkr":300,"days":30},{"plan":"YEARLY","priceLkr":2500,"days":365}],
             "payment":{"method":"BANK_TRANSFER","reference":"RP-K3X9QZ",
                        "bank":{"bankName":"BOC","branch":"Colombo","accountName":"A B","accountNumber":"123"},
                        "whatsappNumber":"94771234567"}}
        """.trimIndent()
        val body = Gson().fromJson(json, BillingResponse::class.java)
        assertEquals(2, body.plans?.size)
        assertEquals("RP-K3X9QZ", body.payment?.reference)
        assertEquals("94771234567", body.payment?.whatsappNumber)
        assertEquals("123", body.payment?.bank?.accountNumber)
    }
}
