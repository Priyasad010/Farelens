package com.rideprofitanalyzer.ui.main

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.TripSummary
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.domain.CommissionPercents
import com.rideprofitanalyzer.domain.GoalProgress
import com.rideprofitanalyzer.domain.ProStatus
import com.rideprofitanalyzer.domain.model.RidePlatform
import com.rideprofitanalyzer.overlay.OverlayService
import com.rideprofitanalyzer.ui.pro.ProBanner
import com.rideprofitanalyzer.ui.components.LevelPill
import com.rideprofitanalyzer.ui.components.StatusDot
import com.rideprofitanalyzer.ui.components.VehicleBadge
import com.rideprofitanalyzer.ui.components.icon
import com.rideprofitanalyzer.ui.theme.BrandColors
import com.rideprofitanalyzer.ui.theme.ProfitColors
import com.rideprofitanalyzer.ui.theme.color
import com.rideprofitanalyzer.utils.PermissionUtils
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Home: the driver's cockpit.
 *
 * Top to bottom: greeting, the big "Go live" power button, a setup checklist
 * (hidden once complete), the active vehicle, today's stats, recent rides.
 *
 * Both special permissions are granted in system Settings, not via a runtime
 * dialog, so their state is re-read every time the screen resumes.
 */
@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenHowItWorks: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val context = LocalContext.current

    var canDrawOverlays by remember { mutableStateOf(PermissionUtils.canDrawOverlays(context)) }
    var readerEnabled by remember { mutableStateOf(PermissionUtils.isRideReaderEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canDrawOverlays = PermissionUtils.canDrawOverlays(context)
        readerEnabled = PermissionUtils.isRideReaderEnabled(context)
        // Pick up a payment the admin has just activated (at most every few hours otherwise).
        viewModel.refreshProIfStale()
    }

    val isLive by OverlayService.isRunning.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val today by viewModel.todaySummary.collectAsStateWithLifecycle()
    val recentTrips by viewModel.recentTrips.collectAsStateWithLifecycle()
    val pendingUploads by viewModel.pendingUploads.collectAsStateWithLifecycle()
    val proStatus by viewModel.proStatus.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val goalProgress by viewModel.goalProgress.collectAsStateWithLifecycle()
    val commissionToConfirm by viewModel.commissionToConfirm.collectAsStateWithLifecycle()

    // Android 13+: ask for notification permission on first start. The overlay
    // works either way; without it the foreground notification is just hidden.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { OverlayService.start(context) }

    val toggleLive = {
        when {
            isLive -> OverlayService.stop(context)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !PermissionUtils.hasNotificationPermission(context) ->
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> OverlayService.start(context)
        }
    }

    HomeContent(
        isLive = isLive,
        canDrawOverlays = canDrawOverlays,
        readerEnabled = readerEnabled,
        activeProfile = activeProfile,
        today = today,
        recentTrips = recentTrips,
        pendingUploads = pendingUploads,
        onToggleLive = toggleLive,
        onGrantOverlay = { PermissionUtils.openOverlaySettings(context) },
        onEnableReader = onOpenPermissions,
        onOpenSettings = onOpenSettings,
        proStatus = proStatus,
        onOpenUpgrade = onOpenUpgrade,
        onToggleTaken = { trip -> viewModel.setTaken(trip, taken = !trip.accepted) },
        onOpenHistory = onOpenHistory,
        onOpenHowItWorks = onOpenHowItWorks,
        showGoal = isPro,
        goalProgress = goalProgress,
        onAddProfit = viewModel::addProfit,
        onUndoLastProfit = viewModel::undoLastProfit,
        commissionToConfirm = commissionToConfirm,
        onConfirmCommission = viewModel::confirmCommission,
        onSaveCommission = viewModel::saveCommission,
    )
}

/**
 * Stateless Home UI: everything comes in as parameters, so it can be shown
 * in Android Studio previews (HomePreviews.kt) with sample data.
 */
