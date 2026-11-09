package com.rideprofitanalyzer.data.model

/**
 * Vehicle categories offered on PickMe / Uber in Sri Lanka.
 *
 * Stored in Room by [name] (Room's built-in enum support), so **never rename
 * an entry** without a migration. Adding entries is safe.
 *
 * The defaults seed new profiles; drivers should replace them with their own
 * numbers. Sources (Nov 2026):
 * - Fuel: see [FuelType] (Ceypetco revision of 1 Nov 2026).
 * - km per litre: typical Sri Lankan vehicles in city traffic.
 * - Maintenance: tyres, servicing and wear per km, roughly 25–35% of fuel.
 * - PickMe commission: about 20% (2026 driver tax guides; PickMe publishes
 *   no rate card, and it was 12% for tuks in 2024).
 * - Uber commission: 0% for Moto and Tuk on Uber's driver subscription plans
 *   (May 2026); 25% for cars (older reports say 20–25%; the higher figure is
 *   used so profit is not overstated).
 */
enum class VehicleType(
    val defaultDisplayName: String,
    val defaultFuelType: FuelType,
    val defaultKmPerLitre: Double,
    val defaultMaintenancePerKm: Double,
    val defaultPickmeCommission: Double,
    val defaultUberCommission: Double,
) {
    /** Motorbike passenger rides, ~125cc. */
    BIKE("Bike", FuelType.PETROL_92, 45.0, 2.5, 0.20, 0.0),

    /** Three-wheeler (4-stroke petrol). */
    TUK_TUK("Tuk", FuelType.PETROL_92, 25.0, 4.0, 0.20, 0.0),

    /** Budget hatchback (Alto / Wagon R class). */
    ZIP("Zip", FuelType.PETROL_92, 18.0, 5.0, 0.20, 0.25),

    /** Standard car (Axio / Vitz class, non-hybrid). */
    CAR("Car", FuelType.PETROL_92, 15.0, 6.0, 0.20, 0.25),

    /** Larger sedan (Premio / Allion class). */
    SEDAN("Sedan", FuelType.PETROL_92, 12.0, 8.0, 0.20, 0.25),

    /** Van / XL, 6+ seats, diesel. */
    VAN_XL("Van / XL", FuelType.AUTO_DIESEL, 9.0, 10.0, 0.20, 0.25),

    /** Parcel / food delivery, typically by motorbike. Same costs as BIKE. */
    COURIER("Courier", FuelType.PETROL_92, 45.0, 2.5, 0.20, 0.0),
    ;

    /** Running cost (LKR/km) with today's default fuel price. */
    val defaultRunningCostPerKm: Double
        get() = defaultFuelType.defaultPriceLkr / defaultKmPerLitre + defaultMaintenancePerKm

    companion object {
        /** Profile marked active on first launch. */
        val DEFAULT_ACTIVE: VehicleType = TUK_TUK
    }
}
