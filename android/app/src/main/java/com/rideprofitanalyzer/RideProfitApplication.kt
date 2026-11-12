package com.rideprofitanalyzer

import android.app.Application
import android.content.Context
import com.rideprofitanalyzer.alerts.RideAlerter
import com.rideprofitanalyzer.data.db.AppDatabase
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import com.rideprofitanalyzer.data.export.ReportExporter
import com.rideprofitanalyzer.data.remote.ApiConfig
import com.rideprofitanalyzer.data.remote.AppUpdateRepository
import com.rideprofitanalyzer.data.remote.FuelPriceSyncRepository
import com.rideprofitanalyzer.data.remote.ProRepository
import com.rideprofitanalyzer.work.FuelPriceRefreshWorker
import com.rideprofitanalyzer.work.WeeklyReportWorker
import com.rideprofitanalyzer.data.remote.TripSyncRepository
import com.rideprofitanalyzer.data.repository.ExpenseRepository
import com.rideprofitanalyzer.data.repository.GoalRepository
import com.rideprofitanalyzer.data.repository.TripHistoryRepository
import com.rideprofitanalyzer.data.repository.VehicleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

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

    /** The daily profit goal and the hand entries that count towards it. */
    val goalRepository: GoalRepository by lazy {
        GoalRepository(database.tripLogDao(), database.profitAdjustmentDao(), appSettings)
    }

    /** Writes the CSV report for sharing (Pro). */
    val reportExporter: ReportExporter by lazy { ReportExporter(this) }

    /** The driver's own expenses (Pro). */
    val expenseRepository: ExpenseRepository by lazy { ExpenseRepository(database.expenseDao()) }

    /** Pro / Free access: asks the backend, caches the answer. Everything Pro-only checks this. */
    val proRepository: ProRepository by lazy { ProRepository(ApiConfig.tripApiService, appSettings) }

    /** Asks the backend whether this app version must or may be updated. */
    val appUpdateRepository: AppUpdateRepository by lazy { AppUpdateRepository(ApiConfig.tripApiService) }

    val tripSyncRepository: TripSyncRepository by lazy {
        TripSyncRepository(database.tripLogDao(), ApiConfig.tripApiService, appSettings) { proRepository.isProNow() }
    }

    val fuelPriceSyncRepository: FuelPriceSyncRepository by lazy {
        FuelPriceSyncRepository(ApiConfig.fuelPriceApiService, ApiConfig.ceypetcoApiService, appSettings)
    }

    /** Vibration + voice for each new ride request. Main thread only. */
    val rideAlerter: RideAlerter by lazy { RideAlerter(this) }

    override fun onCreate() {
        super.onCreate()
        // Hourly background check for new Ceypetco fuel prices, plus one now.
        FuelPriceRefreshWorker.schedule(this)

        // The Monday weekly summary (Pro); an already queued run is kept.
        WeeklyReportWorker.schedule(this)

        // Learn the plan (trial / paid) from the backend, at most every few hours.
        applicationScope.launch { proRepository.refreshStatusIfStale() }

        // Trips of a Free driver wait on the phone. The moment Pro starts (and on
        // each launch while Pro), upload whatever is waiting. syncPending never throws.
        applicationScope.launch {
            proRepository.isPro.filter { it }.collect { tripSyncRepository.syncPending() }
        }
    }
}

/** Shortcut to the [RideProfitApplication] from any Context. */
val Context.app: RideProfitApplication
    get() = applicationContext as RideProfitApplication