@Composable
internal fun HomeContent(
    isLive: Boolean,
    canDrawOverlays: Boolean,
    readerEnabled: Boolean,
    activeProfile: VehicleProfile?,
    today: TripSummary,
    recentTrips: List<TripLog>,
    pendingUploads: Int,
    onToggleLive: () -> Unit,
    onGrantOverlay: () -> Unit,
    onEnableReader: () -> Unit,
    onOpenSettings: () -> Unit,
    /** Null until the plan is loaded (no banner then). Defaults keep the previews unchanged. */
    proStatus: ProStatus? = null,
    onOpenUpgrade: () -> Unit = {},
    onToggleTaken: (TripLog) -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenHowItWorks: () -> Unit = {},
    /** Pro only: the daily profit goal card. */
    showGoal: Boolean = false,
    goalProgress: GoalProgress? = null,
    onAddProfit: (Double) -> Unit = {},
    onUndoLastProfit: () -> Unit = {},
    /** Shown until the driver has checked the commission rates (Free and Pro). */
    commissionToConfirm: CommissionPercents? = null,
    onConfirmCommission: () -> Unit = {},
    onSaveCommission: (pickme: Double, uber: Double) -> Unit = { _, _ -> },
) {
    val setupComplete = canDrawOverlays && readerEnabled && activeProfile != null

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 12.dp,
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { HomeHeader(onOpenSettings = onOpenSettings) }

            if (proStatus != null) {
                item { ProBanner(status = proStatus, onClick = onOpenUpgrade) }
            }

            item {
                GoLiveCard(
                    isLive = isLive,
                    canStart = canDrawOverlays,
                    readerEnabled = readerEnabled,
                    onToggle = onToggleLive,
                )
            }

            if (commissionToConfirm != null) {
                item {
                    CommissionCard(
                        percents = commissionToConfirm,
                        onConfirm = onConfirmCommission,
                        onSave = onSaveCommission,
                    )
                }
            }

            if (!setupComplete) {
                item {
                    SetupCard(
                        canDrawOverlays = canDrawOverlays,
                        readerEnabled = readerEnabled,
                        hasVehicle = activeProfile != null,
                        onGrantOverlay = onGrantOverlay,
                        onEnableReader = onEnableReader,
                        onChooseVehicle = onOpenSettings,
                    )
                }
            }

            item { VehicleCard(profile = activeProfile, onClick = onOpenSettings) }
            item {
                TextButton(onClick = onOpenHowItWorks) { Text(stringResource(R.string.how_link)) }
            }

            item { SectionHeader(title = stringResource(R.string.home_today)) }
            item { TodayStats(summary = today) }

            if (showGoal) {
                item {
                    GoalCard(
                        progress = goalProgress,
                        onAddProfit = onAddProfit,
                        onUndoLast = onUndoLastProfit,
                        onSetGoal = onOpenSettings,
                    )
                }
            }

            item {
                SectionHeader(
                    title = stringResource(R.string.home_recent_rides),
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (pendingUploads > 0) PendingUploadsChip(pendingUploads)
                            TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.history_see_all)) }
                        }
                    },
                )
            }
            if (recentTrips.isEmpty()) {
                item { EmptyRides() }
            } else {
                item {
                    Text(
                        text = stringResource(R.string.home_recent_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(recentTrips, key = { it.id }) { trip ->
                    RideRow(trip, onToggleTaken = { onToggleTaken(trip) })
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// Header
// -------------------------------------------------------------------------

@Composable
private fun HomeHeader(onOpenSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(greetingRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.brand_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.width(4.dp))
                StatusDot(MaterialTheme.colorScheme.primary, size = 10.dp)
            }
        }
        FilledTonalIconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.settings_title))
        }
    }
}

private fun greetingRes(): Int {
    val hour = LocalTime.now().hour
    return when {
        hour < 12 -> R.string.greeting_morning
        hour < 17 -> R.string.greeting_afternoon
        else -> R.string.greeting_evening
    }
}

// -------------------------------------------------------------------------
// Go live
// -------------------------------------------------------------------------

/**
 * The hero: a big power button, like "Go online" in a driver app. Violet
 * gradient with a pulsing ring while live; neutral card while offline.
 */
