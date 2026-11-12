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
import com.rideprofitanalyzer.alerts.RideAlerter
import com.rideprofitanalyzer.domain.BigRide
import com.rideprofitanalyzer.domain.BigRideRule
import com.rideprofitanalyzer.domain.CommissionPercents
import com.rideprofitanalyzer.domain.CommissionRates
import com.rideprofitanalyzer.domain.ProStatus
import com.rideprofitanalyzer.domain.ProfitGoal
import com.rideprofitanalyzer.domain.RideAlertPolicy
import com.rideprofitanalyzer.domain.RideAlertSettings
import com.rideprofitanalyzer.domain.WorkDay
import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.model.FuelType
import com.rideprofitanalyzer.data.model.VehicleProfile
import java.time.LocalDate
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import com.rideprofitanalyzer.data.remote.FuelPriceSyncRepository
import com.rideprofitanalyzer.data.remote.ProRepository
import com.rideprofitanalyzer.data.remote.TripSyncRepository
import com.rideprofitanalyzer.data.repository.VehicleRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

/** Raw text from the edit dialog, exactly as typed. Percentages are 0–100. */
data class VehicleFormInput(
    val pickmeCommissionPercent: String,
    val uberCommissionPercent: String,
    val fuelType: FuelType,
    val kmPerLitre: String,
    val maintenancePerKm: String,
    val minProfitableRatePerKm: String,
)

