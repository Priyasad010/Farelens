package com.rideprofitanalyzer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rideprofitanalyzer.data.model.AcceptSource
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.TripSummary
import kotlinx.coroutines.flow.Flow

/** Local trip log used as the upload outbox. */
@Dao
interface TripLogDao {

    /**
     * Inserts [trip]. A duplicate ride (same platform + capture time) is
     * ignored.
     *
     * @return the new row id, or -1 if it was a duplicate.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(trip: TripLog): Long

    /** Trips still waiting to upload, oldest first. Excludes server-rejected trips. */
    @Query(
        """
        SELECT * FROM trip_logs
        WHERE synced = 0 AND sync_error IS NULL
        ORDER BY captured_at_millis ASC
        LIMIT :limit
        """,
    )
    suspend fun getUnsynced(limit: Int = DEFAULT_BATCH_SIZE): List<TripLog>

    @Query("UPDATE trip_logs SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: Long)

    /** Records a permanent rejection so the trip is not retried. */
    @Query("UPDATE trip_logs SET sync_error = :error WHERE id = :id")
    suspend fun markRejected(id: Long, error: String)

    /** Live count of trips waiting to upload, for the Settings screen. */
    @Query("SELECT COUNT(*) FROM trip_logs WHERE synced = 0 AND sync_error IS NULL")
    fun observeUnsyncedCount(): Flow<Int>

    /** Live stats for trips captured at or after [sinceMillis] (e.g. start of today). */
    @Query(
        """
        SELECT COUNT(*) AS trip_count,
               AVG(net_profit_per_km) AS avg_net,
               MAX(net_profit_per_km) AS best_net,
               COALESCE(SUM(CASE WHEN profitability_level = 'GREEN' THEN 1 ELSE 0 END), 0) AS green_count,
               COALESCE(SUM(CASE WHEN accepted = 1 THEN 1 ELSE 0 END), 0) AS accepted_count,
               COALESCE(SUM(CASE WHEN accepted = 1 THEN profit_lkr ELSE 0 END), 0) AS accepted_profit_lkr
        FROM trip_logs
        WHERE captured_at_millis >= :sinceMillis
        """,
    )
    fun observeSummarySince(sinceMillis: Long): Flow<TripSummary>

    /**
     * Marks a request as taken (or not). [source] says who decided: the driver
     * ([AcceptSource.MANUAL]) or the app ([AcceptSource.AUTO]); null when un-marking.
     */
    @Query("UPDATE trip_logs SET accepted = :accepted, accepted_source = :source WHERE id = :id")
    suspend fun setAccepted(id: Long, accepted: Boolean, source: AcceptSource?)

    /**
     * Rupee profit of the rides marked as taken since [sinceMillis]; 0 if none.
     * Rides with an unknown profit add nothing. Feeds the daily goal.
     */
    @Query(
        "SELECT COALESCE(SUM(profit_lkr), 0) FROM trip_logs WHERE accepted = 1 AND captured_at_millis >= :sinceMillis",
    )
    fun observeTakenProfitSince(sinceMillis: Long): Flow<Double>

    /** Every request captured at or after [sinceMillis], newest first. For the History screen. */
    @Query("SELECT * FROM trip_logs WHERE captured_at_millis >= :sinceMillis ORDER BY captured_at_millis DESC")
    fun observeSince(sinceMillis: Long): Flow<List<TripLog>>

    /** Most recent trips, newest first. */
    @Query("SELECT * FROM trip_logs ORDER BY captured_at_millis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TripLog>>

    companion object {
        const val DEFAULT_BATCH_SIZE = 50
    }
}
