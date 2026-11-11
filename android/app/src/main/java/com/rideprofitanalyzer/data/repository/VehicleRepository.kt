package com.rideprofitanalyzer.data.repository

import com.rideprofitanalyzer.data.db.VehicleProfileDao
import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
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
 * Every profile handed out is already priced with the current fuel prices
 * ([VehicleProfile.pricedWith]): its runningCostPerKm reflects today's
 * Ceypetco price, so the overlay, trip log and screens all agree.
 *
 * All suspend functions are main-safe: Room runs them on its own executor.
 *
 * @param externalScope long-lived scope (the application scope) that keeps
 *   [activeProfile] shared across screens instead of re-querying per screen.
 */
class VehicleRepository(
    private val dao: VehicleProfileDao,
    settings: AppSettingsDataStore,
    externalScope: CoroutineScope,
) {

    private val fuelPrices: Flow<FuelPrices> = settings.fuelPrices

    /** All profiles in creation order, priced with current fuel prices. */
    val profiles: Flow<List<VehicleProfile>> =
        combine(dao.getAll(), fuelPrices) { list, prices -> list.map { it.pricedWith(prices) } }

    private val activePriced: Flow<VehicleProfile?> =
        combine(dao.getActive(), fuelPrices) { profile, prices -> profile?.pricedWith(prices) }

    /**
     * The active profile. Starts as null until Room's first emission, and is
     * also null if no profile is active.
     *
     * WhileSubscribed: the query stops 5 s after the last collector leaves
     * (screen rotation doesn't restart it; leaving the app does).
     */
    val activeProfile: StateFlow<VehicleProfile?> = activePriced
        .stateIn(externalScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /**
     * The active profile right now, read straight from Room. Unlike
     * [activeProfile] this never returns the StateFlow's initial null while
     * the first query is still loading.
     */
    suspend fun getActiveProfile(): VehicleProfile? = activePriced.first()

    /**
     * The profile to price a ride with: one matching the ride's vehicle
     * category when [vehicleType] is known (e.g. "BIKE" -> the Bike profile),
     * otherwise the active profile. Live, so edits and fuel price changes
     * re-price the card.
     */
    fun observeProfileForRide(vehicleType: VehicleType?): Flow<VehicleProfile?> {
        val profile: Flow<VehicleProfile?> = if (vehicleType == null) {
            dao.getActive()
        } else {
            combine(dao.getActive(), dao.observeByType(vehicleType)) { active, matched -> matched ?: active }
        }
        return combine(profile, fuelPrices) { p, prices -> p?.pricedWith(prices) }
    }

    suspend fun getProfileForRide(vehicleType: VehicleType?): VehicleProfile? =
        observeProfileForRide(vehicleType).first()

    /** Saves edits to an existing profile, or inserts a new one (id = 0). */
    suspend fun update(profile: VehicleProfile) {
        dao.upsert(profile)
    }

    /** Applies the PickMe and Uber commission (fractions) to every vehicle profile. */
    suspend fun setCommissionForAll(pickme: Double, uber: Double) {
        dao.setCommissionForAll(pickme, uber)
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
