package com.rideprofitanalyzer.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.app
import com.rideprofitanalyzer.data.RideEventBus
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.domain.BigRide
import com.rideprofitanalyzer.domain.BigRideRule
import com.rideprofitanalyzer.domain.FareCalculator
import com.rideprofitanalyzer.domain.RideAlertPolicy
import com.rideprofitanalyzer.domain.model.RideData
import com.rideprofitanalyzer.ui.main.MainActivity
import com.rideprofitanalyzer.utils.Constants
import com.rideprofitanalyzer.work.FuelPriceRefreshWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Foreground service that draws the floating profit/km card over PickMe / Uber.
 *
 * ## Data flow
 * [RideEventBus.rides] (from RideReaderService) is combined with the active
 * [VehicleProfile] from Room. Each combination is run through
 * [FareCalculator] and rendered by [RideOverlayView]. Changing the active
 * vehicle re-renders the current ride immediately.
 *
 * ## Lifecycle
 * Extends [LifecycleService], so [lifecycleScope] is cancelled automatically
 * in onDestroy and no collection outlives the service.
 *
 * ## Starting
 * Use [OverlayService.start]. The overlay needs SYSTEM_ALERT_WINDOW
 * ("Display over other apps"). Holding it also exempts us from Android 12+
 * background foreground-service start limits, so BootReceiver can start us.
 */
class OverlayService : LifecycleService() {

    private val windowManager by lazy { getSystemService(WindowManager::class.java) }

    private var overlayView: RideOverlayView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var collectJob: Job? = null
    private var tripLogJob: Job? = null

    // ---------------------------------------------------------------------
    // Service lifecycle
    // ---------------------------------------------------------------------

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        if (intent?.action == Constants.Actions.STOP_OVERLAY) {
            // Explicit user stop (Home toggle or notification): don't restore on boot.
            persistOverlayEnabled(false)
            shutdown()
            return START_NOT_STICKY
        }

