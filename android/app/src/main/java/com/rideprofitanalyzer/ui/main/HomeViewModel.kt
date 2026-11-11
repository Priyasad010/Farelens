package com.rideprofitanalyzer.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rideprofitanalyzer.RideProfitApplication
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.TripSummary
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import com.rideprofitanalyzer.data.remote.ProRepository
import com.rideprofitanalyzer.data.remote.TripSyncRepository
import com.rideprofitanalyzer.data.repository.GoalRepository
import com.rideprofitanalyzer.data.repository.TripHistoryRepository
import com.rideprofitanalyzer.data.repository.VehicleRepository
import com.rideprofitanalyzer.domain.CommissionPercents
import com.rideprofitanalyzer.domain.CommissionRates
import com.rideprofitanalyzer.domain.GoalProgress
import com.rideprofitanalyzer.domain.ProFeature
import com.rideprofitanalyzer.domain.ProStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Data for the Home screen: active vehicle, today's stats, recent rides,
 * pending uploads and the Pro plan banner. Permission state is read by the
 * screen itself because it must refresh on every resume.
 */
class HomeViewModel(
    private val vehicleRepository: VehicleRepository,
    private val tripHistory: TripHistoryRepository,
    tripSync: TripSyncRepository,
    private val pro: ProRepository,
    private val goal: GoalRepository,
    private val settings: AppSettingsDataStore,
) : ViewModel() {

    /**
     * The current PickMe/Uber commission, until the driver has confirmed it
     * (null afterwards, and while no vehicle is active). Home shows a card for
     * it: a wrong commission makes every profit figure wrong.
     */
    val commissionToConfirm: StateFlow<CommissionPercents?> = combine(
        vehicleRepository.activeProfile,
        settings.commissionConfirmed,
    ) { profile, confirmed ->
        if (profile == null || confirmed) null else CommissionRates.toPercents(profile.pickmeCommissionRate, profile.uberCommissionRate)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** The driver set new commission rates: applies to every vehicle and ends the prompt. */
    fun saveCommission(pickme: Double, uber: Double) {
        viewModelScope.launch {
            vehicleRepository.setCommissionForAll(pickme, uber)
            settings.setCommissionConfirmed(true)
        }
    }

    /** The driver says the current rates are right. */
    fun confirmCommission() {
        viewModelScope.launch { settings.setCommissionConfirmed(true) }
    }

    /** The driver taps ✓ on a request they actually took (or taps again to undo). */
    fun setTaken(trip: TripLog, taken: Boolean) {
        viewModelScope.launch { tripHistory.setTaken(trip.id, taken) }
    }

    /** True while Pro features are unlocked (the daily goal card is Pro). */
    val isPro: StateFlow<Boolean> = pro.isPro
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    /** Progress towards today's profit goal; null while no goal is set. */
    val goalProgress: StateFlow<GoalProgress?> = goal.observeProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Adds profit by hand to today (negative to correct). */
    fun addProfit(amountLkr: Double) {
        viewModelScope.launch { goal.addAdjustment(amountLkr) }
    }

    fun undoLastProfit() {
        viewModelScope.launch { goal.undoLastAdjustment() }
    }

    val activeProfile: StateFlow<VehicleProfile?> = vehicleRepository.activeProfile

    val todaySummary: StateFlow<TripSummary> = tripHistory.observeTodaySummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TripSummary.EMPTY)

    /** Free drivers see the last [ProFeature.FREE_HISTORY_DAYS] days; Pro sees everything. */
    val recentTrips: StateFlow<List<TripLog>> = combine(tripHistory.observeRecent(RECENT_LIMIT), pro.isPro) { trips, isPro ->
        if (isPro) {
            trips
        } else {
            val cutoff = System.currentTimeMillis() - ProFeature.FREE_HISTORY_DAYS * ProStatus.MS_PER_DAY
            trips.filter { it.capturedAtMillis >= cutoff }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Uploads only happen on Pro, so a Free driver is not told about "pending uploads". */
    val pendingUploads: StateFlow<Int> = combine(tripSync.unsyncedCount, pro.isPro) { count, isPro ->
        if (isPro) count else 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    /** The plan for the banner; null until DataStore has answered, so the banner never flashes. */
    val proStatus: StateFlow<ProStatus?> = pro.status
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Re-checks the plan if the last check is old. Cheap to call on every resume. */
    fun refreshProIfStale() {
        viewModelScope.launch { pro.refreshStatusIfStale() }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val RECENT_LIMIT = 8

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RideProfitApplication
                HomeViewModel(
                    app.vehicleRepository,
                    app.tripHistoryRepository,
                    app.tripSyncRepository,
                    app.proRepository,
                    app.goalRepository,
                    app.appSettings,
                )
            }
        }
    }
}
