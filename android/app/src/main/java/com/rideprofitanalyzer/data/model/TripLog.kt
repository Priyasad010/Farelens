package com.rideprofitanalyzer.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rideprofitanalyzer.domain.ProfitabilityLevel
import com.rideprofitanalyzer.domain.model.RidePlatform
import java.util.UUID

/**
 * A rated ride request, stored locally first (outbox pattern) and uploaded
 * to POST /api/trips by TripSyncRepository.
 *
 * Lifecycle:
 * - inserted with synced = false
 * - uploaded           -> synced = true
 * - rejected by server -> syncError set (e.g. validation failure); not retried
 * - network failure    -> unchanged, retried on the next sync
 *
 * Uniqueness:
 * - [clientTripId] is sent to the backend, which uses it to make retried
 *   uploads idempotent.
 * - (platform, capturedAtMillis) identifies one ride from RideReaderService.
 *   The unique index drops duplicates, e.g. when RideEventBus replays its
 *   last ride after the overlay restarts.
 */
@Entity(
    tableName = TripLog.TABLE_NAME,
    indices = [
        Index(value = ["client_trip_id"], unique = true),
        Index(value = ["platform", "captured_at_millis"], unique = true),
        Index(value = ["synced"]),
    ],
)
data class TripLog(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "client_trip_id")
    val clientTripId: String = UUID.randomUUID().toString(),

    @ColumnInfo(name = "platform")
    val platform: RidePlatform,

    @ColumnInfo(name = "vehicle_type")
    val vehicleType: VehicleType,

    /** Gross fare, LKR. */
    @ColumnInfo(name = "fare")
    val fare: Double,

    @ColumnInfo(name = "distance_km")
    val distanceKm: Double,

    /** Computed with the active vehicle profile at the time the ride was seen. */
    @ColumnInfo(name = "net_profit_per_km")
    val netProfitPerKm: Double,

    @ColumnInfo(name = "profitability_level")
    val profitabilityLevel: ProfitabilityLevel,

    /** When RideReaderService read the ride, epoch millis. */
    @ColumnInfo(name = "captured_at_millis")
    val capturedAtMillis: Long,

    @ColumnInfo(name = "synced")
    val synced: Boolean = false,

    /** Non-null when the server permanently rejected this trip; it won't be retried. */
    @ColumnInfo(name = "sync_error")
    val syncError: String? = null,
) {
    companion object {
        const val TABLE_NAME = "trip_logs"
    }
}
