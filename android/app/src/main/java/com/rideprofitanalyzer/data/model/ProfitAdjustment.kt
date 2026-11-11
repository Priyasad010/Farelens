package com.rideprofitanalyzer.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Profit the driver added by hand towards the daily goal, e.g. for a ride the
 * app did not see (overlay off). Negative for a correction. Local only.
 */
@Entity(
    tableName = ProfitAdjustment.TABLE_NAME,
    indices = [Index(value = ["captured_at_millis"])],
)
data class ProfitAdjustment(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    /** Rupees added (positive) or taken off (negative). */
    @ColumnInfo(name = "amount_lkr")
    val amountLkr: Double,

    /** When the driver entered it, epoch millis: decides which work day it belongs to. */
    @ColumnInfo(name = "captured_at_millis")
    val capturedAtMillis: Long,
) {
    companion object {
        const val TABLE_NAME = "profit_adjustments"
    }
}
