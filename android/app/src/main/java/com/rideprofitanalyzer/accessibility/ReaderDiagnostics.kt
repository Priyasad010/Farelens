package com.rideprofitanalyzer.accessibility

import com.rideprofitanalyzer.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One screen the reader captured, plus what the parser found in it. */
data class ReaderSnapshotLog(
    val capturedAtMillis: Long,
    val packageName: String,
    val texts: List<String>,
    /** First fare the parser found, or null. */
    val fare: Double?,
    /** First trip distance the parser found, or null. */
    val distanceKm: Double?,
    /** Pickup distance the parser found, or null. */
    val pickupKm: Double? = null,
    /** Vehicle category label found on the card (e.g. "BIKE"), or null. */
    val vehicleLabel: String? = null,
    /** Trip duration in minutes the parser found ("7 hr 53 min" -> 473), or null. */
    val tripMinutes: Int? = null,
    /** Minutes to the pickup the parser found ("2 min away" -> 2), or null. */
    val pickupMinutes: Int? = null,
)

/**
 * In-app view of what RideReaderService sees, for calibrating the fare and
 * distance parsing on a real phone.
 *
 * Needed because PickMe Driver refuses to run with Developer options on, so
 * USB debugging and Logcat aren't available while testing. The driver opens
 * Settings -> Ride reader test, copies the captured text and sends it.
 *
 * Privacy: debug builds only, memory only (nothing written to disk or sent
 * anywhere), cleared when the app process ends or the driver taps Clear.
 * Captured screens can include passenger names, so the screen reminds the
 * driver to remove them before sharing.
 */
object ReaderDiagnostics {

    /** Off in release builds: nothing is recorded. */
    val enabled: Boolean = BuildConfig.DEBUG

    private const val MAX_RECENT = 15
    private const val MAX_WITH_PRICES = 15

    /** Text that looks like money or a distance: these are the screens worth keeping. */
    private val PRICE_OR_DISTANCE = Regex("""(LKR|Rs\.?|රු)|\d\s*km\b""", RegexOption.IGNORE_CASE)

    private val _recent = MutableStateFlow<List<ReaderSnapshotLog>>(emptyList())

    /** Latest captured screens, newest first. */
    val recent: StateFlow<List<ReaderSnapshotLog>> = _recent.asStateFlow()

    private val _withPrices = MutableStateFlow<List<ReaderSnapshotLog>>(emptyList())

    /**
     * Screens that mention a price or a distance, newest first. Kept separately
     * so a ride request isn't pushed out of [recent] by later map updates.
     */
    val withPrices: StateFlow<List<ReaderSnapshotLog>> = _withPrices.asStateFlow()

    private val _eventCounts = MutableStateFlow<Map<String, Int>>(emptyMap())

    /** Accessibility events received per app package: proves the reader can see each app. */
    val eventCounts: StateFlow<Map<String, Int>> = _eventCounts.asStateFlow()

    fun onEvent(packageName: String) {
        if (!enabled) return
        _eventCounts.update { counts -> counts + (packageName to (counts[packageName] ?: 0) + 1) }
    }

    fun record(entry: ReaderSnapshotLog) {
        if (!enabled) return
        _recent.update { (listOf(entry) + it).take(MAX_RECENT) }
        if (entry.texts.any { PRICE_OR_DISTANCE.containsMatchIn(it) }) {
            _withPrices.update { (listOf(entry) + it).take(MAX_WITH_PRICES) }
        }
    }

    fun clear() {
        _recent.value = emptyList()
        _withPrices.value = emptyList()
        _eventCounts.value = emptyMap()
    }
}
