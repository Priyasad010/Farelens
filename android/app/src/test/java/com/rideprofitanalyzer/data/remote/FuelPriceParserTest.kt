package com.rideprofitanalyzer.data.remote

import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.model.FuelType
import com.rideprofitanalyzer.data.remote.dto.CeypetcoProductDto
import com.rideprofitanalyzer.data.remote.dto.FuelPricesDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelPriceParserTest {

    /** Real Ceypetco feed, 9 Nov 2026 (api.ceypetco.gov.lk/api/admin/fuel-prices/active). */
    private val ceypetcoFeed = listOf(
        CeypetcoProductDto("Lanka Auto Diesel", 397.0, "active", "2026-11-01T00:00:00.000Z"),
        CeypetcoProductDto("Lanka Petrol 95 Octane Euro 4", 490.0, "active", "2026-11-01T00:00:00.000Z"),
        CeypetcoProductDto("Lanka Super Diesel 4 Star Euro 4", 543.0, "active", "2026-11-01T00:00:00.000Z"),
        CeypetcoProductDto("Lanka Petrol 92 Octane", 424.0, "active", "2026-11-01T00:00:00.000Z"),
        CeypetcoProductDto("Lanka Industrial Kerosene", 382.0, "active", "2026-07-01T00:00:00.000Z"),
        CeypetcoProductDto("Lanka Kerosene", 285.0, "active", "2026-05-30T00:00:00.000Z"),
        CeypetcoProductDto("Lanka Fuel Oil Super", 332.0, "active", "2026-04-01T00:00:00.000Z"),
    )

    @Test
    fun `real Ceypetco feed`() {
        val prices = FuelPriceParser.fromCeypetco(ceypetcoFeed)!!
        assertEquals(424.0, prices.priceOf(FuelType.PETROL_92), 0.0)
        assertEquals(490.0, prices.priceOf(FuelType.PETROL_95), 0.0)
        assertEquals(397.0, prices.priceOf(FuelType.AUTO_DIESEL), 0.0)
        assertEquals(543.0, prices.priceOf(FuelType.SUPER_DIESEL), 0.0)
        // Newest date of the four fuels, not kerosene's.
        assertEquals("2026-11-01", prices.effectiveFrom)
        assertEquals(FuelPrices.SOURCE_AUTO, prices.source)
    }

    @Test
    fun `missing fuel is rejected`() {
        assertNull(FuelPriceParser.fromCeypetco(ceypetcoFeed.filterNot { it.product!!.contains("Super Diesel") }))
    }

    @Test
    fun `implausible price is rejected`() {
        val broken = ceypetcoFeed.map { if (it.product == "Lanka Petrol 92 Octane") it.copy(price = 4.24) else it }
        assertNull(FuelPriceParser.fromCeypetco(broken))
    }

    @Test
    fun `backend response`() {
        val dto = FuelPricesDto(
            effectiveFrom = "2026-12-01",
            prices = mapOf("PETROL_92" to 430.0, "PETROL_95" to 495.0, "AUTO_DIESEL" to 400.0, "SUPER_DIESEL" to 550.0),
            source = "ceypetco",
            updatedAt = "2026-12-01T00:30:00Z",
        )
        val prices = FuelPriceParser.fromBackend(dto)!!
        assertEquals(430.0, prices.priceOf(FuelType.PETROL_92), 0.0)
        assertEquals("2026-12-01", prices.effectiveFrom)
    }

    @Test
    fun `backend response with a missing fuel is rejected`() {
        val dto = FuelPricesDto("2026-12-01", mapOf("PETROL_92" to 430.0), "ceypetco", null)
        assertNull(FuelPriceParser.fromBackend(dto))
    }
}
