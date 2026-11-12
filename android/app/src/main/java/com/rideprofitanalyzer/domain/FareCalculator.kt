package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.domain.model.RidePlatform
import com.rideprofitanalyzer.utils.Constants

/** Traffic-light rating shown on the overlay. */
enum class ProfitabilityLevel { GREEN, AMBER, RED }

/**
 * Full profit picture for one ride request, counting the unpaid drive to
 * the pickup. All money in LKR.
 *
 * @property driverEarnings fare after the platform's commission.
 * @property runningCost fuel + maintenance for pickup + trip kilometres.
 * @property profit what the driver actually keeps (can be negative).
 * @property totalKm pickup + trip kilometres driven.
 * @property profitPerKmDriven profit / totalKm: the number the overlay leads with.
 * @property grossRatePerKm fare / trip km, as the platform advertises it.
 */
data class RideProfit(
    val driverEarnings: Double,
    val runningCost: Double,
    val profit: Double,
    val tripKm: Double,
    val pickupKm: Double,
    val totalKm: Double,
    val profitPerKmDriven: Double,
    val grossRatePerKm: Double,
    val level: ProfitabilityLevel,
)

/**
 * Pure profit math. No Android dependencies, so it is unit-testable on the JVM.
 *
 * Definitions (all LKR, per km of trip distance):
 * - Gross rate = fare / distance
 * - Net profit = fare x (1 - platform commission) / distance - running cost per km
 *
 * [calculateNetProfitPerKm] uses the trip distance only. The overlay and the trip log use
 * [calculateRideProfit], which also counts the unpaid drive to the pickup. When a screen does
 * not show the pickup distance it counts as 0, so the figure is somewhat optimistic then.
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
     * Profit for a ride, counting the pickup drive:
     *
     *     earnings   = fare x (1 - commission)
     *     cost       = running cost per km x (pickup km + trip km)
     *     profit     = earnings - cost
     *     per km     = profit / (pickup km + trip km)
     *
     * With [pickupKm] = 0 the per-km figure equals [calculateNetProfitPerKm].
     * Example (Tuk, 15%, 16 LKR/km): fare 600, trip 5 km, pickup 4 km ->
     * earnings 510, cost 144, profit 366, 40.7 LKR/km (AMBER), versus 86
     * (GREEN) when the pickup is ignored.
     *
     * @throws IllegalArgumentException if [tripKm] <= 0, [fareTotal] < 0 or [pickupKm] < 0.
     */
    fun calculateRideProfit(
        fareTotal: Double,
        tripKm: Double,
        pickupKm: Double,
        profile: VehicleProfile,
        platform: RidePlatform,
    ): RideProfit {
        validate(fareTotal, tripKm)
        require(pickupKm >= 0.0 && pickupKm.isFinite()) { "pickupKm must be >= 0, was $pickupKm" }

        val commissionRate = when (platform) {
            RidePlatform.PICKME -> profile.pickmeCommissionRate
            RidePlatform.UBER -> profile.uberCommissionRate
        }
        val earnings = fareTotal * (1.0 - commissionRate)
        val totalKm = tripKm + pickupKm
        val cost = profile.runningCostPerKm * totalKm
        val profit = earnings - cost
        val perKm = profit / totalKm
        return RideProfit(
            driverEarnings = earnings,
            runningCost = cost,
            profit = profit,
            tripKm = tripKm,
            pickupKm = pickupKm,
            totalKm = totalKm,
            profitPerKmDriven = perKm,
            grossRatePerKm = fareTotal / tripKm,
            level = getProfitabilityLevel(perKm, profile),
        )
    }

    /**
     * What the driver keeps per hour of this ride: [profitLkr] over the trip
     * time plus the drive to the pickup.
     *
     * Null when the trip time is unknown (not every screen shows it): never a
     * made-up figure. A missing pickup time counts as 0, so for a far pickup
     * the result is somewhat optimistic. Can be negative.
     */
    fun calculateProfitPerHour(profitLkr: Double, tripMinutes: Int?, pickupMinutes: Int?): Double? {
        if (tripMinutes == null || tripMinutes <= 0 || !profitLkr.isFinite()) return null
        val totalMinutes = tripMinutes + (pickupMinutes ?: 0).coerceAtLeast(0)
        return profitLkr / (totalMinutes / MINUTES_PER_HOUR)
    }

    private const val MINUTES_PER_HOUR = 60.0

    /**
     * Rates [netProfitPerKm] against [profile]'s thresholds:
     * - GREEN: >= minProfitableRatePerKm
     * - AMBER: >= minProfitableRatePerKm x (40/60)
     * - RED:   below that
     */
    /** Profit per km from which a card is amber, for a profile whose green starts at [greenMin]. */
    fun amberFloor(greenMin: Double): Double = greenMin * AMBER_FRACTION_OF_GREEN

    fun getProfitabilityLevel(netProfitPerKm: Double, profile: VehicleProfile): ProfitabilityLevel {
        val greenMin = profile.minProfitableRatePerKm
        val amberMin = amberFloor(greenMin)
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
