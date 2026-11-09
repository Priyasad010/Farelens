package com.rideprofitanalyzer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.model.FuelType
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
            if (trimmed.isEmpty()) prefs.remove(KEY_DRIVER_API_KEY) else prefs[KEY_DRIVER_API_KEY] = trimmed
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

    private companion object {
        fun fuelPriceKey(type: FuelType) = doublePreferencesKey("fuel_price_${type.name}")
        val KEY_FUEL_PRICES_FROM = stringPreferencesKey("fuel_prices_effective_from")
        val KEY_FUEL_PRICES_SOURCE = stringPreferencesKey("fuel_prices_source")
        val KEY_FUEL_AUTO_UPDATE = booleanPreferencesKey("fuel_prices_auto_update")
        val KEY_FUEL_CHECKED_AT = longPreferencesKey("fuel_prices_checked_at")
        val KEY_AUTO_DETECT_VEHICLE = booleanPreferencesKey("auto_detect_vehicle")
        val KEY_OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val KEY_DRIVER_API_KEY = stringPreferencesKey("driver_api_key")
    }
}
