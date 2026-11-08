package com.rideprofitanalyzer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.rideprofitanalyzer.utils.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * DataStore must have exactly one instance per file in a process, so the
 * delegate lives at top level and is only reached through [OverlayStateStore].
 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = Constants.DATASTORE_NAME,
)

/**
 * Persists whether the user wants the overlay running, so BootReceiver can
 * restore it after a reboot or app update.
 *
 * This records the user's *intent* (they pressed Start / Stop), not whether
 * the service happens to be alive. A system kill leaves it true, so the
 * overlay comes back.
 */
class OverlayStateStore(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    val overlayEnabled: Flow<Boolean> = dataStore.data
        .catch { e ->
            // A corrupt or unreadable file should not crash boot; treat as defaults.
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[KEY_OVERLAY_ENABLED] ?: false }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_OVERLAY_ENABLED] = enabled }
    }

    private companion object {
        val KEY_OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
    }
}
