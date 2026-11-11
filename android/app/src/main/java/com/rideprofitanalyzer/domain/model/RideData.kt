package com.rideprofitanalyzer.domain.model

import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.utils.Constants

/** Ride-hailing platform a ride request was read from. */
enum class RidePlatform {
    PICKME,
    UBER;

    companion object {
        /** Maps an Android package name to its platform, or null if unsupported. */
        fun fromPackageName(packageName: String): RidePlatform? = when (packageName) {
            in Constants.Packages.PICKME -> PICKME
            in Constants.Packages.UBER_ALL -> UBER
            else -> null
        }
    }
}

/**
 * A ride request parsed from a PickMe / Uber screen.
 *
 * @property fare Gross fare shown to the driver, in LKR (before commission).
 * @property distanceKm Trip distance in kilometres (pickup -> drop-off).
 * @property pickupDistanceKm Distance from the driver to the pickup ("2 min
 *   away (0.3 km)"), or null if the screen doesn't show it.
 * @property vehicleType Vehicle category the request is for, read from the
 *   card (e.g. "BIKE"), or null if not shown or not recognised.
 * @property serviceLabel The raw label that [vehicleType] came from.
 * @property tripMinutes Trip duration in minutes ("7 hr 53 min"), or null if the screen doesn't show one.
 * @property pickupMinutes Time to the pickup in minutes ("2 min away"), or null.
 * @property capturedAtMillis Wall-clock time the screen was read.
 */
data class RideData(
    val platform: RidePlatform,
    val sourcePackage: String,
    val fare: Double,
    val distanceKm: Double,
    val pickupDistanceKm: Double? = null,
    val vehicleType: VehicleType? = null,
    val serviceLabel: String? = null,
    val capturedAtMillis: Long,
    val tripMinutes: Int? = null,
    val pickupMinutes: Int? = null,
)
