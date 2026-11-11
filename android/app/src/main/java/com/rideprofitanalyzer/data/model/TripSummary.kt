package com.rideprofitanalyzer.data.model

import androidx.room.ColumnInfo

/** Aggregate over a set of [TripLog]s (query result, not a table). */
data class TripSummary(
    @ColumnInfo(name = "trip_count") val tripCount: Int,
    /** Null when there are no trips. */
    @ColumnInfo(name = "avg_net") val avgNetProfitPerKm: Double?,
    @ColumnInfo(name = "best_net") val bestNetProfitPerKm: Double?,
    @ColumnInfo(name = "green_count") val greenCount: Int,
    /** Requests the driver marked as taken (a ride they actually did). */
    @ColumnInfo(name = "accepted_count") val acceptedCount: Int = 0,
    /** Rupee profit of the taken rides; rides with an unknown profit count as 0. */
    @ColumnInfo(name = "accepted_profit_lkr") val acceptedProfitLkr: Double = 0.0,
) {
    /** Share of trips rated GREEN, 0–100, or null when there are no trips. */
    val greenPercent: Int?
        get() = if (tripCount == 0) null else Math.round(greenCount * 100f / tripCount)

    /** Share of requests that were taken, 0–100, or null when there are no requests. */
    val takenPercent: Int?
        get() = if (tripCount == 0) null else Math.round(acceptedCount * 100f / tripCount)

    companion object {
        val EMPTY = TripSummary(tripCount = 0, avgNetProfitPerKm = null, bestNetProfitPerKm = null, greenCount = 0)
    }
}
