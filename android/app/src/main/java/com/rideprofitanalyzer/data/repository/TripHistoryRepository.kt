package com.rideprofitanalyzer.data.repository

import com.rideprofitanalyzer.data.db.TripLogDao
import com.rideprofitanalyzer.data.model.AcceptSource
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

    /** All requests since [sinceMillis], newest first; re-emits when a ride is added or ticked. */
    fun observeSince(sinceMillis: Long): Flow<List<TripLog>> = dao.observeSince(sinceMillis)

    /** The driver marks a request as a ride they took (or undoes it). */
    suspend fun setTaken(tripId: Long, taken: Boolean) {
        dao.setAccepted(tripId, taken, if (taken) AcceptSource.MANUAL else null)
    }

    private fun startOfTodayMillis(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
