package com.rideprofitanalyzer.data.remote

import android.util.Log
import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps the app's fuel prices in step with Ceypetco, automatically.
 *
 * Sources, in order:
 * 1. Our backend (GET /api/fuel-prices): polls Ceypetco every 30 min and
 *    sanity-checks changes; one place to fix if Ceypetco changes its feed.
 * 2. Ceypetco's public feed directly, when the backend can't be reached
 *    (offline server, not deployed yet).
 *
 * Saving new prices updates [AppSettingsDataStore.fuelPrices]; every vehicle
 * profile is priced from that flow, so the overlay and all screens
 * recalculate immediately. Runs hourly from FuelPriceRefreshWorker, and on
 * app start / Go live.
 */
class FuelPriceSyncRepository(
    private val backend: FuelPriceApiService,
    private val ceypetco: CeypetcoApiService,
    private val settings: AppSettingsDataStore,
) {

    enum class Result {
        /** New prices saved. */
        UPDATED,

        /** Checked; prices were already current. */
        UNCHANGED,

        /** The driver switched automatic updates off (entered prices by hand). */
        AUTO_OFF,

        /** Neither source could be read; try again later. */
        FAILED,
    }

    private val mutex = Mutex()

    suspend fun refresh(): Result = mutex.withLock {
        if (!settings.fuelPricesAutoUpdate.first()) return@withLock Result.AUTO_OFF

        val latest = fetchFromBackend() ?: fetchFromCeypetco() ?: return@withLock Result.FAILED
        settings.setFuelPricesCheckedAt(System.currentTimeMillis())

        val current = settings.fuelPrices.first()
        if (current.samePricesAs(latest)) {
            // Same numbers; just record that they are now confirmed by Ceypetco.
            if (current.source != FuelPrices.SOURCE_AUTO) settings.setFuelPrices(latest)
            return@withLock Result.UNCHANGED
        }
        settings.setFuelPrices(latest)
        Log.i(TAG, "Fuel prices updated (from ${latest.effectiveFrom}): ${latest.pricesLkrPerLitre}")
        Result.UPDATED
    }

    private suspend fun fetchFromBackend(): FuelPrices? = safely("backend") {
        val response = backend.getFuelPrices()
        if (response.isSuccessful) FuelPriceParser.fromBackend(response.body()?.fuelPrices) else null
    }

    private suspend fun fetchFromCeypetco(): FuelPrices? = safely("Ceypetco") {
        val response = ceypetco.getActivePrices()
        val body = response.body()
        if (response.isSuccessful && body?.success == true) FuelPriceParser.fromCeypetco(body.data) else null
    }

    /** Runs [block], turning any failure except cancellation into null. */
    private suspend fun safely(sourceName: String, block: suspend () -> FuelPrices?): FuelPrices? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fuel prices from $sourceName unavailable: ${e.message}")
            null
        }

    private companion object {
        const val TAG = "FuelPriceSync"
    }
}
