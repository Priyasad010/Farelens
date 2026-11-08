package com.rideprofitanalyzer.ui.main

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.app
import com.rideprofitanalyzer.overlay.OverlayService
import com.rideprofitanalyzer.utils.PermissionUtils

/**
 * Home: permission status, active vehicle, and the overlay Start/Stop toggle.
 *
 * Both special permissions are granted in system Settings, not via a runtime
 * dialog, so their state is re-read every time the screen resumes (i.e. when
 * the user comes back from Settings).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpenSettings: () -> Unit) {
    val context = LocalContext.current

    var canDrawOverlays by remember { mutableStateOf(PermissionUtils.canDrawOverlays(context)) }
    var readerEnabled by remember { mutableStateOf(PermissionUtils.isRideReaderEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canDrawOverlays = PermissionUtils.canDrawOverlays(context)
        readerEnabled = PermissionUtils.isRideReaderEnabled(context)
    }

    val overlayRunning by OverlayService.isRunning.collectAsStateWithLifecycle()
    val activeProfile by context.app.vehicleRepository.activeProfile.collectAsStateWithLifecycle()

    // Android 13+: ask for notification permission on first Start. The overlay
    // works either way; without it the foreground notification is just hidden.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { OverlayService.start(context) }

    val startOverlay = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionUtils.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            OverlayService.start(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PermissionCard(
                title = stringResource(R.string.home_overlay_permission_title),
                description = stringResource(R.string.home_overlay_permission_desc),
                granted = canDrawOverlays,
                actionLabel = stringResource(R.string.action_grant),
                onAction = { PermissionUtils.openOverlaySettings(context) },
            )

            PermissionCard(
                title = stringResource(R.string.home_reader_title),
                description = stringResource(R.string.accessibility_service_description),
                granted = readerEnabled,
                actionLabel = stringResource(R.string.action_open_settings),
                onAction = { PermissionUtils.openAccessibilitySettings(context) },
                hint = stringResource(R.string.home_reader_restricted_hint),
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_active_vehicle_title),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = activeProfile?.displayName
                                ?: stringResource(R.string.home_no_active_vehicle),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    OutlinedButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.action_change))
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = { if (overlayRunning) OverlayService.stop(context) else startOverlay() },
                // Stop is always allowed; Start needs the overlay permission.
                enabled = overlayRunning || canDrawOverlays,
                colors = if (overlayRunning) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text(
                    stringResource(
                        if (overlayRunning) R.string.home_stop_overlay else R.string.home_start_overlay,
                    ),
                )
            }

            if (canDrawOverlays && !readerEnabled) {
                Text(
                    text = stringResource(R.string.home_reader_disabled_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    hint: String? = null,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null, // status is also given as text below
                    tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(if (granted) R.string.status_enabled else R.string.status_not_enabled),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(description, style = MaterialTheme.typography.bodyMedium)
            if (!granted) {
                if (hint != null) {
                    Text(hint, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}
