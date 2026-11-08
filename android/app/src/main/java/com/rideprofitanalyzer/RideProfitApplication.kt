package com.rideprofitanalyzer

import android.app.Application
import android.content.Context
import com.rideprofitanalyzer.data.db.AppDatabase
import com.rideprofitanalyzer.data.prefs.OverlayStateStore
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

    val vehicleRepository: VehicleRepository by lazy {
        VehicleRepository(AppDatabase.getInstance(this).vehicleProfileDao(), applicationScope)
    }

    val overlayStateStore: OverlayStateStore by lazy { OverlayStateStore(this) }
}

/** Shortcut to the [RideProfitApplication] from any Context. */
val Context.app: RideProfitApplication
    get() = applicationContext as RideProfitApplication
