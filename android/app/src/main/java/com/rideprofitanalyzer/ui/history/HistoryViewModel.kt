package com.rideprofitanalyzer.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rideprofitanalyzer.RideProfitApplication
import android.net.Uri
import com.rideprofitanalyzer.data.export.ReportExporter
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.repository.ExpenseRepository
import com.rideprofitanalyzer.data.remote.ProRepository
import com.rideprofitanalyzer.data.repository.TripHistoryRepository
import com.rideprofitanalyzer.domain.HistoryAnalyzer
import com.rideprofitanalyzer.domain.HistoryPeriod
import com.rideprofitanalyzer.domain.HistoryStats
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

/** What the History screen shows for the chosen period: the numbers and the requests behind them. */
data class HistoryUiState(
    val period: HistoryPeriod,
    val stats: HistoryStats,
    /** The requests of the period, newest first (capped, so a month of rides stays light). */
    val requests: List<TripLog>,
)

/**
 * Backs the History screen. Free drivers only get [HistoryPeriod.DAY]; week and
 * month are Pro, and a Free driver (or one whose Pro just ended) is always
 * shown today, whatever was selected before.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val history: TripHistoryRepository,
    private val expenses: ExpenseRepository,
    private val exporter: ReportExporter,
    pro: ProRepository,
) : ViewModel() {

    val isPro: StateFlow<Boolean> = pro.isPro
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val selected = MutableStateFlow(HistoryPeriod.DAY)

    /** The period actually shown: the selected one, or today when Pro is not active. */
    val period: StateFlow<HistoryPeriod> = combine(selected, isPro) { period, isPro ->
        if (isPro) period else HistoryPeriod.DAY
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HistoryPeriod.DAY)

    val state: StateFlow<HistoryUiState?> = period
        .flatMapLatest { period ->
            val zone = ZoneId.systemDefault()
            val since = HistoryAnalyzer.periodStartMillis(period, System.currentTimeMillis(), zone)
            history.observeSince(since).map { trips ->
                HistoryUiState(
                    period = period,
                    stats = HistoryAnalyzer.analyze(trips, period, System.currentTimeMillis(), zone),
                    requests = trips.take(MAX_LISTED_REQUESTS),
                )
            }
        }
        // Grouping a month of rides is cheap, but it is not UI work.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun selectPeriod(period: HistoryPeriod) {
        selected.value = period
    }

    /**
     * Writes the CSV report of the period on screen (every request, not only the 200 listed) and
     * returns links to share, or null when Pro is not active. Rides before the period start are cut.
     */
    suspend fun buildExport(): List<Uri>? {
        if (!isPro.value) return null
        val period = period.value
        val now = System.currentTimeMillis()
        val since = HistoryAnalyzer.periodStartMillis(period, now, ZoneId.systemDefault())
        val trips = history.observeSince(since).first().filter { it.capturedAtMillis <= now }
        val spent = expenses.observeSince(since).first()
        return exporter.export(period, trips, spent, now)
    }

    /** The driver ticks a request as taken (or undoes it), for rides that scrolled off Home. */
    fun setTaken(trip: TripLog, taken: Boolean) {
        viewModelScope.launch { history.setTaken(trip.id, taken) }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val MAX_LISTED_REQUESTS = 200

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RideProfitApplication
                HistoryViewModel(app.tripHistoryRepository, app.expenseRepository, app.reportExporter, app.proRepository)
            }
        }
    }
}