@Composable
private fun GoLiveCard(isLive: Boolean, canStart: Boolean, readerEnabled: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val background = if (isLive) {
        Modifier.background(Brush.linearGradient(listOf(BrandColors.Violet, BrandColors.VioletDeep)), shape)
    } else {
        Modifier.background(colors.surfaceContainer, shape)
    }
    val onCard = if (isLive) Color.White else colors.onSurface
    val onCardMuted = if (isLive) Color.White.copy(alpha = 0.8f) else colors.onSurfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(background)
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        LiveStatusPill(isLive)
        Spacer(Modifier.height(20.dp))
        PowerButton(isLive = isLive, enabled = isLive || canStart, onClick = onToggle)
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(if (isLive) R.string.live_title else R.string.offline_title),
            style = MaterialTheme.typography.headlineSmall,
            color = onCard,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(
                when {
                    isLive && !readerEnabled -> R.string.live_subtitle_reader_off
                    isLive -> R.string.live_subtitle
                    !canStart -> R.string.offline_subtitle_setup
                    else -> R.string.offline_subtitle
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = onCardMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LiveStatusPill(isLive: Boolean) {
    val dotColor by animateColorAsState(
        targetValue = if (isLive) ProfitColors.Green else MaterialTheme.colorScheme.outline,
        label = "statusDot",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .background(
                color = if (isLive) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        StatusDot(dotColor)
        Text(
            text = stringResource(if (isLive) R.string.status_live else R.string.status_offline),
            style = MaterialTheme.typography.labelMedium,
            color = if (isLive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PowerButton(isLive: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val stateLabel = stringResource(if (isLive) R.string.status_live else R.string.status_offline)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(152.dp)) {
        if (isLive) PulseRing()
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = when {
                isLive -> Color.White
                enabled -> colors.primary
                else -> colors.surfaceContainerHighest
            },
            contentColor = when {
                isLive -> BrandColors.VioletDeep
                enabled -> colors.onPrimary
                else -> colors.onSurfaceVariant
            },
            shadowElevation = if (enabled) 8.dp else 0.dp,
            modifier = Modifier
                .size(112.dp)
                .semantics { stateDescription = stateLabel },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = stringResource(if (isLive) R.string.home_stop_overlay else R.string.home_start_overlay),
                    modifier = Modifier.size(44.dp),
                )
            }
        }
    }
}

/** Expanding, fading ring behind the power button while live. */
@Composable
private fun PulseRing() {
    val transition = rememberInfiniteTransition(label = "pulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_800, easing = LinearOutSlowInEasing), RepeatMode.Restart),
        label = "pulseProgress",
    )
    Box(
        Modifier
            .size(152.dp)
            .graphicsLayer {
                val scale = 0.74f + 0.26f * progress
                scaleX = scale
                scaleY = scale
                alpha = 1f - progress
            }
            .border(2.dp, Color.White, CircleShape),
    )
}

// -------------------------------------------------------------------------
// Setup checklist
// -------------------------------------------------------------------------

@Composable
private fun SetupCard(
    canDrawOverlays: Boolean,
    readerEnabled: Boolean,
    hasVehicle: Boolean,
    onGrantOverlay: () -> Unit,
    onEnableReader: () -> Unit,
    onChooseVehicle: () -> Unit,
) {
    val done = listOf(canDrawOverlays, readerEnabled, hasVehicle).count { it }
    HomeCard {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.setup_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.setup_progress, done, SETUP_STEPS),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { done / SETUP_STEPS.toFloat() },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
            Spacer(Modifier.height(8.dp))
            SetupStep(
                number = 1,
                done = canDrawOverlays,
                title = stringResource(R.string.home_overlay_permission_title),
                description = stringResource(R.string.home_overlay_permission_desc),
                actionLabel = stringResource(R.string.action_allow),
                onAction = onGrantOverlay,
            )
            SetupStep(
                number = 2,
                done = readerEnabled,
                title = stringResource(R.string.home_reader_title),
                description = stringResource(R.string.setup_reader_desc),
                actionLabel = stringResource(R.string.action_enable),
                onAction = onEnableReader,
                hint = stringResource(R.string.home_reader_restricted_hint),
            )
            SetupStep(
                number = 3,
                done = hasVehicle,
                title = stringResource(R.string.setup_vehicle_title),
                description = stringResource(R.string.setup_vehicle_desc),
                actionLabel = stringResource(R.string.action_choose),
                onAction = onChooseVehicle,
            )
            TextButton(onClick = onEnableReader) { Text(stringResource(R.string.perm_why_link)) }
        }
    }
}

private const val SETUP_STEPS = 3

@Composable
private fun SetupStep(
    number: Int,
    done: Boolean,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    hint: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 16.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .then(
                    if (done) {
                        Modifier.background(ProfitColors.Green, CircleShape)
                    } else {
                        Modifier.border(1.5.dp, colors.outline, CircleShape)
                    },
                ),
        ) {
            if (done) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            } else {
                Text(number.toString(), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (done) colors.onSurfaceVariant else colors.onSurface,
            )
            if (!done) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                if (hint != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(hint, style = MaterialTheme.typography.bodySmall, color = colors.primary)
                }
            }
        }
        if (!done) {
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                Text(actionLabel)
            }
        } else {
            Text(
                text = stringResource(R.string.status_done),
                style = MaterialTheme.typography.labelMedium,
                color = ProfitColors.Green,
            )
        }
    }
}

