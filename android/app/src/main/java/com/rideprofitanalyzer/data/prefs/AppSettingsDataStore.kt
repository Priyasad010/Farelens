package com.rideprofitanalyzer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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

    private companion object {
        val KEY_AUTO_DETECT_VEHICLE = booleanPreferencesKey("auto_detect_vehicle")
        val KEY_OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val KEY_DRIVER_API_KEY = stringPreferencesKey("driver_api_key")
    }
}
