package com.rideprofitanalyzer.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rideprofitanalyzer.app
import com.rideprofitanalyzer.data.remote.FuelPriceSyncRepository
import java.util.concurrent.TimeUnit

/**
 * Checks for new Ceypetco fuel prices in the background, even when the app
 * isn't open. WorkManager runs it about every hour while there is internet,
 * survives reboots, and respects battery saver.
 */
class FuelPriceRefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        when (applicationContext.app.fuelPriceSyncRepository.refresh()) {
            FuelPriceSyncRepository.Result.FAILED ->
                // Retry with backoff a few times, then wait for the next hourly run.
                if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
            else -> Result.success()
        }

    companion object {
        private const val PERIODIC_WORK = "fuel-price-refresh-periodic"
        private const val ONE_TIME_WORK = "fuel-price-refresh-now"
        private const val REFRESH_INTERVAL_HOURS = 1L
        private const val MAX_RETRIES = 3

        private val needsInternet = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /** Sets up the hourly check (kept if already scheduled) and checks once now. */
        fun schedule(context: Context) {
            val periodic = PeriodicWorkRequestBuilder<FuelPriceRefreshWorker>(REFRESH_INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(needsInternet)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, periodic)
            refreshNow(context)
        }

        /** One check as soon as there is internet (app opened, Go live). */
        fun refreshNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<FuelPriceRefreshWorker>()
                .setConstraints(needsInternet)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(ONE_TIME_WORK, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
