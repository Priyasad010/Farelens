package com.rideprofitanalyzer.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Money the driver spent while working (fuel, service, food, fees...). Local only. */
@Entity(
    tableName = Expense.TABLE_NAME,
    indices = [Index(value = ["captured_at_millis"])],
)
data class Expense(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "amount_lkr")
    val amountLkr: Double,

    /** An [com.rideprofitanalyzer.domain.ExpenseCategory] name. */
    @ColumnInfo(name = "category")
    val category: String,

    /** Optional short note, e.g. "Ceypetco Kandy". */
    @ColumnInfo(name = "note")
    val note: String? = null,

    /** When the driver entered it, epoch millis. */
    @ColumnInfo(name = "captured_at_millis")
    val capturedAtMillis: Long,
) {
    companion object {
        const val TABLE_NAME = "expenses"
    }
}
