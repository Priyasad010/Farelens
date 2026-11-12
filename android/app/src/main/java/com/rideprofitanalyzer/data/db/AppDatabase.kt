package com.rideprofitanalyzer.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rideprofitanalyzer.data.model.Expense
import com.rideprofitanalyzer.data.model.ProfitAdjustment
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.utils.Constants

/**
 * App-wide Room database. Obtain it with [AppDatabase.getInstance].
 *
 * Schema JSON is exported to `app/schemas/` (configured in app/build.gradle.kts).
 * Commit those files: they are needed to write and test migrations.
 */
@Database(
    entities = [VehicleProfile::class, TripLog::class, ProfitAdjustment::class, Expense::class],
    version = 6,
    exportSchema = true,
    autoMigrations = [
        // v6 adds the expenses table (the driver's own expenses).
        AutoMigration(from = 5, to = 6),
        // v5 adds the profit_adjustments table (hand-entered profit for the daily goal).
        AutoMigration(from = 4, to = 5),
        // v2 adds the trip_logs table.
        AutoMigration(from = 1, to = 2),
        // v3 adds fuel_type / km_per_litre / maintenance_per_km to vehicle_profiles.
        AutoMigration(from = 2, to = 3, spec = AppDatabase.FuelPricingMigration::class),
        // v4 adds profit_lkr, pickup/trip minutes and the accepted flag to trip_logs.
        AutoMigration(from = 3, to = 4, spec = AppDatabase.TripProfitMigration::class),
    ],
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun vehicleProfileDao(): VehicleProfileDao

    abstract fun tripLogDao(): TripLogDao

    abstract fun profitAdjustmentDao(): ProfitAdjustmentDao

    abstract fun expenseDao(): ExpenseDao

    /**
     * After Room adds the v4 columns: give every existing ride a rupee profit
     * so history and summaries have a number. It is only an estimate (profit
     * per km x trip km, which leaves out the pickup drive), so the row is
     * flagged `profit_estimated`. Minutes and the accepted flag stay unknown/false.
     */
    class TripProfitMigration : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "UPDATE trip_logs SET profit_lkr = net_profit_per_km * distance_km, profit_estimated = 1 " +
                    "WHERE profit_lkr IS NULL",
            )
        }
    }

    /**
     * After Room adds the v3 columns: switch profiles the driver never edited
     * to fuel-based running cost, and move untouched commission defaults to
     * the 2026 rates. A value the driver changed is never overwritten: each
     * UPDATE only matches the old v1/v2 default.
     */
    class FuelPricingMigration : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            for ((type, oldDefaultCost) in V2_DEFAULT_RUNNING_COST) {
                db.execSQL(
                    "UPDATE vehicle_profiles SET fuel_type = ?, km_per_litre = ?, maintenance_per_km = ? " +
                        "WHERE vehicle_type = ? AND running_cost_per_km = ?",
                    arrayOf<Any>(
                        type.defaultFuelType.name,
                        type.defaultKmPerLitre,
                        type.defaultMaintenancePerKm,
                        type.name,
                        oldDefaultCost,
                    ),
                )
                db.execSQL(
                    "UPDATE vehicle_profiles SET uber_commission_rate = ? " +
                        "WHERE vehicle_type = ? AND uber_commission_rate = ?",
                    arrayOf<Any>(type.defaultUberCommission, type.name, V2_DEFAULT_UBER_COMMISSION),
                )
                db.execSQL(
                    "UPDATE vehicle_profiles SET pickme_commission_rate = ? " +
                        "WHERE vehicle_type = ? AND pickme_commission_rate = ?",
                    arrayOf<Any>(type.defaultPickmeCommission, type.name, V2_DEFAULT_PICKME_COMMISSION),
                )
            }
        }

        private companion object {
            /** Seeded running costs in database v1/v2 (LKR/km). */
            val V2_DEFAULT_RUNNING_COST = mapOf(
                VehicleType.BIKE to 10.0,
                VehicleType.TUK_TUK to 16.0,
                VehicleType.ZIP to 22.0,
                VehicleType.CAR to 26.0,
                VehicleType.SEDAN to 33.0,
                VehicleType.VAN_XL to 43.0,
                VehicleType.COURIER to 10.0,
            )
            const val V2_DEFAULT_PICKME_COMMISSION = 0.15
            const val V2_DEFAULT_UBER_COMMISSION = 0.20
        }
    }

    companion object {

        @Volatile
        private var instance: AppDatabase? = null

        /** Returns the process-wide instance, creating it on first use. */
        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(appContext: Context): AppDatabase =
            Room.databaseBuilder(appContext, AppDatabase::class.java, Constants.DATABASE_NAME)
                .addCallback(SeedDefaultsCallback)
                .build()
    }

    /**
     * Seeds one default profile per [VehicleType] when the database file is
     * first created. Runs once per install (or after the user clears data).
     *
     * Writes directly through [SupportSQLiteDatabase] rather than the DAO:
     * onCreate runs while Room is still opening the database, so calling
     * getInstance() or a DAO here would deadlock or recurse. Room already
     * wraps onCreate in a transaction, so the seed is all-or-nothing.
     */
    private object SeedDefaultsCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            VehicleType.entries.forEach { type ->
                val profile = VehicleProfile.defaultFor(
                    type = type,
                    isActive = type == VehicleType.DEFAULT_ACTIVE,
                )
                db.insert(
                    VehicleProfile.TABLE_NAME,
                    SQLiteDatabase.CONFLICT_ABORT,
                    profile.toContentValues(),
                )
            }
        }

        /** Column mapping must match [VehicleProfile]'s @ColumnInfo names. Id is auto-generated. */
        private fun VehicleProfile.toContentValues() = ContentValues().apply {
            put(VehicleProfile.COL_VEHICLE_TYPE, vehicleType.name)
            put(VehicleProfile.COL_DISPLAY_NAME, displayName)
            put(VehicleProfile.COL_PICKME_COMMISSION_RATE, pickmeCommissionRate)
            put(VehicleProfile.COL_UBER_COMMISSION_RATE, uberCommissionRate)
            put(VehicleProfile.COL_RUNNING_COST_PER_KM, runningCostPerKm)
            put(VehicleProfile.COL_MIN_PROFITABLE_RATE_PER_KM, minProfitableRatePerKm)
            put(VehicleProfile.COL_IS_ACTIVE, if (isActive) 1 else 0)
            put(VehicleProfile.COL_FUEL_TYPE, fuelType.name)
            put(VehicleProfile.COL_KM_PER_LITRE, kmPerLitre)
            put(VehicleProfile.COL_MAINTENANCE_PER_KM, maintenancePerKm)
        }
    }
}
