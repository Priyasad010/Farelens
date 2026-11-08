package com.rideprofitanalyzer.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.rideprofitanalyzer.BuildConfig
import com.rideprofitanalyzer.data.RideEventBus
import com.rideprofitanalyzer.domain.model.RideData
import com.rideprofitanalyzer.domain.model.RidePlatform
import com.rideprofitanalyzer.utils.Constants
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach

/**
 * Reads ride requests (fare + distance) from PickMe and Uber screens and
 * publishes them to the overlay via [RideEventBus].
 *
 * ## Threading model
 * Accessibility callbacks arrive on the **main thread**, and the
 * [AccessibilityEvent] passed to [onAccessibilityEvent] is recycled by the
 * framework as soon as the callback returns. Therefore:
 *
 * 1. **Main thread (synchronous, cheap):** filter the event, then copy the
 *    visible text of the ride app's window(s) into an immutable
 *    [ScreenSnapshot]. No node or event references escape this step.
 * 2. **[serviceScope] on Dispatchers.Default (async):** snapshots flow through
 *    a debounced pipeline -> [parseRideData] -> de-duplication -> [RideEventBus].
 *
 * Ride apps fire dozens of `TYPE_WINDOW_CONTENT_CHANGED` events per second
 * while animating, so the pipeline debounces and drops stale snapshots rather
 * than parsing every one.
 *
 * ## Lifecycle
 * [serviceScope] is created with the service and cancelled in [onDestroy],
 * so no work outlives the service (no GlobalScope).
 */
class RideReaderService : AccessibilityService() {

