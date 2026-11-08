package com.rideprofitanalyzer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rideprofitanalyzer.data.model.TripLog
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

    companion object {
        const val DEFAULT_BATCH_SIZE = 50
    }
}
