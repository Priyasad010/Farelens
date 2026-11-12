package com.rideprofitanalyzer.data.repository

import com.rideprofitanalyzer.data.db.ExpenseDao
import com.rideprofitanalyzer.data.model.Expense
import com.rideprofitanalyzer.domain.ExpenseCategory
import com.rideprofitanalyzer.domain.Expenses
import kotlinx.coroutines.flow.Flow

/** The driver's own expenses (fuel, service, food, fees). Local only. */
class ExpenseRepository(
    private val dao: ExpenseDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun observeSince(sinceMillis: Long): Flow<List<Expense>> = dao.observeSince(sinceMillis)

    suspend fun add(amountLkr: Double, category: ExpenseCategory, note: String) {
        val cleanNote = note.trim().take(Expenses.MAX_NOTE_LENGTH).ifEmpty { null }
        dao.insert(Expense(amountLkr = amountLkr, category = category.name, note = cleanNote, capturedAtMillis = clock()))
    }

    suspend fun delete(id: Long) = dao.delete(id)
}
