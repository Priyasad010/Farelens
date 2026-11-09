package com.rideprofitanalyzer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class VehicleProfileFuelTest {

    private val nov2026 = FuelPrices.DEFAULT // Petrol 92 = Rs. 424 (Ceypetco, 1 Nov 2026)

    @Test
    fun `tuk running cost from petrol price`() {
        // 424 / 25 km/L + 4 maintenance = 20.96
        val tuk = VehicleProfile.defaultFor(VehicleType.TUK_TUK)
        assertEquals(20.96, tuk.computeRunningCostPerKm(nov2026), 0.001)
        assertEquals(20.96, tuk.pricedWith(nov2026).runningCostPerKm, 0.001)
    }

    @Test
    fun `fuel price rise raises running cost`() {
        val bike = VehicleProfile.defaultFor(VehicleType.BIKE) // 45 km/L, 2.5 maintenance
        val dearer = nov2026.copy(pricesLkrPerLitre = nov2026.pricesLkrPerLitre + (FuelType.PETROL_92 to 450.0))
        assertEquals(424 / 45.0 + 2.5, bike.computeRunningCostPerKm(nov2026), 0.001)
        assertEquals(450 / 45.0 + 2.5, bike.computeRunningCostPerKm(dearer), 0.001)
    }

    @Test
    fun `van uses diesel price`() {
        // 397 / 9 km/L + 10 = 54.11
        val van = VehicleProfile.defaultFor(VehicleType.VAN_XL)
        assertEquals(FuelType.AUTO_DIESEL, van.fuelType)
        assertEquals(54.11, van.computeRunningCostPerKm(nov2026), 0.01)
    }

    @Test
    fun `profile without km per litre keeps its entered cost`() {
        val legacy = VehicleProfile(vehicleType = VehicleType.CAR, displayName = "Car", runningCostPerKm = 30.0)
        assertEquals(30.0, legacy.computeRunningCostPerKm(nov2026), 0.001)
        assertSame(legacy, legacy.pricedWith(nov2026))
    }

    @Test
    fun `2026 commission defaults`() {
        assertEquals(0.20, VehicleProfile.defaultFor(VehicleType.BIKE).pickmeCommissionRate, 0.0)
        assertEquals(0.0, VehicleProfile.defaultFor(VehicleType.TUK_TUK).uberCommissionRate, 0.0)
        assertEquals(0.25, VehicleProfile.defaultFor(VehicleType.CAR).uberCommissionRate, 0.0)
    }
}
