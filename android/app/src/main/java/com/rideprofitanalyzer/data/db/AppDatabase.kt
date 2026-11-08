package com.rideprofitanalyzer.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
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
    entities = [VehicleProfile::class, TripLog::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [
        // v2 adds the trip_logs table. Room generates the migration from the
        // exported schemas (app/schemas/.../1.json and 2.json).
        AutoMigration(from = 1, to = 2),
    ],
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun vehicleProfileDao(): VehicleProfileDao

    abstract fun tripLogDao(): TripLogDao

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
        }
    }
}
