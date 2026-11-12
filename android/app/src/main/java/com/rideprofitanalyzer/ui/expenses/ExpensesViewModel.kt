package com.rideprofitanalyzer.ui.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rideprofitanalyzer.RideProfitApplication
import com.rideprofitanalyzer.data.model.Expense
import com.rideprofitanalyzer.data.remote.ProRepository
import com.rideprofitanalyzer.data.repository.ExpenseRepository
import com.rideprofitanalyzer.data.repository.TripHistoryRepository
import com.rideprofitanalyzer.domain.ExpenseCategory
import com.rideprofitanalyzer.domain.ExpenseSummary
import com.rideprofitanalyzer.domain.Expenses
import com.rideprofitanalyzer.domain.HistoryAnalyzer
import com.rideprofitanalyzer.domain.HistoryPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

/** What the Expenses screen shows for the chosen period. */
data class ExpensesUiState(
    val period: HistoryPeriod,
    val summary: ExpenseSummary,
    /** The entries of the period, newest first. */
    val items: List<Expense>,
    /** Rupee profit of the rides ticked as taken in the same period. */
    val takenProfitLkr: Double,
) {
    /** What is left after food, fees and other costs (fuel and service are already in the ride profit). */
    val profitAfterExpensesLkr: Double get() = Expenses.profitAfterExpenses(takenProfitLkr, summary)
}

/** Backs the Expenses screen (Pro). Uses the same periods as History, so the two screens agree. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpensesViewModel(
    private val expenses: ExpenseRepository,
    private val history: TripHistoryRepository,
    pro: ProRepository,
) : ViewModel() {

    val isPro: StateFlow<Boolean> = pro.isPro
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val selected = MutableStateFlow(HistoryPeriod.DAY)
    val period: StateFlow<HistoryPeriod> = selected

    val state: StateFlow<ExpensesUiState?> = selected
        .flatMapLatest { period ->
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val since = HistoryAnalyzer.periodStartMillis(period, now, zone)
            combine(expenses.observeSince(since), history.observeSince(since)) { items, trips ->
                val taken = HistoryAnalyzer.analyze(trips, period, System.currentTimeMillis(), zone)
                ExpensesUiState(period, Expenses.summarize(items), items, taken.takenProfitLkr)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun selectPeriod(period: HistoryPeriod) {
        selected.value = period
    }

    /** [amountLkr] was already checked with [Expenses.parseAmount] by the screen. */
    fun add(amountLkr: Double, category: ExpenseCategory, note: String) {
        viewModelScope.launch { expenses.add(amountLkr, category, note) }
    }

    fun delete(expense: Expense) {
        viewModelScope.launch { expenses.delete(expense.id) }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RideProfitApplication
                ExpensesViewModel(app.expenseRepository, app.tripHistoryRepository, app.proRepository)
            }
        }
    }
}
