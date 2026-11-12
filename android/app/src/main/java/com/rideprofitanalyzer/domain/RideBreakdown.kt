package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.domain.model.RidePlatform

/**
 * Every number behind one rated ride, in the order the driver can follow it on the
 * "How it is calculated" screen. All money in LKR.
 *
 * Built straight from [FareCalculator.calculateRideProfit], so this screen can never
 * disagree with the overlay: the same function produces both.
 */
data class RideBreakdown(
    val fare: Double,
    /** The commission as a fraction, 0.20 = 20%. */
    val commissionRate: Double,
    /** What the ride app keeps: fare x commission. */
    val commission: Double,
    /** What the driver gets: fare - commission. */
    val earnings: Double,
    val pickupKm: Double,
    val tripKm: Double,
    /** pickup + trip. */
    val totalKm: Double,
    val runningCostPerKm: Double,
    /** running cost per km x total km. */
    val runningCost: Double,
    /** earnings - running cost. Negative means the ride loses money. */
    val profit: Double,
    val profitPerKm: Double,
    val level: ProfitabilityLevel,
    /** Profit per km from which the card turns green. */
    val greenFrom: Double,
    /** Profit per km from which the card turns amber (below it: red). */
    val amberFrom: Double,
) {
    companion object {
        /**
         * Null when the numbers cannot be rated (trip km of 0 or less, a negative fare or pickup,
         * or text that is not a number), so the screen shows nothing instead of a made-up figure.
         */
        fun of(
            fare: Double,
            tripKm: Double,
            pickupKm: Double,
            profile: VehicleProfile,
            platform: RidePlatform,
        ): RideBreakdown? {
            if (!(tripKm > 0.0 && tripKm.isFinite() && fare >= 0.0 && fare.isFinite() && pickupKm >= 0.0 && pickupKm.isFinite())) {
                return null
            }
            val r = FareCalculator.calculateRideProfit(fare, tripKm, pickupKm, profile, platform)
            val rate = when (platform) {
                RidePlatform.PICKME -> profile.pickmeCommissionRate
                RidePlatform.UBER -> profile.uberCommissionRate
            }
            val greenFrom = profile.minProfitableRatePerKm
            return RideBreakdown(
                fare = fare,
                commissionRate = rate,
                commission = fare - r.driverEarnings,
                earnings = r.driverEarnings,
                pickupKm = pickupKm,
                tripKm = tripKm,
                totalKm = r.totalKm,
                runningCostPerKm = profile.runningCostPerKm,
                runningCost = r.runningCost,
                profit = r.profit,
                profitPerKm = r.profitPerKmDriven,
                level = r.level,
                greenFrom = greenFrom,
                amberFrom = FareCalculator.amberFloor(greenFrom),
            )
        }
    }
}
