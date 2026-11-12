package com.rideprofitanalyzer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.rideprofitanalyzer.domain.BigRideRule
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.model.FuelType
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rideprofitanalyzer.domain.CachedPlan
import com.rideprofitanalyzer.domain.PlanSource
import com.rideprofitanalyzer.domain.RideAlertSettings
import com.rideprofitanalyzer.domain.WorkDay
import com.rideprofitanalyzer.utils.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * DataStore must have exactly one instance per file in a process, so the
 * delegate lives at top level and is only reached through [AppSettingsDataStore].
 * The file name is unchanged from the earlier OverlayStateStore, so existing
 * settings carry over.
 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = Constants.DATASTORE_NAME,
)

/** Small app-wide key/value settings. */
class AppSettingsDataStore(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    /** Preferences that never fail: an unreadable file is treated as empty instead of crashing. */
    private val safeData: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    /**
     * Whether the user wants the overlay running, so BootReceiver can restore
     * it after a reboot or app update. This is the user's *intent* (they
     * pressed Start / Stop), not whether the service is alive: a system kill
     * leaves it true.
     */
    val overlayEnabled: Flow<Boolean> = safeData.map { it[KEY_OVERLAY_ENABLED] ?: false }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_OVERLAY_ENABLED] = enabled }
    }

    /**
     * API key for backend sync ("rpa_..."), issued by the fleet admin.
     * Empty when not set.
     *
     * Stored in app-private storage (allowBackup=false keeps it out of cloud
     * backups). It is not encrypted at rest; move it to a Keystore-backed
     * store if the threat model includes rooted devices.
     */
    val driverApiKey: Flow<String> = safeData.map { it[KEY_DRIVER_API_KEY].orEmpty() }

    suspend fun setDriverApiKey(apiKey: String) {
        dataStore.edit { prefs ->
            val trimmed = apiKey.trim()
            // A different key can be a different account, so its plan is unknown until checked.
            if (prefs[KEY_DRIVER_API_KEY] != trimmed) {
                prefs.remove(KEY_PLAN_SOURCE)
                prefs.remove(KEY_PLAN_PRO_UNTIL)
                prefs.remove(KEY_PLAN_CHECKED_AT)
                prefs.remove(KEY_BILLING_INFO_JSON)
            }
            if (trimmed.isEmpty()) prefs.remove(KEY_DRIVER_API_KEY) else prefs[KEY_DRIVER_API_KEY] = trimmed
        }
    }

    /**
     * The Pro/Free verdict from the last successful server check, or null if
     * there has been none for the current API key. The backend decides; this
     * is only a cache so the app keeps working offline until [CachedPlan.proUntilMillis].
     */
    val cachedPlan: Flow<CachedPlan?> = safeData.map { prefs ->
        val source = prefs[KEY_PLAN_SOURCE] ?: return@map null
        val checkedAt = prefs[KEY_PLAN_CHECKED_AT] ?: return@map null
        CachedPlan(
            source = PlanSource.fromWire(source),
            proUntilMillis = prefs[KEY_PLAN_PRO_UNTIL],
            checkedAtMillis = checkedAt,
        )
    }

    suspend fun setCachedPlan(plan: CachedPlan?) {
        dataStore.edit { prefs ->
            if (plan == null) {
                prefs.remove(KEY_PLAN_SOURCE)
                prefs.remove(KEY_PLAN_PRO_UNTIL)
                prefs.remove(KEY_PLAN_CHECKED_AT)
            } else {
                prefs[KEY_PLAN_SOURCE] = plan.source.name
                prefs[KEY_PLAN_CHECKED_AT] = plan.checkedAtMillis
                if (plan.proUntilMillis != null) {
                    prefs[KEY_PLAN_PRO_UNTIL] = plan.proUntilMillis
                } else {
                    prefs.remove(KEY_PLAN_PRO_UNTIL)
                }
            }
        }
    }

    /** The last GET /api/billing response as JSON (prices, bank details, reference code), for the Upgrade screen offline. */
    val billingInfoJson: Flow<String?> = safeData.map { it[KEY_BILLING_INFO_JSON] }

    suspend fun setBillingInfoJson(json: String?) {
        dataStore.edit { prefs ->
            if (json == null) prefs.remove(KEY_BILLING_INFO_JSON) else prefs[KEY_BILLING_INFO_JSON] = json
        }
    }

    /**
     * Price each ride with the vehicle profile matching its category on the
     * card ("BIKE" -> Bike) instead of the active profile. On by default.
     * Drivers whose one vehicle takes several service types (e.g. a car on
     * both "Flex" and "Mini") should turn it off and keep one active profile.
     */
    val autoDetectVehicle: Flow<Boolean> = safeData.map { it[KEY_AUTO_DETECT_VEHICLE] ?: true }

    suspend fun setAutoDetectVehicle(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_DETECT_VEHICLE] = enabled }
    }

    /**
     * Fuel prices (LKR per litre) used to work out running cost. Defaults to
     * the Ceypetco revision of 1 Nov 2026 until the driver saves their own.
     */
    val fuelPrices: Flow<FuelPrices> = safeData.map { prefs ->
        FuelPrices(
            pricesLkrPerLitre = FuelType.entries.associateWith { prefs[fuelPriceKey(it)] ?: it.defaultPriceLkr },
            effectiveFrom = prefs[KEY_FUEL_PRICES_FROM] ?: FuelPrices.DEFAULT_EFFECTIVE_FROM,
            source = prefs[KEY_FUEL_PRICES_SOURCE] ?: FuelPrices.SOURCE_DEFAULT,
        )
    }

    suspend fun setFuelPrices(prices: FuelPrices) {
        dataStore.edit { prefs ->
            FuelType.entries.forEach { prefs[fuelPriceKey(it)] = prices.priceOf(it) }
            prefs[KEY_FUEL_PRICES_FROM] = prices.effectiveFrom
            prefs[KEY_FUEL_PRICES_SOURCE] = prices.source
        }
    }

    /**
     * Fetch Ceypetco prices automatically (on by default). Turned off when the
     * driver types prices in by hand, so the next check doesn't overwrite them.
     */
    val fuelPricesAutoUpdate: Flow<Boolean> = safeData.map { it[KEY_FUEL_AUTO_UPDATE] ?: true }

    suspend fun setFuelPricesAutoUpdate(enabled: Boolean) {
        dataStore.edit { it[KEY_FUEL_AUTO_UPDATE] = enabled }
    }

    /** When prices were last successfully checked (epoch millis), or null if never. */
    val fuelPricesCheckedAt: Flow<Long?> = safeData.map { it[KEY_FUEL_CHECKED_AT] }

    suspend fun setFuelPricesCheckedAt(epochMillis: Long) {
        dataStore.edit { it[KEY_FUEL_CHECKED_AT] = epochMillis }
    }

    /**
     * True once the driver has looked at the PickMe/Uber commission rates (kept
     * them or changed them). Until then Home asks, because a wrong commission
     * makes every profit figure wrong.
     */
    val commissionConfirmed: Flow<Boolean> = safeData.map { it[KEY_COMMISSION_CONFIRMED] ?: false }

    suspend fun setCommissionConfirmed(confirmed: Boolean) {
        dataStore.edit { it[KEY_COMMISSION_CONFIRMED] = confirmed }
    }

    /** Daily profit goal in rupees (Pro). 0 = no goal. */
    val profitGoalLkr: Flow<Long> = safeData.map { it[KEY_PROFIT_GOAL_LKR] ?: 0L }

    suspend fun setProfitGoalLkr(goalLkr: Long) {
        dataStore.edit { prefs ->
            if (goalLkr <= 0L) prefs.remove(KEY_PROFIT_GOAL_LKR) else prefs[KEY_PROFIT_GOAL_LKR] = goalLkr
        }
    }

    /**
     * The hour (0-23) a work day starts, so rides after midnight still count for
     * the day the driver started. Defaults to [WorkDay.DEFAULT_START_HOUR].
     */
    val dayStartHour: Flow<Int> = safeData.map { prefs ->
        (prefs[KEY_DAY_START_HOUR] ?: WorkDay.DEFAULT_START_HOUR).coerceIn(0, 23)
    }

    suspend fun setDayStartHour(hour: Int) {
        dataStore.edit { it[KEY_DAY_START_HOUR] = hour.coerceIn(0, 23) }
    }

    /** Eyes-free alerts for each new ride request (all on by default). */
    val rideAlertSettings: Flow<RideAlertSettings> = safeData.map { prefs ->
        RideAlertSettings(
            vibrate = prefs[KEY_ALERT_VIBRATE] ?: true,
            voice = prefs[KEY_ALERT_VOICE] ?: true,
            voiceSaysAmount = prefs[KEY_ALERT_VOICE_AMOUNT] ?: true,
        )
    }

    suspend fun setRideAlertSettings(settings: RideAlertSettings) {
        dataStore.edit { prefs ->
            prefs[KEY_ALERT_VIBRATE] = settings.vibrate
            prefs[KEY_ALERT_VOICE] = settings.voice
            prefs[KEY_ALERT_VOICE_AMOUNT] = settings.voiceSaysAmount
        }
    }

    /** The Monday weekly summary notification (Pro). On unless the driver switches it off. */
    val weeklyReportEnabled: Flow<Boolean> = safeData.map { it[KEY_WEEKLY_REPORT] ?: true }

    suspend fun setWeeklyReportEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_WEEKLY_REPORT] = enabled }
    }

    /** The "big ride" alert limits (Pro). Limits of 0 are not used. */
    val bigRideRule: Flow<BigRideRule> = safeData.map { prefs ->
        BigRideRule(
            enabled = prefs[KEY_BIG_RIDE_ENABLED] ?: false,
            minTripKm = prefs[KEY_BIG_RIDE_KM] ?: 0.0,
            minFareLkr = prefs[KEY_BIG_RIDE_FARE] ?: 0.0,
            minProfitPerKm = prefs[KEY_BIG_RIDE_PROFIT] ?: 0.0,
        )
    }

    suspend fun setBigRideRule(rule: BigRideRule) {
        dataStore.edit { prefs ->
            prefs[KEY_BIG_RIDE_ENABLED] = rule.enabled
            prefs[KEY_BIG_RIDE_KM] = rule.minTripKm
            prefs[KEY_BIG_RIDE_FARE] = rule.minFareLkr
            prefs[KEY_BIG_RIDE_PROFIT] = rule.minProfitPerKm
        }
    }

    private companion object {
        val KEY_ALERT_VIBRATE = booleanPreferencesKey("ride_alert_vibrate")
        val KEY_ALERT_VOICE = booleanPreferencesKey("ride_alert_voice")
        val KEY_ALERT_VOICE_AMOUNT = booleanPreferencesKey("ride_alert_voice_amount")
        fun fuelPriceKey(type: FuelType) = doublePreferencesKey("fuel_price_${type.name}")
        val KEY_FUEL_PRICES_FROM = stringPreferencesKey("fuel_prices_effective_from")
        val KEY_FUEL_PRICES_SOURCE = stringPreferencesKey("fuel_prices_source")
        val KEY_FUEL_AUTO_UPDATE = booleanPreferencesKey("fuel_prices_auto_update")
        val KEY_FUEL_CHECKED_AT = longPreferencesKey("fuel_prices_checked_at")
        val KEY_AUTO_DETECT_VEHICLE = booleanPreferencesKey("auto_detect_vehicle")
        val KEY_OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val KEY_DRIVER_API_KEY = stringPreferencesKey("driver_api_key")
        val KEY_COMMISSION_CONFIRMED = booleanPreferencesKey("commission_confirmed")
        val KEY_PROFIT_GOAL_LKR = longPreferencesKey("profit_goal_lkr")
        val KEY_DAY_START_HOUR = intPreferencesKey("day_start_hour")
        val KEY_WEEKLY_REPORT = booleanPreferencesKey("weekly_report_enabled")
        val KEY_BIG_RIDE_ENABLED = booleanPreferencesKey("big_ride_enabled")
        val KEY_BIG_RIDE_KM = doublePreferencesKey("big_ride_min_km")
        val KEY_BIG_RIDE_FARE = doublePreferencesKey("big_ride_min_fare")
        val KEY_BIG_RIDE_PROFIT = doublePreferencesKey("big_ride_min_profit_per_km")
        val KEY_PLAN_SOURCE = stringPreferencesKey("plan_source")
        val KEY_PLAN_PRO_UNTIL = longPreferencesKey("plan_pro_until_millis")
        val KEY_PLAN_CHECKED_AT = longPreferencesKey("plan_checked_at_millis")
        val KEY_BILLING_INFO_JSON = stringPreferencesKey("billing_info_json")
    }
}
