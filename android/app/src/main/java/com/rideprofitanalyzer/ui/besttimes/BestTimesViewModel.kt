package com.rideprofitanalyzer.ui.besttimes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rideprofitanalyzer.RideProfitApplication
import com.rideprofitanalyzer.data.remote.ProRepository
import com.rideprofitanalyzer.data.repository.TripHistoryRepository
import com.rideprofitanalyzer.domain.BestTimeAnalyzer
import com.rideprofitanalyzer.domain.BestTimes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId

/** Backs the Best times screen: the driver's pattern, worked out from their own trip log. */
class BestTimesViewModel(
    history: TripHistoryRepository,
    pro: ProRepository,
) : ViewModel() {

    val isPro: StateFlow<Boolean> = pro.isPro
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    /** Null until the first result. Recomputed when rides are added. */
    val result: StateFlow<BestTimes?> = run {
        val zone = ZoneId.systemDefault()
        val since = BestTimeAnalyzer.windowStartMillis(System.currentTimeMillis(), zone)
        history.observeSince(since)
            .map { trips -> BestTimeAnalyzer.analyze(trips, System.currentTimeMillis(), zone) }
            // Grouping up to 12 weeks of rides is cheap, but it is not UI work.
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RideProfitApplication
                BestTimesViewModel(app.tripHistoryRepository, app.proRepository)
            }
        }
    }
}
