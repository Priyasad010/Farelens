package com.rideprofitanalyzer.data.repository

import com.rideprofitanalyzer.data.db.VehicleProfileDao
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.model.VehicleType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

/**
 * Single entry point for vehicle profile data. UI and services depend on
 * this, not on the DAO, so storage can change without touching callers.
 *
 * All suspend functions are main-safe: Room runs them on its own executor.
 *
 * @param externalScope long-lived scope (the application scope) that keeps
 *   [activeProfile] shared across screens instead of re-querying per screen.
 */
class VehicleRepository(
    private val dao: VehicleProfileDao,
    externalScope: CoroutineScope,
) {

    /** All profiles in creation order. */
    val profiles: Flow<List<VehicleProfile>> = dao.getAll()

    /**
     * The active profile. Starts as null until Room's first emission, and is
     * also null if no profile is active.
     *
     * WhileSubscribed: the query stops 5 s after the last collector leaves
     * (screen rotation doesn't restart it; leaving the app does).
     */
    val activeProfile: StateFlow<VehicleProfile?> = dao.getActive()
        .stateIn(externalScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /**
     * The active profile right now, read straight from Room. Unlike
     * [activeProfile] this never returns the StateFlow's initial null while
     * the first query is still loading.
     */
    suspend fun getActiveProfile(): VehicleProfile? = dao.getActive().first()

    /**
     * The profile to price a ride with: one matching the ride's vehicle
     * category when [vehicleType] is known (e.g. "BIKE" -> the Bike profile),
     * otherwise the active profile. Live, so edits re-price the card.
     */
    fun observeProfileForRide(vehicleType: VehicleType?): Flow<VehicleProfile?> =
        if (vehicleType == null) {
            dao.getActive()
        } else {
            combine(dao.getActive(), dao.observeByType(vehicleType)) { active, matched -> matched ?: active }
        }

    suspend fun getProfileForRide(vehicleType: VehicleType?): VehicleProfile? =
        observeProfileForRide(vehicleType).first()

    /** Saves edits to an existing profile, or inserts a new one (id = 0). */
    suspend fun update(profile: VehicleProfile) {
        dao.upsert(profile)
    }

    /**
     * Makes profile [id] the only active one.
     * @throws IllegalArgumentException if no profile has that id.
     */
    suspend fun setActive(id: Int) {
        dao.setActive(id)
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