/** Which fields failed validation. */
data class VehicleFormErrors(
    val pickmeCommission: Boolean = false,
    val uberCommission: Boolean = false,
    val kmPerLitre: Boolean = false,
    val maintenance: Boolean = false,
    val minProfitableRate: Boolean = false,
) {
    val hasErrors: Boolean
        get() = pickmeCommission || uberCommission || kmPerLitre || maintenance || minProfitableRate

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
    private val fuelPriceSync: FuelPriceSyncRepository,
    private val rideAlerter: RideAlerter,
    private val pro: ProRepository,
) : ViewModel() {

    /** True while Pro features are unlocked (trial or paid). Free drivers see locked rows. */
    val isPro: StateFlow<Boolean> = pro.isPro
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    /** The plan for the "Your plan" card; null until DataStore has answered. */
    val proStatus: StateFlow<ProStatus?> = pro.status
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** The PickMe/Uber commission of the active vehicle (the same for every vehicle); null if none is active. */
    val commission: StateFlow<CommissionPercents?> = repository.activeProfile
        .map { profile -> profile?.let { CommissionRates.toPercents(it.pickmeCommissionRate, it.uberCommissionRate) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Applies new commission rates (fractions) to every vehicle. */
    fun saveCommission(pickme: Double, uber: Double) {
        viewModelScope.launch {
            repository.setCommissionForAll(pickme, uber)
            settings.setCommissionConfirmed(true)
            _messages.send(UiMessage(R.string.message_commission_saved))
        }
    }

    /** Daily profit goal in rupees (0 = off) and the hour a work day starts. */
    val profitGoalLkr: StateFlow<Long> = settings.profitGoalLkr
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0L)

    val dayStartHour: StateFlow<Int> = settings.dayStartHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WorkDay.DEFAULT_START_HOUR)

    /** Saves the goal typed by the driver (blank turns it off) and the work-day start hour. */
    fun saveGoal(goalText: String, startHour: Int) {
        val goal = ProfitGoal.parseGoal(goalText)
        viewModelScope.launch {
            if (goal == null) {
                _messages.send(UiMessage(R.string.message_goal_invalid))
                return@launch
            }
            settings.setProfitGoalLkr(goal)
            settings.setDayStartHour(startHour)
            _messages.send(UiMessage(if (goal == 0L) R.string.message_goal_removed else R.string.message_goal_saved))
        }
    }

    /** The Monday weekly summary notification (Pro). */
    val weeklyReportEnabled: StateFlow<Boolean> = settings.weeklyReportEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    fun setWeeklyReportEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setWeeklyReportEnabled(enabled) }
    }

    /** The "big ride" alert limits (Pro). */
    val bigRideRule: StateFlow<BigRideRule> = settings.bigRideRule
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BigRideRule())

    /** Saves the three limits typed by the driver; a blank limit is not used. */
    fun saveBigRide(enabled: Boolean, kmText: String, fareText: String, profitText: String) {
        val km = BigRide.parseLimit(kmText)
        val fare = BigRide.parseLimit(fareText)
        val profit = BigRide.parseLimit(profitText)
        viewModelScope.launch {
            if (km == null || fare == null || profit == null) {
                _messages.send(UiMessage(R.string.message_bigride_invalid))
                return@launch
            }
            val rule = BigRideRule(enabled, km, fare, profit)
            if (enabled && !rule.hasLimits) {
                _messages.send(UiMessage(R.string.message_bigride_need_limit))
                return@launch
            }
            settings.setBigRideRule(rule)
            _messages.send(UiMessage(R.string.message_bigride_saved))
        }
    }

    /** Vibration / voice on each new ride request. */
    val rideAlertSettings: StateFlow<RideAlertSettings> = settings.rideAlertSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RideAlertSettings())

    fun setRideAlertSettings(value: RideAlertSettings) {
        viewModelScope.launch { settings.setRideAlertSettings(value) }
    }

    /**
     * "Test" button: plays a sample good-ride alert exactly as a real ride
     * would sound for this plan (Free: one short buzz, no voice).
     */
    fun playSampleAlert() {
        viewModelScope.launch {
            val isPro = pro.isProNow()
            val current = RideAlertPolicy.effectiveSettings(rideAlertSettings.value, isPro)
            if (!current.anyEnabled) {
                _messages.send(UiMessage(R.string.message_alerts_all_off))
                return@launch
            }
            rideAlerter.playSample(current, simpleVibration = !isPro)
        }
    }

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

    /** Current fuel prices (LKR/L), used for running cost. */
    val fuelPrices: StateFlow<FuelPrices> = settings.fuelPrices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FuelPrices.DEFAULT)

    /** Per-fuel validity of the fuel price dialog; true = invalid. */
    fun validateFuelPrices(input: Map<FuelType, String>): Map<FuelType, Boolean> =
        FuelType.entries.associateWith { type ->
            input[type]?.toNumberOrNull()?.takeIf { it in FUEL_PRICE_RANGE } == null
        }

    /**
     * Saves fuel prices typed in by the driver, dated today, and turns
     * automatic updates off so the next check doesn't overwrite them.
     * @return true if every price was valid and saved.
     */
    fun saveFuelPrices(input: Map<FuelType, String>): Boolean {
        if (validateFuelPrices(input).values.any { it }) return false
        val prices = FuelPrices(
            pricesLkrPerLitre = FuelType.entries.associateWith { input.getValue(it).toNumberOrNull()!! },
            effectiveFrom = LocalDate.now().toString(),
            source = FuelPrices.SOURCE_MANUAL,
        )
        viewModelScope.launch {
            settings.setFuelPrices(prices)
            settings.setFuelPricesAutoUpdate(false)
            _messages.send(UiMessage(R.string.message_fuel_manual_auto_off))
        }
        return true
    }

    /** Automatic Ceypetco updates on/off. */
    val fuelAutoUpdate: StateFlow<Boolean> = settings.fuelPricesAutoUpdate
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    /** Last successful check, epoch millis, or null if never. */
    val fuelCheckedAt: StateFlow<Long?> = settings.fuelPricesCheckedAt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _isCheckingFuel = MutableStateFlow(false)
    val isCheckingFuel: StateFlow<Boolean> = _isCheckingFuel.asStateFlow()

    fun setFuelAutoUpdate(enabled: Boolean) {
        viewModelScope.launch {
            settings.setFuelPricesAutoUpdate(enabled)
            if (enabled) checkFuelPricesNow()
        }
    }

    /** "Check now": fetch Ceypetco prices immediately and say what happened. */
    fun checkFuelPricesNow() {
        if (_isCheckingFuel.value) return
        viewModelScope.launch {
            _isCheckingFuel.value = true
            try {
                val message = when (fuelPriceSync.refresh()) {
                    FuelPriceSyncRepository.Result.UPDATED -> R.string.message_fuel_updated
                    FuelPriceSyncRepository.Result.UNCHANGED -> R.string.message_fuel_unchanged
                    FuelPriceSyncRepository.Result.AUTO_OFF -> R.string.message_fuel_auto_off
                    FuelPriceSyncRepository.Result.FAILED -> R.string.message_fuel_failed
                }
                _messages.send(UiMessage(message))
            } finally {
                _isCheckingFuel.value = false
            }
        }
    }

    /**
     * Running cost (LKR/km) the edit dialog would save, for a live preview,
     * or null while km/L or maintenance is not a valid number yet.
     */
    fun previewRunningCost(input: VehicleFormInput): Double? {
        val kmPerLitre = input.kmPerLitre.toNumberOrNull()?.takeIf { it in KM_PER_LITRE_RANGE } ?: return null
        val maintenance = input.maintenancePerKm.toNumberOrNull()?.takeIf { it in MAINTENANCE_RANGE } ?: return null
        return fuelPrices.value.priceOf(input.fuelType) / kmPerLitre + maintenance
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
                // A new key means a new account: learn its plan first, because uploads are Pro-only.
                pro.refreshStatus()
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
                TripSyncRepository.SyncResult.NotPro -> UiMessage(R.string.message_sync_pro_only)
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
        kmPerLitre = input.kmPerLitre.toNumberOrNull()?.takeIf { it in KM_PER_LITRE_RANGE } == null,
        maintenance = input.maintenancePerKm.toNumberOrNull()?.takeIf { it in MAINTENANCE_RANGE } == null,
        minProfitableRate = input.minProfitableRatePerKm.toNumberOrNull()?.takeIf { it in RATE_RANGE } == null,
    )

    /**
     * Validates [input] and, if valid, saves it onto [profile].
     * @return true if the input was valid and a save was started.
     */
    fun save(profile: VehicleProfile, input: VehicleFormInput): Boolean {
        if (validate(input).hasErrors) return false

        // Safe: validate() guarantees every field parses. Saving always
        // switches the profile to fuel-based running cost.
        val updated = profile.copy(
            pickmeCommissionRate = input.pickmeCommissionPercent.toNumberOrNull()!! / 100.0,
            uberCommissionRate = input.uberCommissionPercent.toNumberOrNull()!! / 100.0,
            fuelType = input.fuelType,
            kmPerLitre = input.kmPerLitre.toNumberOrNull()!!,
            maintenancePerKm = input.maintenancePerKm.toNumberOrNull()!!,
            minProfitableRatePerKm = input.minProfitableRatePerKm.toNumberOrNull()!!,
        ).let { it.pricedWith(fuelPrices.value) }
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

        private val KM_PER_LITRE_RANGE = 1.0..200.0
        private val MAINTENANCE_RANGE = 0.0..1_000.0

        /** LKR per litre; wide enough for future CPC revisions, catches typos. */
        private val FUEL_PRICE_RANGE = 50.0..5_000.0

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RideProfitApplication
                SettingsViewModel(
                    app.vehicleRepository,
                    app.appSettings,
                    app.tripSyncRepository,
                    app.fuelPriceSyncRepository,
                    app.rideAlerter,
                    app.proRepository,
                )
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
