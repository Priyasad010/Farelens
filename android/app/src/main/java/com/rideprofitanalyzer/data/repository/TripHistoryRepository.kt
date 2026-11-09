package com.rideprofitanalyzer.data.repository

import com.rideprofitanalyzer.data.db.TripLogDao
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.TripSummary
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

/** Read-only view of the local trip log for the UI (stats and recent rides). */
class TripHistoryRepository(private val dao: TripLogDao) {

    /** Live stats for trips since midnight on this phone's clock. */
    fun observeTodaySummary(): Flow<TripSummary> = dao.observeSummarySince(startOfTodayMillis())

    fun observeRecent(limit: Int): Flow<List<TripLog>> = dao.observeRecent(limit)

    private fun startOfTodayMillis(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
