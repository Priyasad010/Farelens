package com.rideprofitanalyzer.utils

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.rideprofitanalyzer.accessibility.RideReaderService

/** Checks and Settings shortcuts for the special permissions this app needs. */
object PermissionUtils {

    private const val TAG = "PermissionUtils"

    /** "Display over other apps" (SYSTEM_ALERT_WINDOW). */
    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /**
     * True if [RideReaderService] is switched on in Accessibility settings.
     *
     * Reads Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, a ':'-separated
     * list of flattened component names. The system may store the class in
     * short form (".accessibility.RideReaderService"), so entries are parsed
     * back into ComponentNames and compared rather than string-matched.
     */
    fun isRideReaderEnabled(context: Context): Boolean {
        val expected = ComponentName(context, RideReaderService::class.java)
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
    }

    /** Android 13+ requires runtime consent to show the foreground notification. */
    fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun openOverlaySettings(context: Context) = context.startSettings(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri(context)),
    )

    fun openAccessibilitySettings(context: Context) = context.startSettings(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
    )

    /**
     * Opens Settings at [intent], falling back to this app's App info page.
     * Some OEM builds don't implement every Settings action.
     */
    private fun Context.startSettings(intent: Intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No activity for ${intent.action}; opening App info", e)
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(this))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    private fun packageUri(context: Context): Uri = Uri.parse("package:${context.packageName}")
}
