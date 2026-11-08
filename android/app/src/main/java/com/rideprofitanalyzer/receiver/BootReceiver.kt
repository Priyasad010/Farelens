package com.rideprofitanalyzer.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.rideprofitanalyzer.app
import com.rideprofitanalyzer.overlay.OverlayService
import com.rideprofitanalyzer.utils.PermissionUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Restores the overlay after a reboot or app update if the user had it on.
 *
 * The accessibility service needs no help: the system rebinds enabled
 * accessibility services automatically.
 *
 * Reading DataStore is async, so this uses goAsync() to keep the receiver
 * alive (about 10 s budget) until the read finishes.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return

        val pendingResult = goAsync()
        val app = context.app

        app.applicationScope.launch {
            try {
                val wasEnabled = withTimeout(READ_TIMEOUT_MS) {
                    app.overlayStateStore.overlayEnabled.first()
                }
                when {
                    !wasEnabled -> Unit
                    // Permission can be revoked while the phone is off or during an update.
                    !PermissionUtils.canDrawOverlays(app) ->
                        Log.w(TAG, "Overlay was enabled but permission is gone; not restarting")
                    else -> {
                        Log.i(TAG, "Restoring overlay after ${intent.action}")
                        OverlayService.start(app)
                    }
                }
            } catch (e: CancellationException) {
                // Includes TimeoutCancellationException from withTimeout.
                Log.w(TAG, "Timed out reading overlay state", e)
            } catch (e: IllegalStateException) {
                // ForegroundServiceStartNotAllowedException (API 31+) extends this.
                Log.e(TAG, "Not allowed to start overlay from ${intent.action}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
        const val READ_TIMEOUT_MS = 5_000L

        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
