package com.rideprofitanalyzer

import android.app.Application
import android.content.Context
import com.rideprofitanalyzer.data.db.AppDatabase
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import com.rideprofitanalyzer.data.remote.ApiConfig
import com.rideprofitanalyzer.data.remote.FuelPriceSyncRepository
import com.rideprofitanalyzer.work.FuelPriceRefreshWorker
import com.rideprofitanalyzer.data.remote.TripSyncRepository
import com.rideprofitanalyzer.data.repository.TripHistoryRepository
import com.rideprofitanalyzer.data.repository.VehicleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Application entry point and manual dependency container.
 *
 * Holds process-wide singletons so Activities, Services and Receivers share
 * the same instances. Swap for Hilt if the graph grows.
 */
class RideProfitApplication : Application() {

    /**
     * Scope for work that must outlive a single screen or service, e.g. a
     * DataStore write issued right before a service stops. Never cancelled;
     * it dies with the process.
     */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    val appSettings: AppSettingsDataStore by lazy { AppSettingsDataStore(this) }

    val vehicleRepository: VehicleRepository by lazy {
        VehicleRepository(database.vehicleProfileDao(), appSettings, applicationScope)
    }

    val tripHistoryRepository: TripHistoryRepository by lazy {
        TripHistoryRepository(database.tripLogDao())
    }

    val tripSyncRepository: TripSyncRepository by lazy {
        TripSyncRepository(database.tripLogDao(), ApiConfig.tripApiService, appSettings)
    }

    val fuelPriceSyncRepository: FuelPriceSyncRepository by lazy {
        FuelPriceSyncRepository(ApiConfig.fuelPriceApiService, ApiConfig.ceypetcoApiService, appSettings)
    }

    override fun onCreate() {
        super.onCreate()
        // Hourly background check for new Ceypetco fuel prices, plus one now.
        FuelPriceRefreshWorker.schedule(this)
    }
}

/** Shortcut to the [RideProfitApplication] from any Context. */
val Context.app: RideProfitApplication
    get() = applicationContext as RideProfitApplication
