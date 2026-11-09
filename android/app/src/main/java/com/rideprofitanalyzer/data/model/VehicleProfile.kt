package com.rideprofitanalyzer.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rideprofitanalyzer.utils.Constants
import kotlin.math.roundToLong

/**
 * A driver's vehicle and the cost assumptions used to judge ride profitability.
 *
 * Exactly one profile should have [isActive] = true. Use
 * [com.rideprofitanalyzer.data.db.VehicleProfileDao.setActive] (or upsert an
 * active profile through the DAO) to keep that invariant.
 *
 * Running cost comes from fuel when [kmPerLitre] is set (the normal case):
 *
 *     running cost per km = fuel price per litre / km per litre + maintenance per km
 *
 * so it follows Ceypetco price changes entered in Settings. Profiles saved
 * before fuel pricing existed, with a hand-entered cost, keep [kmPerLitre] = 0
 * and use [runningCostPerKm] as entered until they are edited.
 *
 * Rates are fractions (0.20 = 20%). Money values are LKR.
 */
@Entity(
    tableName = VehicleProfile.TABLE_NAME,
    indices = [Index(value = [VehicleProfile.COL_IS_ACTIVE])],
)
data class VehicleProfile(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = COL_ID)
    val id: Int = 0,

    @ColumnInfo(name = COL_VEHICLE_TYPE)
    val vehicleType: VehicleType,

    @ColumnInfo(name = COL_DISPLAY_NAME)
    val displayName: String,

    /** Share of the fare PickMe keeps. */
    @ColumnInfo(name = COL_PICKME_COMMISSION_RATE)
    val pickmeCommissionRate: Double = Constants.Commission.PICKME,

    /** Share of the fare Uber keeps. */
    @ColumnInfo(name = COL_UBER_COMMISSION_RATE)
    val uberCommissionRate: Double = Constants.Commission.UBER,

    /**
     * Fuel + maintenance cost per km driven, LKR/km. When [kmPerLitre] is set
     * this is a snapshot; use [pricedWith] for the value at current fuel prices.
     */
    @ColumnInfo(name = COL_RUNNING_COST_PER_KM)
    val runningCostPerKm: Double,

    /** Net profit per km at or above which a ride is GREEN, LKR/km. */
    @ColumnInfo(name = COL_MIN_PROFITABLE_RATE_PER_KM)
    val minProfitableRatePerKm: Double = Constants.Thresholds.GREEN_MIN_PROFIT_PER_KM,

    /** True for the vehicle the driver is currently using. */
    @ColumnInfo(name = COL_IS_ACTIVE)
    val isActive: Boolean = false,

    /** Fuel the vehicle uses; its price comes from Settings → Fuel prices. */
    @ColumnInfo(name = COL_FUEL_TYPE, defaultValue = "PETROL_92")
    val fuelType: FuelType = FuelType.PETROL_92,

    /** Fuel economy, km per litre. 0 = not set: [runningCostPerKm] is used as entered. */
    @ColumnInfo(name = COL_KM_PER_LITRE, defaultValue = "0")
    val kmPerLitre: Double = 0.0,

    /** Tyres, servicing and wear, LKR per km. Added on top of fuel. */
    @ColumnInfo(name = COL_MAINTENANCE_PER_KM, defaultValue = "0")
    val maintenancePerKm: Double = 0.0,
) {
    init {
        require(pickmeCommissionRate in 0.0..1.0) { "pickmeCommissionRate must be 0..1, was $pickmeCommissionRate" }
        require(uberCommissionRate in 0.0..1.0) { "uberCommissionRate must be 0..1, was $uberCommissionRate" }
        require(runningCostPerKm >= 0.0) { "runningCostPerKm must be >= 0, was $runningCostPerKm" }
        require(minProfitableRatePerKm >= 0.0) { "minProfitableRatePerKm must be >= 0, was $minProfitableRatePerKm" }
        require(kmPerLitre >= 0.0) { "kmPerLitre must be >= 0, was $kmPerLitre" }
        require(maintenancePerKm >= 0.0) { "maintenancePerKm must be >= 0, was $maintenancePerKm" }
    }

    /** True when running cost is worked out from fuel price and economy. */
    val usesFuelPrice: Boolean
        get() = kmPerLitre > 0.0

    /** Running cost per km (LKR) at [fuelPrices]. */
    fun computeRunningCostPerKm(fuelPrices: FuelPrices): Double =
        if (usesFuelPrice) fuelPrices.priceOf(fuelType) / kmPerLitre + maintenancePerKm else runningCostPerKm

    /**
     * This profile with [runningCostPerKm] set for [fuelPrices], rounded to
     * cents. Everything that prices rides (overlay, trip log, Home) goes
     * through this, so a fuel price change applies everywhere at once.
     */
    fun pricedWith(fuelPrices: FuelPrices): VehicleProfile =
        if (usesFuelPrice) copy(runningCostPerKm = roundCents(computeRunningCostPerKm(fuelPrices))) else this

    companion object {
        const val TABLE_NAME = "vehicle_profiles"

        const val COL_ID = "id"
        const val COL_VEHICLE_TYPE = "vehicle_type"
        const val COL_DISPLAY_NAME = "display_name"
        const val COL_PICKME_COMMISSION_RATE = "pickme_commission_rate"
        const val COL_UBER_COMMISSION_RATE = "uber_commission_rate"
        const val COL_RUNNING_COST_PER_KM = "running_cost_per_km"
        const val COL_MIN_PROFITABLE_RATE_PER_KM = "min_profitable_rate_per_km"
        const val COL_IS_ACTIVE = "is_active"
        const val COL_FUEL_TYPE = "fuel_type"
        const val COL_KM_PER_LITRE = "km_per_litre"
        const val COL_MAINTENANCE_PER_KM = "maintenance_per_km"

        /** Default profile for [type], used to seed the database. */
        fun defaultFor(type: VehicleType, isActive: Boolean = false) = VehicleProfile(
            vehicleType = type,
            displayName = type.defaultDisplayName,
            pickmeCommissionRate = type.defaultPickmeCommission,
            uberCommissionRate = type.defaultUberCommission,
            runningCostPerKm = roundCents(type.defaultRunningCostPerKm),
            fuelType = type.defaultFuelType,
            kmPerLitre = type.defaultKmPerLitre,
            maintenancePerKm = type.defaultMaintenancePerKm,
            isActive = isActive,
        )

        private fun roundCents(value: Double): Double = (value * 100).roundToLong() / 100.0
    }
}
