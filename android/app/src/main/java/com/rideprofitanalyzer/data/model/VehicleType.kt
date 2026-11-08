package com.rideprofitanalyzer.data.model

/**
 * Vehicle categories offered on PickMe / Uber in Sri Lanka.
 *
 * Stored in Room by [name] (Room's built-in enum support), so **never rename
 * an entry** without a migration. Adding entries is safe.
 *
 * @property defaultDisplayName Label used when seeding the default profile.
 * @property defaultRunningCostPerKm Estimated fuel + maintenance cost (LKR/km)
 *   used only to seed the default profile; users edit the real value.
 *   Estimates assume ~LKR 300/L petrol:
 *   fuel = 300 / typical km-per-litre, plus a maintenance allowance
 *   (tyres, servicing, wear) of roughly 25–35% of fuel.
 */
enum class VehicleType(
    val defaultDisplayName: String,
    val defaultRunningCostPerKm: Double,
) {
    /** Motorbike passenger rides. ~40 km/L -> 7.5 fuel + 2.5 maintenance. */
    BIKE("Bike", 10.0),

    /** Three-wheeler. ~25 km/L -> 12 fuel + 4 maintenance. */
    TUK_TUK("Tuk", 16.0),

    /** Budget hatchback (Alto / Wagon R class). ~18 km/L -> 16.7 fuel + 5 maintenance. */
    ZIP("Zip", 22.0),

    /** Standard car (Axio / Vitz class). ~15 km/L -> 20 fuel + 6 maintenance. */
    CAR("Car", 26.0),

    /** Larger sedan (Premio / Allion class). ~12 km/L -> 25 fuel + 8 maintenance. */
    SEDAN("Sedan", 33.0),

    /** Van / XL, 6+ seats. ~9 km/L -> 33 fuel + 10 maintenance. */
    VAN_XL("Van / XL", 43.0),

    /** Parcel / food delivery, typically by motorbike. Same costs as BIKE. */
    COURIER("Courier", 10.0),
    ;

    companion object {
        /** Profile marked active on first launch. */
        val DEFAULT_ACTIVE: VehicleType = TUK_TUK
    }
}
