package com.rideprofitanalyzer.data

import com.rideprofitanalyzer.domain.model.RideData
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process bus carrying parsed ride requests from producers to consumers.
 *
 * - Producer: `RideReaderService` (accessibility) calls [publish] when a ride
 *   request appears and [clearCurrent] when it leaves the screen.
 * - Consumers: `OverlayService` shows [currentRide] and logs every ride from
 *   [rides].
 *
 * Both services run in the same process, so a process-wide singleton is
 * sufficient; nothing is serialized and no data leaves the app.
 */
object RideEventBus {

    private val _rides = MutableSharedFlow<RideData>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * Every ride request seen, for trip logging. Never emits null.
     *
     * - `replay = 1`: a collector that starts late still receives the latest
     *   ride. Check [RideData.capturedAtMillis] to ignore stale ones.
     * - `DROP_OLDEST`: [publish] never suspends or fails.
     */
    val rides: SharedFlow<RideData> = _rides.asSharedFlow()

    private val _currentRide = MutableStateFlow<RideData?>(null)

    /**
     * The ride request on screen right now, or null once it has gone (the
     * driver accepted, declined, or it timed out). Drives the overlay card.
     */
    val currentRide: StateFlow<RideData?> = _currentRide.asStateFlow()

    /** A ride request is on screen. Non-suspending and thread-safe. */
    fun publish(ride: RideData) {
        _rides.tryEmit(ride)
        _currentRide.value = ride
    }

    /** The ride request left the screen. */
    fun clearCurrent() {
        _currentRide.value = null
    }

    /**
     * Drops everything so new collectors don't see a stale request, e.g. when
     * the reader service is disabled.
     */
    fun clear() {
        _rides.resetReplayCache()
        _currentRide.value = null
    }
}