        // Must run first: after startForegroundService() the system gives us a
        // few seconds to call startForeground(), even if we then stop.
        if (!startInForeground()) {
            shutdown()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "SYSTEM_ALERT_WINDOW not granted; stopping overlay")
            shutdown()
            return START_NOT_STICKY
        }

        // onStartCommand runs again on every start() call; only add the view once.
        if (overlayView == null && !showOverlay()) {
            shutdown()
            return START_NOT_STICKY
        }

        startCollecting()
        _isRunning.value = true
        persistOverlayEnabled(true)

        // Restarted after being killed for memory; a null intent means "start".
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        removeOverlay()
        app.rideAlerter.release()
        super.onDestroy()
    }

    /**
     * Records the user's choice for BootReceiver. Uses the application scope
     * because lifecycleScope is cancelled in onDestroy, which can run before
     * the write completes when we're stopping.
     */
    private fun persistOverlayEnabled(enabled: Boolean) {
        app.applicationScope.launch { app.appSettings.setOverlayEnabled(enabled) }
    }

    private fun shutdown() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ---------------------------------------------------------------------
    // Foreground notification
    // ---------------------------------------------------------------------

    /** @return false if Android refused the foreground start. */
    private fun startInForeground(): Boolean {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0 // Types before API 34 come from the manifest.
        }
        return try {
            ServiceCompat.startForeground(
                this,
                Constants.Notifications.OVERLAY_NOTIFICATION_ID,
                buildNotification(),
                type,
            )
            true
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+) extends this.
            Log.e(TAG, "Foreground start not allowed", e)
            false
        }
    }

    private fun buildNotification(): Notification {
        ensureNotificationChannel()

        val openAppIntent = PendingIntent.getActivity(
            this,
            REQUEST_OPEN_APP,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            REQUEST_STOP,
            Intent(this, OverlayService::class.java).setAction(Constants.Actions.STOP_OVERLAY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, Constants.Notifications.OVERLAY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ride_profit)
            .setColor(ContextCompat.getColor(this, R.color.brand_violet))
            .setContentTitle(getString(R.string.notification_overlay_title))
            .setContentText(getString(R.string.notification_overlay_text))
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** Idempotent: creating an existing channel is a no-op. */
    private fun ensureNotificationChannel() {
        val channel = NotificationChannelCompat.Builder(
            Constants.Notifications.OVERLAY_CHANNEL_ID,
            NotificationManagerCompat.IMPORTANCE_LOW, // silent, no heads-up
        )
            .setName(getString(R.string.notification_channel_name))
            .setDescription(getString(R.string.notification_channel_description))
            .setShowBadge(false)
            .build()
        NotificationManagerCompat.from(this).createNotificationChannel(channel)
    }

    // ---------------------------------------------------------------------
    // Overlay window
    // ---------------------------------------------------------------------

    /** Adds the overlay to the window. @return false if the window couldn't be added. */
    @SuppressLint("ClickableViewAccessibility") // DragTouchListener calls performClick().
    private fun showOverlay(): Boolean {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // NOT_FOCUSABLE: touches outside the card, plus keyboard and back
            // presses, go to the ride app underneath.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(INITIAL_X_DP)
            y = dp(INITIAL_Y_DP)
        }

        val view = RideOverlayView(this).apply {
            setOnClickListener {
                toggle()
                // Size changed: keep the new size fully on screen.
                post { clampToScreen(this) }
            }
            setOnTouchListener(DragTouchListener())
        }

        return try {
            windowManager.addView(view, params)
            overlayView = view
            overlayParams = params
            true
        } catch (e: RuntimeException) {
            // BadTokenException / SecurityException if permission was revoked
            // between the check and addView.
            Log.e(TAG, "Failed to add overlay window", e)
            false
        }
    }

    private fun removeOverlay() {
        val view = overlayView ?: return
        try {
            windowManager.removeViewImmediate(view)
        } catch (e: IllegalArgumentException) {
            // Already detached (e.g. system removed it after permission revoked).
        }
        overlayView = null
        overlayParams = null
    }

    /** Moves the overlay so it is fully on screen, e.g. after expand or rotation. */
    private fun clampToScreen(view: View) {
        val params = overlayParams ?: return
        val metrics = resources.displayMetrics
        params.x = params.x.coerceIn(0, (metrics.widthPixels - view.width).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (metrics.heightPixels - view.height).coerceAtLeast(0))
        if (view.isAttachedToWindow) windowManager.updateViewLayout(view, params)
    }

    /**
     * Moves the overlay with the finger. A gesture that stays within the
     * system touch slop counts as a tap and is forwarded to performClick(),
     * which runs the expand/collapse toggle.
     */
    private inner class DragTouchListener : View.OnTouchListener {
        private val touchSlop = ViewConfiguration.get(this@OverlayService).scaledTouchSlop
        private var startParamX = 0
        private var startParamY = 0
        private var downRawX = 0f
        private var downRawY = 0f
        private var isDragging = false

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val params = overlayParams ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startParamX = params.x
                    startParamY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    isDragging = false
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && hypot(dx, dy) > touchSlop) isDragging = true
                    if (isDragging) {
                        params.x = startParamX + dx.roundToInt()
                        params.y = startParamY + dy.roundToInt()
                        clampToScreen(view)
                    }
                }

                MotionEvent.ACTION_UP -> if (!isDragging) view.performClick()

                MotionEvent.ACTION_CANCEL -> isDragging = false
            }
            return true
        }
    }

    // ---------------------------------------------------------------------
    // Data
    // ---------------------------------------------------------------------

    @OptIn(ExperimentalCoroutinesApi::class) // transformLatest
    private fun startCollecting() {
        if (collectJob?.isActive == true) return

        // RideEventBus replays its last ride, so drop it if it is old: a ride
        // request on screen only lasts ~15–30 s.
        val freshRides: Flow<RideData> = RideEventBus.rides.filter {
            System.currentTimeMillis() - it.capturedAtMillis <= MAX_RIDE_AGE_MS
        }

        // The ride currently on screen. When it goes away (accepted, declined,
        // expired) the card returns to "Waiting" after a short grace period,
        // so a single in-between screen doesn't make it flicker. A ride is
        // also never shown longer than MAX_RIDE_DISPLAY_MS, in case the
        // driver left the ride app while the request was up.
        val ridesForDisplay: Flow<RideData?> = RideEventBus.currentRide.transformLatest { ride ->
            if (ride == null) {
                delay(RIDE_CLEAR_GRACE_MS)
                emit(null)
                return@transformLatest
            }
            val remainingMs = MAX_RIDE_DISPLAY_MS - (System.currentTimeMillis() - ride.capturedAtMillis)
            if (remainingMs <= 0) {
                emit(null)
                return@transformLatest
            }
            emit(ride)
            delay(remainingMs)
            emit(null)
        }.onStart { emit(null) }

        collectJob = lifecycleScope.launch {
            combine(
                ridesForDisplay,
                app.appSettings.autoDetectVehicle,
                app.proRepository.isPro,
                app.appSettings.bigRideRule,
            ) { ride, autoDetect, isPro, bigRule ->
                CardInputs(ride, autoDetect && isPro, isPro, if (isPro) bigRule else BigRideRule())
            }
                // Price each ride with the profile for its vehicle category
                // ("BIKE" -> Bike) when auto-detect is on (a Pro feature), else
                // the active one. Live: editing that profile in Settings
                // re-prices the card, and Pro starting or ending re-renders it.
                .flatMapLatest { (ride, autoDetect, isPro, bigRule) ->
                    val vehicleType = if (autoDetect) ride?.vehicleType else null
                    app.vehicleRepository.observeProfileForRide(vehicleType)
                        .map { profile -> toUiState(ride, profile, showExactProfit = isPro, bigRule = bigRule) }
                }
                .distinctUntilChanged()
                .catch { e ->
                    Log.e(TAG, "Overlay data pipeline failed", e)
                    emit(OverlayUiState.Waiting)
                }
                // lifecycleScope runs on the main thread, so view updates are safe.
                .collect { state -> overlayView?.render(state) }
        }

        // Trip logging is driven by rides, not by renders: switching vehicle
        // re-renders the same ride but must not log it twice.
        tripLogJob = lifecycleScope.launch {
            freshRides.collect { ride -> recordAndSync(ride) }
        }

        // Retry anything that failed to upload last time.
        lifecycleScope.launch { syncPendingTrips() }

        // Going live: make sure today's Ceypetco fuel prices are in use.
        FuelPriceRefreshWorker.refreshNow(this)
    }

    /**
     * Buzzes / speaks the rating of a new [ride], logs it locally, then tries
     * to upload pending trips. Any failure is logged and swallowed: the
     * overlay must keep working without the backend.
     */
    private suspend fun recordAndSync(ride: RideData) {
        try {
            if (ride.distanceKm <= 0.0) return
            // Same profile choice as the card. Without one there is no profit
            // to log (the card says so too).
            val isPro = app.proRepository.isProNow()
            val autoDetect = app.appSettings.autoDetectVehicle.first() && isPro
            val profile = app.vehicleRepository.getProfileForRide(if (autoDetect) ride.vehicleType else null) ?: return
            alert(ride, profile, isPro)
            val isNew = app.tripSyncRepository.record(ride, profile)
            if (isNew) syncPendingTrips()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to log trip", e)
        }
    }

    /** Eyes-free rating of [ride], priced exactly as the card prices it. */
    private suspend fun alert(ride: RideData, profile: VehicleProfile, isPro: Boolean) {
        // Free: a single short buzz, no voice. Pro: the full rhythms and the spoken rating.
        val settings = RideAlertPolicy.effectiveSettings(app.appSettings.rideAlertSettings.first(), isPro)
        val bigRule = if (isPro) app.appSettings.bigRideRule.first() else BigRideRule()
        val profit = FareCalculator.calculateRideProfit(
            fareTotal = ride.fare,
            tripKm = ride.distanceKm,
            pickupKm = ride.pickupDistanceKm ?: 0.0,
            profile = profile,
            platform = ride.platform,
        )
        val big = BigRide.matches(bigRule, profit.tripKm, ride.fare, profit.profitPerKmDriven)
        if (!settings.anyEnabled && !big) return
        // lifecycleScope runs on the main thread, as RideAlerter requires.
        app.rideAlerter.alert(ride, profit, settings, simpleVibration = !isPro, bigRide = big)
    }

    private suspend fun syncPendingTrips() {
        val result = app.tripSyncRepository.syncPending()
        Log.d(TAG, "Trip sync: $result")
    }

    /** Everything the card depends on, so a change in any of them re-renders it. */
    private data class CardInputs(
        val ride: RideData?,
        val autoDetect: Boolean,
        val isPro: Boolean,
        val bigRule: BigRideRule,
    )

    private fun toUiState(
        ride: RideData?,
        profile: VehicleProfile?,
        showExactProfit: Boolean,
        bigRule: BigRideRule,
    ): OverlayUiState {
        if (profile == null) return OverlayUiState.NoActiveProfile
        // RideReaderService already rejects distances < 0.1 km; this also
        // protects FareCalculator's require() from a bad value.
        if (ride == null || ride.distanceKm <= 0.0) return OverlayUiState.Waiting

        val result = FareCalculator.calculateRideProfit(
            fareTotal = ride.fare,
            tripKm = ride.distanceKm,
            pickupKm = ride.pickupDistanceKm ?: 0.0,
            profile = profile,
            platform = ride.platform,
        )
        return OverlayUiState.Ride(
            platform = ride.platform,
            vehicleName = profile.displayName,
            tripKm = result.tripKm,
            pickupKm = ride.pickupDistanceKm,
            profitPerKmDriven = result.profitPerKmDriven,
            profitLkr = result.profit,
            level = result.level,
            showExactProfit = showExactProfit,
            profitPerHour = FareCalculator.calculateProfitPerHour(result.profit, ride.tripMinutes, ride.pickupMinutes),
            bigRide = BigRide.matches(bigRule, result.tripKm, ride.fare, result.profitPerKmDriven),
        )
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val TAG = "OverlayService"

        private const val REQUEST_OPEN_APP = 0
        private const val REQUEST_STOP = 1

        private const val INITIAL_X_DP = 16f
        private const val INITIAL_Y_DP = 160f

        /** Replayed rides older than this are ignored when the overlay starts. */
        private const val MAX_RIDE_AGE_MS = 60_000L

        /** How long the card keeps a ride after it left the screen. */
        private const val RIDE_CLEAR_GRACE_MS = 1_500L

        /** Longest a ride stays on the card (a request lasts ~15–30 s). */
        private const val MAX_RIDE_DISPLAY_MS = 60_000L

        private val _isRunning = MutableStateFlow(false)

        /** True while the overlay window is showing. Drives the Home toggle. */
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        /** True if the user has granted "Display over other apps". */
        fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

        /**
         * Starts the overlay. Callers should check [canDrawOverlays] first and
         * send the user to Settings.ACTION_MANAGE_OVERLAY_PERMISSION if false;
         * otherwise the service starts and immediately stops itself.
         */
        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
                .setAction(Constants.Actions.START_OVERLAY)
            ContextCompat.startForegroundService(context, intent)
        }

        /**
         * Stops the overlay and records that the user turned it off. Routed
         * through onStartCommand (not stopService) so the "off" state is
         * persisted the same way as the notification's Stop action.
         */
        fun stop(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
                .setAction(Constants.Actions.STOP_OVERLAY)
            try {
                context.startService(intent)
            } catch (e: IllegalStateException) {
                // Background start not allowed (caller not in foreground):
                // stop directly; the persisted state stays as it was.
                context.stopService(Intent(context, OverlayService::class.java))
            }
        }
    }
}
