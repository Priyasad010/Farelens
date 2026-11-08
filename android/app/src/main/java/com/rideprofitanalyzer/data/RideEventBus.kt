package com.rideprofitanalyzer.data

import com.rideprofitanalyzer.domain.model.RideData
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * In-process bus carrying parsed ride requests from producers to consumers.
 *
 * - Producer: `RideReaderService` (accessibility) calls [publish].
 * - Consumer: `OverlayService` (Phase 4) collects [rides].
 *
 * Both services run in the same process, so a process-wide singleton is
 * sufficient; nothing is serialized and no data leaves the app.
 *
 * ## Semantics
 * - `replay = 1`: a collector that starts late (e.g. the overlay starting
 *   after a ride request is already on screen) immediately receives the
 *   latest ride. Consumers should check [RideData.capturedAtMillis] if they
 *   need to ignore stale rides.
 * - `DROP_OLDEST`: [publish] never suspends or fails. If a collector is slow,
 *   it skips intermediate rides and sees the newest one, which is the right
 *   behaviour for a live display.
 */
object RideEventBus {

    private val _rides = MutableSharedFlow<RideData>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Hot stream of parsed rides. Never completes. */
    val rides: SharedFlow<RideData> = _rides.asSharedFlow()

    /**
     * Publishes [ride] to all current collectors and stores it as the replay
     * value. Non-suspending and thread-safe; always succeeds because the
     * buffer drops the oldest value on overflow.
     */
    fun publish(ride: RideData) {
        _rides.tryEmit(ride)
    }

    /**
     * Drops the replayed ride so new collectors don't see a stale request,
     * e.g. when the reader service is disabled.
     */
    fun clear() {
        _rides.resetReplayCache()
    }
}
