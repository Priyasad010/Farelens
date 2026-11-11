package com.rideprofitanalyzer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.rideprofitanalyzer.data.model.ProfitAdjustment
import kotlinx.coroutines.flow.Flow

/** Hand-entered profit for the daily goal. */
@Dao
interface ProfitAdjustmentDao {

    @Insert
    suspend fun insert(adjustment: ProfitAdjustment): Long

    /** Total entered at or after [sinceMillis] (the start of the work day); 0 if none. */
    @Query("SELECT COALESCE(SUM(amount_lkr), 0) FROM profit_adjustments WHERE captured_at_millis >= :sinceMillis")
    fun observeSumSince(sinceMillis: Long): Flow<Double>

    @Query("SELECT COUNT(*) FROM profit_adjustments WHERE captured_at_millis >= :sinceMillis")
    fun observeCountSince(sinceMillis: Long): Flow<Int>

    /** Removes the most recent entry since [sinceMillis]: "undo last". Does nothing if there is none. */
    @Query(
        """
        DELETE FROM profit_adjustments WHERE id = (
            SELECT id FROM profit_adjustments
            WHERE captured_at_millis >= :sinceMillis
            ORDER BY captured_at_millis DESC, id DESC
            LIMIT 1
        )
        """,
    )
    suspend fun deleteLatestSince(sinceMillis: Long)
}
