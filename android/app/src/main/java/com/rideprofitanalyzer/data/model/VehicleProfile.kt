package com.rideprofitanalyzer.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rideprofitanalyzer.utils.Constants

/**
 * A driver's vehicle and the cost assumptions used to judge ride profitability.
 *
 * Exactly one profile should have [isActive] = true. Use
 * [com.rideprofitanalyzer.data.db.VehicleProfileDao.setActive] (or upsert an
 * active profile through the DAO) to keep that invariant.
 *
 * Rates are fractions (0.15 = 15%). Money values are LKR.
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

    /** Fuel + maintenance cost per km driven, LKR/km. */
    @ColumnInfo(name = COL_RUNNING_COST_PER_KM)
    val runningCostPerKm: Double,

    /** Net profit per km at or above which a ride is GREEN, LKR/km. */
    @ColumnInfo(name = COL_MIN_PROFITABLE_RATE_PER_KM)
    val minProfitableRatePerKm: Double = Constants.Thresholds.GREEN_MIN_PROFIT_PER_KM,

    /** True for the vehicle the driver is currently using. */
    @ColumnInfo(name = COL_IS_ACTIVE)
    val isActive: Boolean = false,
) {
    init {
        require(pickmeCommissionRate in 0.0..1.0) { "pickmeCommissionRate must be 0..1, was $pickmeCommissionRate" }
        require(uberCommissionRate in 0.0..1.0) { "uberCommissionRate must be 0..1, was $uberCommissionRate" }
        require(runningCostPerKm >= 0.0) { "runningCostPerKm must be >= 0, was $runningCostPerKm" }
        require(minProfitableRatePerKm >= 0.0) { "minProfitableRatePerKm must be >= 0, was $minProfitableRatePerKm" }
    }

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

        /** Default profile for [type], used to seed the database. */
        fun defaultFor(type: VehicleType, isActive: Boolean = false) = VehicleProfile(
            vehicleType = type,
            displayName = type.defaultDisplayName,
            runningCostPerKm = type.defaultRunningCostPerKm,
            isActive = isActive,
        )
    }
}
