package com.rideprofitanalyzer.utils

/**
 * App-wide constants. Monetary values are in LKR.
 * Rates and fuel costs here are defaults only; users override them in settings.
 */
object Constants {

    // ---------------------------------------------------------------------
    // Ride-hailing app package names
    // ---------------------------------------------------------------------
    object Packages {
        /** "PickMe Driver (Sri Lanka)" on Google Play. */
        const val PICKME_DRIVER = "com.pickme.driver.byod"
        const val PICKME_PASSENGER = "com.pickme.passenger"
        const val UBER_DRIVER = "com.ubercab.driver"
        const val UBER = "com.ubercab"

        val PICKME: Set<String> = setOf(PICKME_DRIVER, PICKME_PASSENGER)
        val UBER_ALL: Set<String> = setOf(UBER_DRIVER, UBER)

        /** Must stay in sync with packageNames in accessibility_service_config.xml. */
        val SUPPORTED: Set<String> = PICKME + UBER_ALL
    }

    // ---------------------------------------------------------------------
    // Intent actions
    // ---------------------------------------------------------------------
    object Actions {
        private const val PREFIX = "com.rideprofitanalyzer.action"

        const val START_OVERLAY = "$PREFIX.START_OVERLAY"
        const val STOP_OVERLAY = "$PREFIX.STOP_OVERLAY"
        const val SHOW_RIDE = "$PREFIX.SHOW_RIDE"
        const val HIDE_RIDE = "$PREFIX.HIDE_RIDE"
    }

    object Extras {
        const val FARE = "extra_fare"
        const val DISTANCE_KM = "extra_distance_km"
        const val PLATFORM = "extra_platform"
    }

    // ---------------------------------------------------------------------
    // Platform commission (fraction of fare taken by the platform)
    // ---------------------------------------------------------------------
    // Fallbacks only; per-vehicle defaults live in data.model.VehicleType.
    object Commission {
        const val PICKME = 0.20
        const val UBER = 0.25
    }

    // Default running costs per vehicle type live in
    // com.rideprofitanalyzer.data.model.VehicleType.

    // ---------------------------------------------------------------------
    // Profitability thresholds (net profit LKR per km)
    //   GREEN  : >= 60
    //   AMBER  : 40 – 59.99
    //   RED    : < 40
    // ---------------------------------------------------------------------
    object Thresholds {
        const val GREEN_MIN_PROFIT_PER_KM = 60.0
        const val AMBER_MIN_PROFIT_PER_KM = 40.0
    }

    // ---------------------------------------------------------------------
    // Notifications
    // ---------------------------------------------------------------------
    object Notifications {
        const val OVERLAY_CHANNEL_ID = "overlay_service_channel"
        const val OVERLAY_NOTIFICATION_ID = 1001
        const val WEEKLY_NOTIFICATION_ID = 1002
    }

    // ---------------------------------------------------------------------
    // Persistence
    // ---------------------------------------------------------------------
    const val DATABASE_NAME = "ride_profit_analyzer.db"
    const val DATASTORE_NAME = "ride_profit_settings"
}
