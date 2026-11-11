package com.rideprofitanalyzer.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.model.VehicleType
import kotlinx.coroutines.flow.Flow

/**
 * Access to [VehicleProfile]s.
 *
 * Invariant: at most one profile is active. Every write that can activate a
 * profile goes through a transaction that deactivates the others first.
 *
 * Declared as an abstract class (not an interface) so the @Transaction
 * methods can have bodies without relying on JVM default-method flags.
 */
@Dao
abstract class VehicleProfileDao {

    /** All profiles in creation order. Emits again on every table change. */
    @Query("SELECT * FROM vehicle_profiles ORDER BY id ASC")
    abstract fun getAll(): Flow<List<VehicleProfile>>

    /** The active profile, or null if none is active. */
    @Query("SELECT * FROM vehicle_profiles WHERE is_active = 1 LIMIT 1")
    abstract fun getActive(): Flow<VehicleProfile?>

    /**
     * A profile of [type], preferring the active one, then the oldest.
     * Used to match a ride request's vehicle category ("BIKE") to a profile.
     */
    @Query(
        """
        SELECT * FROM vehicle_profiles
        WHERE vehicle_type = :type
        ORDER BY is_active DESC, id ASC
        LIMIT 1
        """,
    )
    abstract fun observeByType(type: VehicleType): Flow<VehicleProfile?>

    /**
     * Inserts [profile] (when id = 0) or updates it (existing id).
     * If [profile] is active, all other profiles are deactivated in the same
     * transaction.
     *
     * @return the row id of the inserted or updated profile.
     */
    @Transaction
    open suspend fun upsert(profile: VehicleProfile): Int {
        // Room's @Upsert returns the new row id on insert, or -1 on update.
        val result = upsertRow(profile)
        val id = if (result == -1L) profile.id else result.toInt()
        if (profile.isActive) setActive(id)
        return id
    }

    /**
     * Makes profile [id] the only active profile.
     *
     * @throws IllegalArgumentException if no profile has that id. The
     *   transaction is rolled back, so the previously active profile stays
     *   active.
     */
    @Transaction
    open suspend fun setActive(id: Int) {
        deactivateAll()
        require(activate(id) == 1) { "No vehicle profile with id=$id" }
    }

    /**
     * Sets both commission rates (fractions: 0.15 = 15%) on every profile. A
     * commission belongs to the ride app, not to a vehicle, so it is one setting.
     */
    @Query("UPDATE vehicle_profiles SET pickme_commission_rate = :pickme, uber_commission_rate = :uber")
    abstract suspend fun setCommissionForAll(pickme: Double, uber: Double)

    @Upsert
    protected abstract suspend fun upsertRow(profile: VehicleProfile): Long

    @Query("UPDATE vehicle_profiles SET is_active = 0 WHERE is_active = 1")
    protected abstract suspend fun deactivateAll()

    @Query("UPDATE vehicle_profiles SET is_active = 1 WHERE id = :id")
    protected abstract suspend fun activate(id: Int): Int
}
