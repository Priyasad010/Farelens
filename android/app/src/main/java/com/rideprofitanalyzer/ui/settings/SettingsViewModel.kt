package com.rideprofitanalyzer.ui.settings

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.RideProfitApplication
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import com.rideprofitanalyzer.data.remote.TripSyncRepository
import com.rideprofitanalyzer.data.repository.VehicleRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

/** Raw text from the edit dialog, exactly as typed. Percentages are 0–100. */
data class VehicleFormInput(
    val pickmeCommissionPercent: String,
    val uberCommissionPercent: String,
    val runningCostPerKm: String,
    val minProfitableRatePerKm: String,
)

/** Which fields failed validation. */
data class VehicleFormErrors(
    val pickmeCommission: Boolean = false,
    val uberCommission: Boolean = false,
    val runningCost: Boolean = false,
    val minProfitableRate: Boolean = false,
) {
    val hasErrors: Boolean get() = pickmeCommission || uberCommission || runningCost || minProfitableRate

    companion object {
        val NONE = VehicleFormErrors()
    }
}

/** A one-off snackbar message: a string resource plus its format arguments. */
data class UiMessage(@StringRes val resId: Int, val args: List<Any> = emptyList())

/**
 * Backs the Settings screen: the vehicle list (select active, edit rates)
 * and backend sync (API key, pending uploads, manual sync).
 *
 * Percentages are shown as 0–100 in the UI and stored as 0.0–1.0 fractions.
 */
class SettingsViewModel(
    private val repository: VehicleRepository,
    private val settings: AppSettingsDataStore,
    private val tripSync: TripSyncRepository,
) : ViewModel() {

    val profiles: StateFlow<List<VehicleProfile>> = repository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** The saved API key ("" if none). The UI only shows its last characters. */
    val apiKey: StateFlow<String> = settings.driverApiKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    val unsyncedCount: StateFlow<Int> = tripSync.unsyncedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val autoDetectVehicle: StateFlow<Boolean> = settings.autoDetectVehicle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    fun setAutoDetectVehicle(enabled: Boolean) {
        viewModelScope.launch { settings.setAutoDetectVehicle(enabled) }
    }

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    /** One-off snackbar messages. Each is delivered once. */
    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    /** Saves (or clears, if blank) the API key, then uploads anything pending. */
    fun saveApiKey(apiKey: String) {
        viewModelScope.launch {
            settings.setDriverApiKey(apiKey)
            if (apiKey.isBlank()) {
                _messages.send(UiMessage(R.string.message_key_cleared))
            } else {
                _messages.send(UiMessage(R.string.message_key_saved))
                runSync()
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch { runSync() }
    }

    private suspend fun runSync() {
        if (_isSyncing.value) return
        _isSyncing.value = true
        try {
            val message = when (val result = tripSync.syncPending()) {
                is TripSyncRepository.SyncResult.Success ->
                    if (result.rejected == 0) {
                        UiMessage(R.string.message_sync_done, listOf(result.uploaded))
                    } else {
                        UiMessage(R.string.message_sync_done_with_rejections, listOf(result.uploaded, result.rejected))
                    }
                TripSyncRepository.SyncResult.NotConfigured -> UiMessage(R.string.message_sync_no_key)
                TripSyncRepository.SyncResult.InvalidApiKey -> UiMessage(R.string.message_sync_invalid_key)
                is TripSyncRepository.SyncResult.NetworkError -> UiMessage(R.string.message_sync_offline)
            }
            _messages.send(message)
        } finally {
            _isSyncing.value = false
        }
    }

    fun setActive(profile: VehicleProfile) {
        if (profile.isActive) return
        viewModelScope.launch {
            try {
                repository.setActive(profile.id)
            } catch (e: IllegalArgumentException) {
                // Profile vanished between render and tap.
                Log.w(TAG, "setActive failed", e)
                _messages.send(UiMessage(R.string.message_activate_failed))
            }
        }
    }

    /** Pure validation; also used by the dialog to show field errors. */
    fun validate(input: VehicleFormInput): VehicleFormErrors = VehicleFormErrors(
        pickmeCommission = input.pickmeCommissionPercent.toNumberOrNull()?.takeIf { it in PERCENT_RANGE } == null,
        uberCommission = input.uberCommissionPercent.toNumberOrNull()?.takeIf { it in PERCENT_RANGE } == null,
        runningCost = input.runningCostPerKm.toNumberOrNull()?.takeIf { it in RATE_RANGE } == null,
        minProfitableRate = input.minProfitableRatePerKm.toNumberOrNull()?.takeIf { it in RATE_RANGE } == null,
    )

    /**
     * Validates [input] and, if valid, saves it onto [profile].
     * @return true if the input was valid and a save was started.
     */
    fun save(profile: VehicleProfile, input: VehicleFormInput): Boolean {
        if (validate(input).hasErrors) return false

        // Safe: validate() guarantees every field parses.
        val updated = profile.copy(
            pickmeCommissionRate = input.pickmeCommissionPercent.toNumberOrNull()!! / 100.0,
            uberCommissionRate = input.uberCommissionPercent.toNumberOrNull()!! / 100.0,
            runningCostPerKm = input.runningCostPerKm.toNumberOrNull()!!,
            minProfitableRatePerKm = input.minProfitableRatePerKm.toNumberOrNull()!!,
        )
        viewModelScope.launch {
            try {
                repository.update(updated)
                _messages.send(UiMessage(R.string.message_saved))
            } catch (e: Exception) {
                // SQLiteException etc. Never swallow cancellation.
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e(TAG, "Saving profile ${profile.id} failed", e)
                _messages.send(UiMessage(R.string.message_save_failed))
            }
        }
        return true
    }

    companion object {
        private const val TAG = "SettingsViewModel"
        private const val STOP_TIMEOUT_MS = 5_000L

        private val PERCENT_RANGE = 0.0..100.0

        /** Upper bound guards against typos like an extra zero. */
        private val RATE_RANGE = 0.0..10_000.0

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RideProfitApplication
                SettingsViewModel(app.vehicleRepository, app.appSettings, app.tripSyncRepository)
            }
        }
    }
}

/** Accepts "12.5" and "12,5" (some keyboards use a comma decimal separator). */
private fun String.toNumberOrNull(): Double? =
    trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/** Formats a value for an input field without float noise: 0.15 * 100 -> "15", 12.50 -> "12.5". */
internal fun Double.toInputText(): String =
    BigDecimal(this).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/** Fraction (0.15) -> percent input text ("15"). */
internal fun Double.toPercentInputText(): String = (this * 100.0).toInputText()
