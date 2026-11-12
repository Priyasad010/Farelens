package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.domain.model.RidePlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FareCalculatorTest {

    /** Fixed numbers (not the seeded defaults) so these tests never drift. PickMe 15%, Green from 60. */
    private val tuk = VehicleProfile(
        vehicleType = VehicleType.TUK_TUK, displayName = "Tuk",
        pickmeCommissionRate = 0.15, runningCostPerKm = 16.0, minProfitableRatePerKm = 60.0,
    )
    private val bike = VehicleProfile(
        vehicleType = VehicleType.BIKE, displayName = "Bike",
        pickmeCommissionRate = 0.15, runningCostPerKm = 10.0, minProfitableRatePerKm = 60.0,
    )

    @Test
    fun `short pickup - still green`() {
        val r = FareCalculator.calculateRideProfit(600.0, tripKm = 5.0, pickupKm = 0.5, tuk, RidePlatform.PICKME)
        assertEquals(510.0, r.driverEarnings, 0.001)
        assertEquals(88.0, r.runningCost, 0.001)
        assertEquals(422.0, r.profit, 0.001)
        assertEquals(76.73, r.profitPerKmDriven, 0.01)
        assertEquals(ProfitabilityLevel.GREEN, r.level)
    }

    @Test
    fun `long pickup turns the same fare amber`() {
        val r = FareCalculator.calculateRideProfit(600.0, tripKm = 5.0, pickupKm = 4.0, tuk, RidePlatform.PICKME)
        assertEquals(366.0, r.profit, 0.001)
        assertEquals(40.67, r.profitPerKmDriven, 0.01)
        assertEquals(ProfitabilityLevel.AMBER, r.level)
    }

    @Test
    fun `each platform uses its own commission rate`() {
        val profile = tuk.copy(pickmeCommissionRate = 0.20, uberCommissionRate = 0.25)
        val pickme = FareCalculator.calculateRideProfit(1_000.0, 10.0, 0.0, profile, RidePlatform.PICKME)
        val uber = FareCalculator.calculateRideProfit(1_000.0, 10.0, 0.0, profile, RidePlatform.UBER)
        assertEquals(800.0, pickme.driverEarnings, 0.001)
        assertEquals(750.0, uber.driverEarnings, 0.001)
    }

    @Test
    fun `zero commission keeps the whole fare`() {
        val profile = tuk.copy(uberCommissionRate = 0.0)
        val r = FareCalculator.calculateRideProfit(500.0, 5.0, 0.0, profile, RidePlatform.UBER)
        assertEquals(500.0, r.driverEarnings, 0.001)
        assertEquals(420.0, r.profit, 0.001)
    }

    @Test
    fun `green and amber limits are inclusive and red is below amber`() {
        // Green from 60, amber from 40.
        assertEquals(ProfitabilityLevel.GREEN, FareCalculator.getProfitabilityLevel(60.0, tuk))
        assertEquals(ProfitabilityLevel.AMBER, FareCalculator.getProfitabilityLevel(59.99, tuk))
        assertEquals(ProfitabilityLevel.AMBER, FareCalculator.getProfitabilityLevel(40.0, tuk))
        assertEquals(ProfitabilityLevel.RED, FareCalculator.getProfitabilityLevel(39.99, tuk))
        assertEquals(ProfitabilityLevel.RED, FareCalculator.getProfitabilityLevel(-5.0, tuk))
    }

    @Test
    fun `gross rate per km is the fare over the trip distance only`() {
        val r = FareCalculator.calculateRideProfit(600.0, 5.0, 4.0, tuk, RidePlatform.PICKME)
        assertEquals(120.0, r.grossRatePerKm, 0.001)
        assertEquals(9.0, r.totalKm, 0.001)
    }

    @Test
    fun `bad input is rejected`() {
        val bad = listOf<() -> Unit>(
            { FareCalculator.calculateRideProfit(600.0, 0.0, 1.0, tuk, RidePlatform.PICKME) },
            { FareCalculator.calculateRideProfit(-1.0, 5.0, 1.0, tuk, RidePlatform.PICKME) },
            { FareCalculator.calculateRideProfit(600.0, 5.0, -1.0, tuk, RidePlatform.PICKME) },
            { FareCalculator.calculateRideProfit(Double.NaN, 5.0, 1.0, tuk, RidePlatform.PICKME) },
        )
        bad.forEach { call ->
            try {
                call()
                org.junit.Assert.fail("expected IllegalArgumentException")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test
    fun `no pickup matches the trip-only figure`() {
        val withPickupZero = FareCalculator.calculateRideProfit(600.0, 5.0, 0.0, tuk, RidePlatform.PICKME)
        val tripOnly = FareCalculator.calculateNetProfitPerKm(600.0, 5.0, tuk, RidePlatform.PICKME)
        assertEquals(tripOnly, withPickupZero.profitPerKmDriven, 0.0001)
    }

    @Test
    fun `profit per hour counts trip time plus pickup time`() {
        // Profit 422 over 20 + 10 minutes = half an hour -> 844 per hour.
        assertEquals(844.0, FareCalculator.calculateProfitPerHour(422.0, tripMinutes = 20, pickupMinutes = 10)!!, 0.001)
    }

    @Test
    fun `profit per hour with an unknown pickup time counts it as zero`() {
        assertEquals(1_266.0, FareCalculator.calculateProfitPerHour(422.0, tripMinutes = 20, pickupMinutes = null)!!, 0.001)
    }

    @Test
    fun `profit per hour is null when the trip time is unknown or not positive`() {
        assertNull(FareCalculator.calculateProfitPerHour(422.0, tripMinutes = null, pickupMinutes = 5))
        assertNull(FareCalculator.calculateProfitPerHour(422.0, tripMinutes = 0, pickupMinutes = 5))
        assertNull(FareCalculator.calculateProfitPerHour(422.0, tripMinutes = -3, pickupMinutes = 5))
    }

    @Test
    fun `a losing ride has a negative profit per hour`() {
        assertEquals(-120.0, FareCalculator.calculateProfitPerHour(-60.0, tripMinutes = 20, pickupMinutes = 10)!!, 0.001)
    }

    @Test
    fun `real PickMe request - bike, 0_3 km pickup`() {
        // 26,423.68 LKR, trip 389.22 km, pickup 0.3 km (PickMe Driver, Nov 2026).
        val r = FareCalculator.calculateRideProfit(26_423.68, 389.22, 0.3, bike, RidePlatform.PICKME)
        assertEquals(67.89, r.grossRatePerKm, 0.01)
        // (26,423.68 x 0.85 - 10 x 389.52) / 389.52
        assertEquals(47.66, r.profitPerKmDriven, 0.01)
        assertEquals(ProfitabilityLevel.AMBER, r.level)
    }
}
