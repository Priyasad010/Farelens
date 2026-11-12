package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.domain.model.RidePlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RideBreakdownTest {

    private val tuk = VehicleProfile(
        vehicleType = VehicleType.TUK_TUK, displayName = "Tuk",
        pickmeCommissionRate = 0.20, uberCommissionRate = 0.25,
        runningCostPerKm = 21.0, minProfitableRatePerKm = 60.0,
    )

    @Test
    fun `steps add up exactly as the screen shows them`() {
        // Fare 600, 20% commission, trip 5 km + pickup 2 km, 21 per km.
        val b = RideBreakdown.of(600.0, tripKm = 5.0, pickupKm = 2.0, tuk, RidePlatform.PICKME)!!
        assertEquals(120.0, b.commission, 0.001)
        assertEquals(480.0, b.earnings, 0.001)
        assertEquals(7.0, b.totalKm, 0.001)
        assertEquals(147.0, b.runningCost, 0.001)
        assertEquals(333.0, b.profit, 0.001)
        assertEquals(47.57, b.profitPerKm, 0.01)
        assertEquals(ProfitabilityLevel.AMBER, b.level)
    }

    @Test
    fun `each line follows from the line above it`() {
        val b = RideBreakdown.of(850.0, tripKm = 8.5, pickupKm = 3.0, tuk, RidePlatform.UBER)!!
        assertEquals(b.fare - b.commission, b.earnings, 0.0001)
        assertEquals(b.fare * b.commissionRate, b.commission, 0.0001)
        assertEquals(b.pickupKm + b.tripKm, b.totalKm, 0.0001)
        assertEquals(b.runningCostPerKm * b.totalKm, b.runningCost, 0.0001)
        assertEquals(b.earnings - b.runningCost, b.profit, 0.0001)
        assertEquals(b.profit / b.totalKm, b.profitPerKm, 0.0001)
    }

    @Test
    fun `matches the overlay calculation for the same ride`() {
        val ride = FareCalculator.calculateRideProfit(720.0, 6.0, 1.5, tuk, RidePlatform.PICKME)
        val b = RideBreakdown.of(720.0, 6.0, 1.5, tuk, RidePlatform.PICKME)!!
        assertEquals(ride.profit, b.profit, 0.0001)
        assertEquals(ride.profitPerKmDriven, b.profitPerKm, 0.0001)
        assertEquals(ride.level, b.level)
    }

    @Test
    fun `uses the commission of the chosen platform`() {
        assertEquals(0.20, RideBreakdown.of(600.0, 5.0, 0.0, tuk, RidePlatform.PICKME)!!.commissionRate, 0.0001)
        assertEquals(0.25, RideBreakdown.of(600.0, 5.0, 0.0, tuk, RidePlatform.UBER)!!.commissionRate, 0.0001)
    }

    @Test
    fun `colour limits come from the profile`() {
        val b = RideBreakdown.of(600.0, 5.0, 0.0, tuk, RidePlatform.PICKME)!!
        assertEquals(60.0, b.greenFrom, 0.0001)
        assertEquals(40.0, b.amberFrom, 0.0001)
    }

    @Test
    fun `a losing ride shows a negative profit`() {
        val b = RideBreakdown.of(100.0, 10.0, 5.0, tuk, RidePlatform.PICKME)!!
        assertEquals(ProfitabilityLevel.RED, b.level)
        assertEquals(true, b.profit < 0.0)
    }

    @Test
    fun `numbers that cannot be rated give nothing`() {
        assertNull(RideBreakdown.of(600.0, 0.0, 1.0, tuk, RidePlatform.PICKME))
        assertNull(RideBreakdown.of(-1.0, 5.0, 1.0, tuk, RidePlatform.PICKME))
        assertNull(RideBreakdown.of(600.0, 5.0, -1.0, tuk, RidePlatform.PICKME))
        assertNull(RideBreakdown.of(Double.NaN, 5.0, 1.0, tuk, RidePlatform.PICKME))
        assertNotNull(RideBreakdown.of(0.0, 5.0, 0.0, tuk, RidePlatform.PICKME))
    }
}
