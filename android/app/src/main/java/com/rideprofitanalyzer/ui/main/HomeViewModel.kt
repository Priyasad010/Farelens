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
import com.rideprofitanalyzer.data.remote.TripSyncRepository
import com.rideprofitanalyzer.data.repository.TripHistoryRepository
import com.rideprofitanalyzer.data.repository.VehicleRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Data for the Home screen: active vehicle, today's stats, recent rides and
 * pending uploads. Permission state is read by the screen itself because it
 * must refresh on every resume.
 */
class HomeViewModel(
    vehicleRepository: VehicleRepository,
    tripHistory: TripHistoryRepository,
    tripSync: TripSyncRepository,
) : ViewModel() {

    val activeProfile: StateFlow<VehicleProfile?> = vehicleRepository.activeProfile

    val todaySummary: StateFlow<TripSummary> = tripHistory.observeTodaySummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TripSummary.EMPTY)

    val recentTrips: StateFlow<List<TripLog>> = tripHistory.observeRecent(RECENT_LIMIT)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val pendingUploads: StateFlow<Int> = tripSync.unsyncedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val RECENT_LIMIT = 8

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RideProfitApplication
                HomeViewModel(app.vehicleRepository, app.tripHistoryRepository, app.tripSyncRepository)
            }
        }
    }
}
