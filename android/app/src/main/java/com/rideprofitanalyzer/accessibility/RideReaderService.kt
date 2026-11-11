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
import kotlinx.coroutines.flow.map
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
                // Exposes view resource IDs (e.g. "com.pickme.driver.byod:id/fare"),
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

        ReaderDiagnostics.onEvent(packageName)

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
            .onEach { if (BuildConfig.DEBUG) recordDiagnostics(it) }
            // null = this screen of the ride app has no ride request on it.
            .map(::parseRideData)
            // Only act when the ride actually changed (or appeared/left),
            // ignoring the capture timestamp.
            .distinctUntilChanged { old, new ->
                when {
                    old == null || new == null -> old == null && new == null
                    else -> old.platform == new.platform &&
                        old.fare == new.fare &&
                        old.distanceKm == new.distanceKm &&
                        old.pickupDistanceKm == new.pickupDistanceKm &&
                        old.vehicleType == new.vehicleType
                }
            }
            .onEach { ride ->
                if (ride != null) {
                    publishToOverlay(ride)
                } else {
                    // Request accepted, declined or expired: the card should stop showing it.
                    RideEventBus.clearCurrent()
                }
            }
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
     * The text rules live in [RideScreenParser], calibrated against a real
     * PickMe Driver request screen. Uber Driver is not calibrated yet.
     *
     * TODO(calibration): Anchor on view resource IDs (FLAG_REPORT_VIEW_IDS)
     *  once known; text rules can break when the apps update their layout.
     */
    private fun parseRideData(snapshot: ScreenSnapshot): RideData? {
        val fare = RideScreenParser.findFare(snapshot.texts) ?: return null
        val distanceKm = RideScreenParser.findTripDistanceKm(snapshot.texts) ?: return null
        val service = RideScreenParser.findVehicleType(snapshot.texts)

        return RideData(
            platform = snapshot.platform,
            sourcePackage = snapshot.packageName,
            fare = fare,
            distanceKm = distanceKm,
            pickupDistanceKm = RideScreenParser.findPickupDistanceKm(snapshot.texts),
            vehicleType = service?.vehicleType,
            serviceLabel = service?.label,
            capturedAtMillis = System.currentTimeMillis(),
            tripMinutes = RideScreenParser.findTripMinutes(snapshot.texts),
            pickupMinutes = RideScreenParser.findPickupMinutes(snapshot.texts),
        )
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
     * Debug-only: logs the screen to Logcat and keeps it in [ReaderDiagnostics]
     * for the in-app "Ride reader test" screen, with what each parser found
     * on its own. Screen text can include passenger names and addresses, so
     * this never runs in release builds.
     */
    private fun recordDiagnostics(snapshot: ScreenSnapshot) {
        Log.d(TAG, "[${snapshot.packageName}] ${snapshot.texts.joinToString(" | ")}")
        ReaderDiagnostics.record(
            ReaderSnapshotLog(
                capturedAtMillis = System.currentTimeMillis(),
                packageName = snapshot.packageName,
                texts = snapshot.texts,
                fare = RideScreenParser.findFare(snapshot.texts),
                distanceKm = RideScreenParser.findTripDistanceKm(snapshot.texts),
                pickupKm = RideScreenParser.findPickupDistanceKm(snapshot.texts),
                vehicleLabel = RideScreenParser.findVehicleType(snapshot.texts)?.label,
                tripMinutes = RideScreenParser.findTripMinutes(snapshot.texts),
                pickupMinutes = RideScreenParser.findPickupMinutes(snapshot.texts),
            ),
        )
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