    /**
     * Scope bound to this service's lifetime. SupervisorJob keeps one failed
     * parse from cancelling the whole pipeline; the handler logs instead of
     * crashing the accessibility service (which would disable it until the
     * user re-enables it in Settings).
     */
    private val serviceScope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Default +
            CoroutineExceptionHandler { _, throwable ->
                Log.e(TAG, "Unhandled error in ride-reading pipeline", throwable)
            },
    )

    /**
     * Hand-off point from the main thread to the pipeline. Capacity 1 with
     * DROP_OLDEST means [MutableSharedFlow.tryEmit] never blocks or fails, and
     * only the newest screen state is kept when the pipeline is busy.
     */
    private val snapshots = MutableSharedFlow<ScreenSnapshot>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private var pipelineJob: Job? = null

    // ---------------------------------------------------------------------
    // Service lifecycle
    // ---------------------------------------------------------------------

    override fun onServiceConnected() {
        super.onServiceConnected()
        configureServiceInfo()
        startPipeline()
        Log.i(TAG, "RideReaderService connected; monitoring $MONITORED_PACKAGES")
    }

    override fun onInterrupt() {
        // Called when the system wants feedback interrupted. We give no
        // spoken/haptic feedback, so there is nothing to stop.
        Log.d(TAG, "onInterrupt")
    }

    override fun onDestroy() {
        serviceScope.cancel()
        // Without the reader running, the last ride can't be trusted as current.
        RideEventBus.clear()
        super.onDestroy()
    }

    /**
     * Applies the service configuration at runtime. This mirrors
     * `res/xml/accessibility_service_config.xml`, but setting it here is the
     * source of truth and lets later phases change it without a reinstall
     * (e.g. narrowing [AccessibilityServiceInfo.packageNames] to the apps the
     * driver actually uses).
     */
    private fun configureServiceInfo() {
        val info = serviceInfo ?: AccessibilityServiceInfo()
        info.apply {
            eventTypes = HANDLED_EVENT_TYPES
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = flags or
                // Lets us read every on-screen window via getWindows(), not only
                // the focused one. Ride requests often arrive as a popup or
                // bottom sheet that is a separate window from the map.
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                // Exposes view resource IDs (e.g. "com.pickme.driver:id/fare"),
                // which are more stable parse anchors than visible text.
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                // Include views marked not important for accessibility; fare
                // labels are often plain TextViews flagged that way.
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            packageNames = MONITORED_PACKAGES.toTypedArray()
            notificationTimeout = EVENT_NOTIFICATION_TIMEOUT_MS
        }
        serviceInfo = info
    }

    // ---------------------------------------------------------------------
    // Event intake (main thread)
    // ---------------------------------------------------------------------

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        // packageNames in serviceInfo already filters at the system level, but
        // some OEM builds ignore it, so filter again defensively.
        val packageName = event.packageName?.toString() ?: return
        if (packageName !in MONITORED_PACKAGES) return
        if ((event.eventType and HANDLED_EVENT_TYPES) == 0) return

        val platform = RidePlatform.fromPackageName(packageName) ?: return

        // Must happen synchronously: the node tree may change and the event is
        // recycled once this method returns.
        val texts = captureScreenText(packageName)
        if (texts.isEmpty()) return

        snapshots.tryEmit(ScreenSnapshot(platform, packageName, texts))
    }

    // ---------------------------------------------------------------------
    // Node-tree capture (main thread)
    // ---------------------------------------------------------------------

    /**
     * Returns the visible text of every window belonging to [packageName],
     * in on-screen (depth-first, document) order.
     *
     * Window selection:
     * - Primary: [getWindows] (enabled by FLAG_RETRIEVE_INTERACTIVE_WINDOWS),
     *   keeping only roots owned by the ride app. This catches ride-request
     *   popups that are not the active window.
     * - Fallback: [getRootInActiveWindow], used if the window list is empty
     *   (it can be briefly during window transitions).
     *
     * Any exception from a stale node (the app redrew mid-read) is swallowed;
     * the next content-changed event will give us a fresh tree.
     */
    private fun captureScreenText(packageName: String): List<String> {
        val texts = ArrayList<String>()
        try {
            val roots = findRootsFor(packageName)
            for (root in roots) {
                try {
                    collectTexts(root, texts)
                } finally {
                    root.recycleCompat()
                }
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to read node tree for $packageName", e)
        }
        return texts
    }

    private fun findRootsFor(packageName: String): List<AccessibilityNodeInfo> {
        val roots = ArrayList<AccessibilityNodeInfo>()
        for (window in windows) {
            try {
                val root = window.root ?: continue
                if (root.packageName?.toString() == packageName) {
                    roots += root
                } else {
                    root.recycleCompat()
                }
            } finally {
                window.recycleCompat()
            }
        }
        if (roots.isNotEmpty()) return roots

        val activeRoot = rootInActiveWindow ?: return emptyList()
        return if (activeRoot.packageName?.toString() == packageName) {
            listOf(activeRoot)
        } else {
            activeRoot.recycleCompat()
            emptyList()
        }
    }

    /**
     * Iterative depth-first walk of the node tree starting at [root],
     * appending each node's non-blank `text` and `contentDescription` to [out].
     *
     * Why iterative: recursion on deep Compose/RecyclerView trees risks a
     * StackOverflowError on the main thread.
     *
     * Why both text and contentDescription: some apps render the fare as an
     * image or custom-drawn view and expose the value only through
     * contentDescription.
     *
     * Bounded by [MAX_NODES] and [MAX_DEPTH] so a pathological tree (e.g. a
     * long scrolling trip history) cannot stall the main thread.
     *
     * Every child obtained via [AccessibilityNodeInfo.getChild] is a new
     * instance owned by us and is recycled in `finally`. [root] is recycled by
     * the caller.
     */
    private fun collectTexts(root: AccessibilityNodeInfo, out: MutableList<String>) {
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0

        while (stack.isNotEmpty()) {
            val (node, depth) = stack.removeLast()
            try {
                // Past the cap we keep popping only to recycle what's queued.
                if (visited++ >= MAX_NODES) continue

                node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(out::add)
                node.contentDescription?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() }?.let(out::add)

                if (depth < MAX_DEPTH) {
                    // Push children in reverse so they pop in on-screen order.
                    for (i in node.childCount - 1 downTo 0) {
                        node.getChild(i)?.let { stack.addLast(it to depth + 1) }
                    }
                }
            } finally {
                if (node !== root) node.recycleCompat()
            }
        }
    }

    // ---------------------------------------------------------------------
    // Parsing pipeline (Dispatchers.Default)
    // ---------------------------------------------------------------------

    @OptIn(FlowPreview::class)
    private fun startPipeline() {
        // onServiceConnected can be called again if the system rebinds.
        pipelineJob?.cancel()
        pipelineJob = snapshots
            // Wait for the screen to settle before parsing.
            .debounce(SNAPSHOT_DEBOUNCE_MS)
            // Skip screens identical to the last one (common during map redraws).
            .distinctUntilChanged()
            .onEach { if (BuildConfig.DEBUG) logSnapshot(it) }
            .mapNotNull(::parseRideData)
            // Only publish when the ride actually changed, ignoring timestamp.
            .distinctUntilChanged { old, new ->
                old.platform == new.platform &&
                    old.fare == new.fare &&
                    old.distanceKm == new.distanceKm
            }
            .onEach(::publishToOverlay)
            .launchIn(serviceScope)
    }

    /**
     * Extracts fare (LKR) and trip distance (km) from a captured screen.
     * Returns null when the screen is not a ride request, or values are
     * missing or implausible.
     *
     * Takes a [ScreenSnapshot] rather than the raw [AccessibilityEvent]
     * because the event is recycled before this runs on the background
     * dispatcher (see class docs).
     *
     * TODO(phase2-calibration): Capture real ride-request screens from both
     *  apps (debug builds log every snapshot under tag "RideReader") and
     *  verify [FARE_REGEX] / [DISTANCE_REGEX] against them. Expected formats:
     *  - PickMe: "LKR 1,250.00", "Rs. 1250", possibly Sinhala "රු. 1250"
     *  - Uber:   "LKR 1,250", "Rs1,250", ranges like "LKR 1,200-1,400"
     *
     * TODO(phase2-calibration): Disambiguate pickup distance vs trip distance.
     *  Both apps show a "x km away" pickup distance next to the trip distance.
     *  Current heuristic: ignore any km value whose text contains "away".
     *  Preferred: anchor on view resource IDs (FLAG_REPORT_VIEW_IDS) once
     *  they're known, since text heuristics break when the apps update.
     *
     * TODO(phase2-calibration): Fare ranges ("LKR 1,200-1,400") currently
     *  parse as the lower bound. Decide: low, high, or midpoint.
     *
     * TODO(phase2-calibration): Handle metre distances ("850 m") for short
     *  trips, and Uber's per-trip surge text, if they appear on screen.
     */
    private fun parseRideData(snapshot: ScreenSnapshot): RideData? {
        val fare = snapshot.texts.firstNotNullOfOrNull(::parseFare) ?: return null

        val distanceKm = snapshot.texts
            .asSequence()
            .filterNot { it.contains("away", ignoreCase = true) }
            .firstNotNullOfOrNull(::parseDistanceKm)
            ?: return null

        return RideData(
            platform = snapshot.platform,
            sourcePackage = snapshot.packageName,
            fare = fare,
            distanceKm = distanceKm,
            capturedAtMillis = System.currentTimeMillis(),
        )
    }

    /** Parses the first currency amount in [text], within plausible bounds. */
    private fun parseFare(text: String): Double? {
        val match = FARE_REGEX.find(text) ?: return null
        val value = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        return value.takeIf { it in MIN_FARE_LKR..MAX_FARE_LKR }
    }

    /** Parses the first "<number> km" value in [text], within plausible bounds. */
    private fun parseDistanceKm(text: String): Double? {
        val match = DISTANCE_REGEX.find(text) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        return value.takeIf { it in MIN_DISTANCE_KM..MAX_DISTANCE_KM }
    }

    // ---------------------------------------------------------------------
    // Output
    // ---------------------------------------------------------------------

    /**
     * Emits [ride] on [RideEventBus] for the overlay to collect. The bus is
     * in-process, non-suspending, and thread-safe, so calling it from
     * Dispatchers.Default is fine.
     */
    private fun publishToOverlay(ride: RideData) {
        RideEventBus.publish(ride)
        Log.d(TAG, "Published ${ride.platform}: LKR ${ride.fare} / ${ride.distanceKm} km")
    }

    /**
     * Debug-only dump used to calibrate the regexes. Screen text can include
     * passenger names and addresses, so this never runs in release builds.
     */
    private fun logSnapshot(snapshot: ScreenSnapshot) {
        Log.d(TAG, "[${snapshot.packageName}] ${snapshot.texts.joinToString(" | ")}")
    }

    // ---------------------------------------------------------------------
    // Types & constants
    // ---------------------------------------------------------------------

    /**
     * Immutable copy of a ride app's on-screen text. Data-class equality lets
     * the pipeline drop unchanged screens with distinctUntilChanged().
     */
    private data class ScreenSnapshot(
        val platform: RidePlatform,
        val packageName: String,
        val texts: List<String>,
    )

    private companion object {
        const val TAG = "RideReader"

        val MONITORED_PACKAGES: Set<String> = Constants.Packages.SUPPORTED

        const val HANDLED_EVENT_TYPES =
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED

        /** System-level throttle between events of the same type. */
        const val EVENT_NOTIFICATION_TIMEOUT_MS = 100L

        /** Quiet period before a snapshot is parsed. */
        const val SNAPSHOT_DEBOUNCE_MS = 150L

        /** Tree-walk safety limits (see collectTexts). */
        const val MAX_NODES = 500
        const val MAX_DEPTH = 40

        /** Sanity bounds; values outside are treated as misreads. */
        const val MIN_FARE_LKR = 50.0
        const val MAX_FARE_LKR = 100_000.0
        const val MIN_DISTANCE_KM = 0.1
        const val MAX_DISTANCE_KM = 300.0

        /**
         * Currency prefix (LKR, Rs, Rs., Sinhala රු) followed by an amount with
         * optional thousands separators and up to 2 decimals. Group 1 = amount.
         * Matches: "LKR 1,250.00", "Rs.1250", "Rs 1,250", "රු. 850".
         * TODO(phase2-calibration): verify against real screens.
         */
        val FARE_REGEX = Regex(
            """(?:LKR|Rs\.?|රු\.?)\s*(\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE,
        )

        /**
         * A decimal number followed by "km". Group 1 = number.
         * Matches: "12.4 km", "3km", "8.0 KM".
         * TODO(phase2-calibration): verify against real screens.
         */
        val DISTANCE_REGEX = Regex(
            """(\d+(?:\.\d+)?)\s*km\b""",
            RegexOption.IGNORE_CASE,
        )
    }
}

// Before API 33, nodes and windows obtained from the framework come from a
// shared pool and must be recycled. From API 33, recycle() is a no-op and
// deprecated. Our minSdk is 26, so we still have to call it there.

@Suppress("DEPRECATION")
private fun AccessibilityNodeInfo.recycleCompat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recycle()
}

@Suppress("DEPRECATION")
private fun AccessibilityWindowInfo.recycleCompat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recycle()
}
