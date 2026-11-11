package com.rideprofitanalyzer.data.repository

import com.rideprofitanalyzer.data.db.ProfitAdjustmentDao
import com.rideprofitanalyzer.data.db.TripLogDao
import com.rideprofitanalyzer.data.model.ProfitAdjustment
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import com.rideprofitanalyzer.domain.GoalProgress
import com.rideprofitanalyzer.domain.ProfitGoal
import com.rideprofitanalyzer.domain.WorkDay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.ZoneId

/**
 * The daily profit goal: progress towards it, and the hand entries that count.
 *
 * Progress covers the current work day (see [WorkDay]): the rupee profit of rides
 * ticked as taken since the day started, plus anything added by hand.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GoalRepository(
    private val tripDao: TripLogDao,
    private val adjustmentDao: ProfitAdjustmentDao,
    private val settings: AppSettingsDataStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {

    /** Re-checks the clock now and then, so a new work day starts on its own while the app is open. */
    private fun ticker(): Flow<Long> = flow {
        while (true) {
            emit(clock())
            delay(TICK_MILLIS)
        }
    }

    /** The start of the current work day, following the driver's "day starts at" setting. */
    private fun workDayStart(): Flow<Long> =
        combine(settings.dayStartHour, ticker()) { hour, now -> WorkDay.startMillis(now, zone(), hour) }
            .distinctUntilChanged()

    /** Progress today, or null while no goal is set. */
    fun observeProgress(): Flow<GoalProgress?> =
        combine(settings.profitGoalLkr, workDayStart()) { goal, since -> goal to since }
            .distinctUntilChanged()
            .flatMapLatest { (goal, since) ->
                if (goal <= 0L) {
                    flowOf(null)
                } else {
                    combine(
                        tripDao.observeTakenProfitSince(since),
                        adjustmentDao.observeSumSince(since),
                        adjustmentDao.observeCountSince(since),
                    ) { taken, adjustments, count -> ProfitGoal.progress(goal, taken, adjustments, count) }
                }
            }

    /** Adds [amountLkr] (negative to correct) to today's profit. */
    suspend fun addAdjustment(amountLkr: Double) {
        adjustmentDao.insert(ProfitAdjustment(amountLkr = amountLkr, capturedAtMillis = clock()))
    }

    /** Removes the most recent hand entry of the current work day, if any. */
    suspend fun undoLastAdjustment() {
        val since = WorkDay.startMillis(clock(), zone(), settings.dayStartHour.first())
        adjustmentDao.deleteLatestSince(since)
    }

    private companion object {
        const val TICK_MILLIS = 5 * 60 * 1000L
    }
}
