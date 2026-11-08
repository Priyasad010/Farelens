package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.domain.model.RidePlatform
import com.rideprofitanalyzer.utils.Constants

/** Traffic-light rating shown on the overlay. */
enum class ProfitabilityLevel { GREEN, AMBER, RED }

/**
 * Pure profit math. No Android dependencies, so it is unit-testable on the JVM.
 *
 * Definitions (all LKR, per km of trip distance):
 * - Gross rate = fare / distance
 * - Net profit = fare x (1 - platform commission) / distance - running cost per km
 *
 * Note: distance is the trip distance only. The unpaid drive to the pickup is
 * not included yet, so net profit is somewhat optimistic for far pickups.
 */
object FareCalculator {

    /**
     * Amber floor as a fraction of the profile's green threshold. Derived from
     * the default thresholds (40 / 60), so default profiles give exactly
     * Green >= 60, Amber 40–59.99, Red < 40, and custom green thresholds
     * scale the amber band proportionally.
     */
    private const val AMBER_FRACTION_OF_GREEN =
        Constants.Thresholds.AMBER_MIN_PROFIT_PER_KM / Constants.Thresholds.GREEN_MIN_PROFIT_PER_KM

    /**
     * Fare per km before commission and costs.
     *
     * @throws IllegalArgumentException if [distanceKm] <= 0 or [fareTotal] < 0.
     */
    fun calculateGrossRatePerKm(fareTotal: Double, distanceKm: Double): Double {
        validate(fareTotal, distanceKm)
        return fareTotal / distanceKm
    }

    /**
     * What the driver keeps per km after the platform's commission and the
     * vehicle's running cost. Can be negative.
     *
     * @throws IllegalArgumentException if [distanceKm] <= 0 or [fareTotal] < 0.
     */
    fun calculateNetProfitPerKm(
        fareTotal: Double,
        distanceKm: Double,
        profile: VehicleProfile,
        platform: RidePlatform,
    ): Double {
        validate(fareTotal, distanceKm)
        val commissionRate = when (platform) {
            RidePlatform.PICKME -> profile.pickmeCommissionRate
            RidePlatform.UBER -> profile.uberCommissionRate
        }
        val driverEarnings = fareTotal * (1.0 - commissionRate)
        return driverEarnings / distanceKm - profile.runningCostPerKm
    }

    /**
     * Rates [netProfitPerKm] against [profile]'s thresholds:
     * - GREEN: >= minProfitableRatePerKm
     * - AMBER: >= minProfitableRatePerKm x (40/60)
     * - RED:   below that
     */
    fun getProfitabilityLevel(netProfitPerKm: Double, profile: VehicleProfile): ProfitabilityLevel {
        val greenMin = profile.minProfitableRatePerKm
        val amberMin = greenMin * AMBER_FRACTION_OF_GREEN
        return when {
            netProfitPerKm >= greenMin -> ProfitabilityLevel.GREEN
            netProfitPerKm >= amberMin -> ProfitabilityLevel.AMBER
            else -> ProfitabilityLevel.RED
        }
    }

    private fun validate(fareTotal: Double, distanceKm: Double) {
        require(distanceKm > 0.0 && distanceKm.isFinite()) { "distanceKm must be > 0, was $distanceKm" }
        require(fareTotal >= 0.0 && fareTotal.isFinite()) { "fareTotal must be >= 0, was $fareTotal" }
    }
}