// -------------------------------------------------------------------------
// Vehicle
// -------------------------------------------------------------------------

@Composable
private fun VehicleCard(profile: VehicleProfile?, onClick: () -> Unit) {
    HomeCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            VehicleBadge(type = profile?.vehicleType, active = profile != null, size = 52.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_active_vehicle_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = profile?.displayName ?: stringResource(R.string.home_no_active_vehicle),
                    style = MaterialTheme.typography.titleLarge,
                )
                if (profile != null) {
                    Text(
                        text = stringResource(
                            R.string.home_vehicle_details,
                            profile.runningCostPerKm.roundToInt(),
                            profile.minProfitableRatePerKm.roundToInt(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.action_change),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// -------------------------------------------------------------------------
// Today
// -------------------------------------------------------------------------

/**
 * Today's numbers. "Requests" counts every ride request the overlay rated;
 * "Taken" counts only the ones the driver marked with ✓. They are different on
 * purpose: the app cannot know on its own which requests were accepted.
 */
@Composable
private fun TodayStats(summary: TripSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                label = stringResource(R.string.stat_rides),
                value = summary.tripCount.toString(),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.stat_taken),
                value = summary.acceptedCount.toString(),
                accent = MaterialTheme.colorScheme.primary.takeIf { summary.acceptedCount > 0 },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                label = stringResource(R.string.stat_avg_net),
                value = summary.avgNetProfitPerKm?.roundToInt()?.toString() ?: "–",
                unit = stringResource(R.string.unit_lkr_km),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.stat_green),
                value = summary.greenPercent?.let { "$it%" } ?: "–",
                accent = ProfitColors.Green.takeIf { summary.greenPercent != null },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier, unit: String? = null, accent: Color? = null) {
    HomeCard(modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (accent != null) StatusDot(accent, size = 6.dp)
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall)
            if (unit != null) {
                Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// -------------------------------------------------------------------------
// Recent rides
// -------------------------------------------------------------------------

@Composable
private fun SectionHeader(title: String, trailing: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
private fun PendingUploadsChip(count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(
            Icons.Rounded.CloudUpload,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.home_pending_uploads, count),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

/** One rated request with the ✓ "I took this ride" button. Also used by the History screen. */
@Composable
internal fun RideRow(trip: TripLog, onToggleTaken: () -> Unit) {
    val level = trip.profitabilityLevel
    HomeCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .background(level.color.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
            ) {
                Icon(trip.vehicleType.icon, contentDescription = null, tint = level.color, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        R.string.ride_title,
                        platformLabel(trip.platform),
                        String.format(Locale.US, "%.1f", trip.distanceKm),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(
                        R.string.ride_subtitle,
                        String.format(Locale.US, "%,.0f", trip.fare),
                        Instant.ofEpochMilli(trip.capturedAtMillis).atZone(ZoneId.systemDefault()).format(timeFormatter),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // ✓ = "I took this ride". Tap again to undo.
            IconButton(onClick = onToggleTaken) {
                Icon(
                    imageVector = if (trip.accepted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = stringResource(
                        if (trip.accepted) R.string.ride_unmark_taken else R.string.ride_mark_taken,
                    ),
                    tint = if (trip.accepted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = trip.netProfitPerKm.roundToInt().toString(),
                    style = MaterialTheme.typography.titleLarge,
                )
                LevelPill(level)
            }
        }
    }
}

@Composable
private fun EmptyRides() {
    HomeCard {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            ) {
                Icon(
                    Icons.Rounded.Map,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.empty_rides_title), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.empty_rides_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// -------------------------------------------------------------------------
// Shared
// -------------------------------------------------------------------------

/** Rounded surface card used across Home. Clickable when [onClick] is set. */
@OptIn(ExperimentalMaterial3Api::class) // Card(onClick) was experimental in older Material 3.
@Composable
private fun HomeCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    if (onClick != null) {
        Card(onClick = onClick, shape = shape, colors = colors, modifier = modifier.fillMaxWidth()) { content() }
    } else {
        Card(shape = shape, colors = colors, modifier = modifier.fillMaxWidth()) { content() }
    }
}

private fun platformLabel(platform: RidePlatform): String = when (platform) {
    RidePlatform.PICKME -> "PickMe"
    RidePlatform.UBER -> "Uber"
}
