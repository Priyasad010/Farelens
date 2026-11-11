package com.rideprofitanalyzer.data.remote

import android.util.Log
import com.rideprofitanalyzer.data.db.TripLogDao
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import com.rideprofitanalyzer.data.remote.dto.TokenRequest
import com.rideprofitanalyzer.data.remote.dto.TripRequest
import com.rideprofitanalyzer.domain.FareCalculator
import com.rideprofitanalyzer.domain.model.RideData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.Response
import java.io.IOException
import java.time.Instant

/**
 * Logs rated rides locally and uploads them to the backend.
 *
 * Outbox pattern: [record] always writes to Room first, so no trip is lost
 * when offline. [syncPending] then uploads everything not yet synced, oldest
 * first. Nothing here throws to the caller except coroutine cancellation, so
 * it cannot crash the overlay.
 *
 * Failure handling:
 * - Network error / 5xx / 408 / 429 -> stop and retry everything later.
 * - Other 4xx (e.g. validation)     -> mark that trip rejected, continue.
 * - 401 on upload                   -> refresh the token once, retry.
 * - 401/403 from the API key        -> stop; the key is wrong or revoked.
 *
 * Retries currently happen on the next ride and each time the overlay
 * starts. WorkManager with a network constraint would retry sooner.
 */
class TripSyncRepository(
    private val tripLogDao: TripLogDao,
    private val api: TripApiService,
    private val settings: AppSettingsDataStore,
    /** Cloud backup is a Pro feature: Free drivers keep trips on the phone only. */
    private val isPro: suspend () -> Boolean,
) {

    sealed interface SyncResult {
        /** All pending trips were processed. [rejected] were refused by the server. */
        data class Success(val uploaded: Int, val rejected: Int) : SyncResult
        data object NotConfigured : SyncResult

        /** Free plan: trips stay on the phone and upload once the driver is Pro. */
        data object NotPro : SyncResult
        data object InvalidApiKey : SyncResult
        /** Server unreachable or erroring; [uploaded] trips got through before it failed. */
        data class NetworkError(val uploaded: Int) : SyncResult
    }

    private class InvalidApiKeyException : Exception("API key rejected by server")

    private data class CachedToken(val apiKey: String, val value: String, val expiresAtMillis: Long)

    /** Serializes syncs: overlapping calls would upload the same rows twice. */
    private val syncMutex = Mutex()

    /** Only read or written while holding [syncMutex]. */
    private var cachedToken: CachedToken? = null

    val unsyncedCount: Flow<Int> = tripLogDao.observeUnsyncedCount()

    /**
     * Rates [ride] with [profile] and saves it to the local log.
     *
     * @return true if it was a new ride, false if it was already logged
     *   (e.g. replayed after the overlay restarted).
     */
    suspend fun record(ride: RideData, profile: VehicleProfile): Boolean {
        // Same figure the overlay showed: profit per km driven, pickup included.
        val result = FareCalculator.calculateRideProfit(
            fareTotal = ride.fare,
            tripKm = ride.distanceKm,
            pickupKm = ride.pickupDistanceKm ?: 0.0,
            profile = profile,
            platform = ride.platform,
        )
        val trip = TripLog(
            platform = ride.platform,
            vehicleType = profile.vehicleType,
            fare = ride.fare,
            distanceKm = ride.distanceKm,
            netProfitPerKm = result.profitPerKmDriven,
            profitabilityLevel = result.level,
            capturedAtMillis = ride.capturedAtMillis,
            profitLkr = result.profit,
            pickupKm = ride.pickupDistanceKm,
            tripMinutes = ride.tripMinutes,
            pickupMinutes = ride.pickupMinutes,
        )
        return tripLogDao.insert(trip) != DUPLICATE_ROW_ID
    }

    /** Uploads every pending trip. Safe to call often and from multiple places. */
    suspend fun syncPending(): SyncResult = syncMutex.withLock {
        val apiKey = settings.driverApiKey.first().trim()
        if (apiKey.isEmpty()) return@withLock SyncResult.NotConfigured
        // Trips are always saved locally (record); only the upload waits for Pro.
        if (!isPro()) return@withLock SyncResult.NotPro

        var uploaded = 0
        var rejected = 0
        try {
            // Each pass marks every row synced or rejected (or throws), so this ends.
            while (true) {
                val batch = tripLogDao.getUnsynced()
                if (batch.isEmpty()) break
                for (trip in batch) {
                    val rejection = upload(trip, apiKey)
                    if (rejection == null) {
                        tripLogDao.markSynced(trip.id)
                        uploaded++
                    } else {
                        Log.w(TAG, "Trip ${trip.clientTripId} rejected: $rejection")
                        tripLogDao.markRejected(trip.id, rejection)
                        rejected++
                    }
                }
            }
            if (uploaded + rejected > 0) Log.i(TAG, "Sync done: $uploaded uploaded, $rejected rejected")
            SyncResult.Success(uploaded, rejected)
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidApiKeyException) {
            Log.w(TAG, "Sync stopped: API key rejected")
            cachedToken = null
            SyncResult.InvalidApiKey
        } catch (e: Exception) {
            // IOException, HTTP 5xx, malformed response, DB error: retry later.
            Log.w(TAG, "Sync interrupted after $uploaded uploads; will retry", e)
            SyncResult.NetworkError(uploaded)
        }
    }

    /**
     * Uploads one trip.
     * @return null on success, or the rejection reason for a permanent 4xx.
     * @throws IOException for transient failures, InvalidApiKeyException for auth failures.
     */
    private suspend fun upload(trip: TripLog, apiKey: String): String? {
        val request = trip.toRequest()
        var response = api.postTrip(bearer(apiKey), request)
        if (response.code() == HTTP_UNAUTHORIZED) {
            // Token expired early or the server's signing secret changed.
            cachedToken = null
            response = api.postTrip(bearer(apiKey), request)
        }
        val code = response.code()
        return when {
            response.isSuccessful -> null
            code == HTTP_UNAUTHORIZED || code == HTTP_FORBIDDEN -> throw InvalidApiKeyException()
            code in RETRYABLE_CLIENT_ERRORS || code >= 500 -> throw IOException("HTTP $code")
            else -> "HTTP $code: ${response.errorSnippet()}"
        }
    }

    private suspend fun bearer(apiKey: String): String = "Bearer ${accessToken(apiKey)}"

    private suspend fun accessToken(apiKey: String): String {
        val now = System.currentTimeMillis()
        cachedToken
            ?.takeIf { it.apiKey == apiKey && now < it.expiresAtMillis - TOKEN_REFRESH_MARGIN_MS }
            ?.let { return it.value }

        val response = api.getToken(TokenRequest(apiKey))
        if (response.code() == HTTP_UNAUTHORIZED) throw InvalidApiKeyException()
        if (!response.isSuccessful) throw IOException("Token request failed: HTTP ${response.code()}")

        val body = response.body()
        val token = body?.accessToken?.takeIf { it.isNotBlank() }
            ?: throw IOException("Token response missing accessToken")
        val lifetimeMillis = (body.expiresIn ?: DEFAULT_TOKEN_LIFETIME_SECONDS) * 1000
        cachedToken = CachedToken(apiKey, token, now + lifetimeMillis)
        return token
    }

    private fun TripLog.toRequest() = TripRequest(
        clientTripId = clientTripId,
        platform = platform.name,
        vehicleType = vehicleType.name,
        fare = fare,
        distanceKm = distanceKm,
        netProfitPerKm = netProfitPerKm,
        profitabilityLevel = profitabilityLevel.name,
        capturedAt = Instant.ofEpochMilli(capturedAtMillis).toString(),
    )

    private fun Response<*>.errorSnippet(): String =
        try {
            errorBody()?.string()?.take(MAX_ERROR_LENGTH).orEmpty()
        } catch (e: IOException) {
            ""
        }

    private companion object {
        const val TAG = "TripSync"
        const val DUPLICATE_ROW_ID = -1L
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        /** Request timeout and rate limiting: worth retrying later. */
        val RETRYABLE_CLIENT_ERRORS = setOf(408, 429)
        const val TOKEN_REFRESH_MARGIN_MS = 60_000L
        const val DEFAULT_TOKEN_LIFETIME_SECONDS = 15 * 60L
        const val MAX_ERROR_LENGTH = 300
    }
}
