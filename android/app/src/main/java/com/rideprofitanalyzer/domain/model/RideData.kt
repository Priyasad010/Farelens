package com.rideprofitanalyzer.domain.model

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
 * @property capturedAtMillis Wall-clock time the screen was read.
 */
data class RideData(
    val platform: RidePlatform,
    val sourcePackage: String,
    val fare: Double,
    val distanceKm: Double,
    val capturedAtMillis: Long,
)
