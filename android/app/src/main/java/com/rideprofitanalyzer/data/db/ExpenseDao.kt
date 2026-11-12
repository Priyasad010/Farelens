package com.rideprofitanalyzer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.rideprofitanalyzer.data.model.Expense
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Insert
    suspend fun insert(expense: Expense): Long

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun delete(id: Long)

    /** Expenses entered at or after [sinceMillis], newest first. */
    @Query("SELECT * FROM expenses WHERE captured_at_millis >= :sinceMillis ORDER BY captured_at_millis DESC, id DESC")
    fun observeSince(sinceMillis: Long): Flow<List<Expense>>
}
