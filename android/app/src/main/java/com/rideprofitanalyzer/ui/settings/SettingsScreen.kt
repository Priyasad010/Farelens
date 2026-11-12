package com.rideprofitanalyzer.ui.settings

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.ui.theme.RideProfitTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudUpload
import com.rideprofitanalyzer.accessibility.ReaderDiagnostics
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import com.rideprofitanalyzer.domain.RideAlertSettings
import androidx.compose.material3.RadioButton
import com.rideprofitanalyzer.utils.AppLanguage
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material3.FilterChip
import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.model.FuelType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.rideprofitanalyzer.ui.components.VehicleBadge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.ui.pro.PlanSummaryCard

/** Vehicle list: tap to make active, pencil to edit rates. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenReaderTest: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenHowItWorks: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val proStatus by viewModel.proStatus.collectAsStateWithLifecycle()
    val commission by viewModel.commission.collectAsStateWithLifecycle()
    val profitGoalLkr by viewModel.profitGoalLkr.collectAsStateWithLifecycle()
    val bigRideRule by viewModel.bigRideRule.collectAsStateWithLifecycle()
    val weeklyReportEnabled by viewModel.weeklyReportEnabled.collectAsStateWithLifecycle()
    val dayStartHour by viewModel.dayStartHour.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    val unsyncedCount by viewModel.unsyncedCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val autoDetectVehicle by viewModel.autoDetectVehicle.collectAsStateWithLifecycle()
    val rideAlertSettings by viewModel.rideAlertSettings.collectAsStateWithLifecycle()
    val fuelPrices by viewModel.fuelPrices.collectAsStateWithLifecycle()
    val fuelAutoUpdate by viewModel.fuelAutoUpdate.collectAsStateWithLifecycle()
    val fuelCheckedAt by viewModel.fuelCheckedAt.collectAsStateWithLifecycle()
    val isCheckingFuel by viewModel.isCheckingFuel.collectAsStateWithLifecycle()
    var editingFuelPrices by rememberSaveable { mutableStateOf(false) }
    // Store the id, not the profile, so the dialog survives rotation and
    // always edits the latest copy from Room.
    var editingId by rememberSaveable { mutableStateOf<Int?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(context.getString(message.resId, *message.args.toTypedArray()))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { PlanSummaryCard(status = proStatus, onOpenUpgrade = onOpenUpgrade) }
            if (commission != null) {
                item { CommissionSettingsCard(percents = commission, onSave = viewModel::saveCommission) }
            }
            item { EntryCard(titleRes = R.string.how_title, onClick = onOpenHowItWorks) }
            item { LanguageCard() }
            item {
                RideAlertsCard(
                    settings = rideAlertSettings,
                    isPro = isPro,
                    onChange = viewModel::setRideAlertSettings,
                    onTest = viewModel::playSampleAlert,
                )
            }
            item {
                WeeklyReportCard(
                    isPro = isPro,
                    enabled = weeklyReportEnabled,
                    onChange = viewModel::setWeeklyReportEnabled,
                    onOpenUpgrade = onOpenUpgrade,
                )
            }
            item {
                BigRideSettingsCard(
                    isPro = isPro,
                    rule = bigRideRule,
                    onSave = viewModel::saveBigRide,
                    onOpenUpgrade = onOpenUpgrade,
                )
            }
            item {
                GoalSettingsCard(
                    isPro = isPro,
                    goalLkr = profitGoalLkr,
                    dayStartHour = dayStartHour,
                    onSave = viewModel::saveGoal,
                    onOpenUpgrade = onOpenUpgrade,
                )
            }
            item { EntryCard(titleRes = R.string.perm_title, onClick = onOpenPermissions) }
            if (ReaderDiagnostics.enabled) {
                item { ReaderTestEntryCard(onClick = onOpenReaderTest) }
            }
            item {
                SyncCard(
                    savedApiKey = savedApiKey,
                    unsyncedCount = unsyncedCount,
                    isSyncing = isSyncing,
                    onSaveApiKey = viewModel::saveApiKey,
                    onSyncNow = viewModel::syncNow,
                )
            }
            item {
                FuelPricesCard(
                    prices = fuelPrices,
                    autoUpdate = fuelAutoUpdate,
                    checkedAt = fuelCheckedAt,
                    isChecking = isCheckingFuel,
                    onAutoUpdateChange = viewModel::setFuelAutoUpdate,
                    onCheckNow = viewModel::checkFuelPricesNow,
                    onEdit = { editingFuelPrices = true },
                )
            }
            item {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Text(stringResource(R.string.settings_vehicles_header), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.settings_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                AutoDetectVehicleCard(
                    checked = autoDetectVehicle && isPro,
                    enabled = isPro,
                    onCheckedChange = viewModel::setAutoDetectVehicle,
                )
            }
            items(profiles, key = { it.id }) { profile ->
                VehicleCard(
                    profile = profile,
                    onSelect = { viewModel.setActive(profile) },
                    onEdit = { editingId = profile.id },
                )
            }
        }
    }

    profiles.firstOrNull { it.id == editingId }?.let { profile ->
        EditVehicleDialog(
            profile = profile,
            validate = viewModel::validate,
            previewRunningCost = viewModel::previewRunningCost,
            onDismiss = { editingId = null },
            onSave = { input -> if (viewModel.save(profile, input)) editingId = null },
        )
    }

    if (editingFuelPrices) {
        FuelPricesDialog(
            prices = fuelPrices,
            validate = viewModel::validateFuelPrices,
            onDismiss = { editingFuelPrices = false },
            onSave = { input -> if (viewModel.saveFuelPrices(input)) editingFuelPrices = false },
        )
    }
}

/**
 * Backend sync: API key entry, pending upload count, manual sync.
 * The saved key is never shown in full, only its last characters.
 */
@Composable
private fun SyncCard(
    savedApiKey: String,
    unsyncedCount: Int,
    isSyncing: Boolean,
    onSaveApiKey: (String) -> Unit,
    onSyncNow: () -> Unit,
) {
    var keyInput by rememberSaveable { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(stringResource(R.string.sync_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = if (savedApiKey.isEmpty()) {
                    stringResource(R.string.sync_key_missing)
                } else {
                    stringResource(R.string.sync_key_saved, savedApiKey.takeLast(KEY_SUFFIX_LENGTH))
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text(stringResource(R.string.sync_api_key_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        onSaveApiKey(keyInput)
                        keyInput = ""
                    },
                    enabled = keyInput.isNotBlank(),
                ) { Text(stringResource(R.string.action_save_key)) }
                OutlinedButton(
                    onClick = onSyncNow,
                    enabled = savedApiKey.isNotEmpty() && !isSyncing,
                ) { Text(stringResource(if (isSyncing) R.string.sync_in_progress else R.string.action_sync_now)) }
            }
            Text(
                text = stringResource(R.string.sync_pending_count, unsyncedCount),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private const val KEY_SUFFIX_LENGTH = 4

/**
 * Language picker: Phone default / English / සිංහල / தமிழ். Choosing one
 * recreates the screen in that language straight away.
 */
@Composable
private fun LanguageCard() {
    // Read once per composition; the activity is recreated after a change.
    val current = remember { AppLanguage.current() }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.language_title), style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.selectableGroup()) {
                AppLanguage.entries.forEach { language ->
                    val selected = language == current
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { if (!selected) AppLanguage.apply(language) },
                            )
                            .padding(horizontal = 12.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
                        Text(
                            text = language.nativeName ?: stringResource(R.string.language_system),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Eyes-free ride alerts: vibration rhythm and spoken rating for each new
 * request, plus a Test button so the driver can hear it before driving.
 */
@Composable
private fun RideAlertsCard(
    settings: RideAlertSettings,
    isPro: Boolean,
    onChange: (RideAlertSettings) -> Unit,
    onTest: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(stringResource(R.string.alerts_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.alerts_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AlertSwitchRow(
                title = stringResource(R.string.alerts_vibrate),
                checked = settings.vibrate,
                onCheckedChange = { onChange(settings.copy(vibrate = it)) },
            )
            // Spoken alerts (and the three vibration rhythms) are Pro; Free gets one short buzz.
            AlertSwitchRow(
                title = stringResource(R.string.alerts_voice),
                subtitle = stringResource(if (isPro) R.string.alerts_voice_hint else R.string.pro_feature_locked),
                checked = settings.voice && isPro,
                enabled = isPro,
                onCheckedChange = { onChange(settings.copy(voice = it)) },
            )
            AlertSwitchRow(
                title = stringResource(R.string.alerts_voice_amount),
                checked = settings.voiceSaysAmount && isPro,
                enabled = settings.voice && isPro,
                onCheckedChange = { onChange(settings.copy(voiceSaysAmount = it)) },
            )
            OutlinedButton(
                onClick = onTest,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.alerts_test))
            }
        }
    }
}

@Composable
private fun AlertSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Switch: price each ride with the profile matching its vehicle category. */
@Composable
private fun AutoDetectVehicleCard(checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_auto_detect_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    // Free: one profile prices every ride. Auto-detect is a Pro feature.
                    stringResource(if (enabled) R.string.settings_auto_detect_desc else R.string.pro_feature_locked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            // onCheckedChange = null: the whole card is the toggle (bigger touch target).
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

/** Opens the screen that explains every permission (and links to the privacy policy). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryCard(titleRes: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
            Text(
                stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Opens the "Ride reader test" screen (debug builds only). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderTestEntryCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
            Icon(Icons.Rounded.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.reader_test_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.reader_test_entry_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class) // Card(onClick) was experimental in older Material 3.
@Composable
private fun VehicleCard(
    profile: VehicleProfile,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { selected = profile.isActive },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (profile.isActive) colors.primaryContainer else colors.surfaceContainer,
        ),
        border = if (profile.isActive) BorderStroke(1.5.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VehicleBadge(type = profile.vehicleType, active = profile.isActive)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                    if (profile.isActive) {
                        Text(
                            text = stringResource(R.string.settings_active_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onPrimary,
                            modifier = Modifier
                                .background(colors.primary, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.settings_vehicle_summary,
                        profile.pickmeCommissionRate.toPercentInputText(),
                        profile.uberCommissionRate.toPercentInputText(),
                        profile.runningCostPerKm.toInputText(),
                        profile.minProfitableRatePerKm.toInputText(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.action_edit_vehicle, profile.displayName),
                )
            }
        }
    }
}

/** Translated fuel name: "Petrol 92", "පෙට්‍රල් 92", ... */
private val FuelType.labelRes: Int
    get() = when (this) {
        FuelType.PETROL_92 -> R.string.fuel_petrol_92
        FuelType.PETROL_95 -> R.string.fuel_petrol_95
        FuelType.AUTO_DIESEL -> R.string.fuel_auto_diesel
        FuelType.SUPER_DIESEL -> R.string.fuel_super_diesel
    }

private val checkedAtFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.getDefault())

/**
 * Current fuel prices with: an "Update automatically" switch, where the
 * prices came from (Ceypetco / you / built-in) and when they were checked,
 * Check now, and Edit for typing prices in by hand.
 */
@Composable
private fun FuelPricesCard(
    prices: FuelPrices,
    autoUpdate: Boolean,
    checkedAt: Long?,
    isChecking: Boolean,
    onAutoUpdateChange: (Boolean) -> Unit,
    onCheckNow: () -> Unit,
    onEdit: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalGasStation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(R.string.fuel_prices_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onEdit) { Text(stringResource(R.string.action_edit)) }
            }
            FuelType.entries.forEach { type ->
                Row {
                    Text(stringResource(type.labelRes), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(R.string.fuel_price_per_litre, prices.priceOf(type).toInputText()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Text(
                stringResource(R.string.fuel_prices_source, prices.effectiveFrom),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Where the prices came from.
            val checked = checkedAt?.let {
                Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(checkedAtFormatter)
            }
            Text(
                text = when {
                    prices.source == FuelPrices.SOURCE_MANUAL -> stringResource(R.string.fuel_source_manual)
                    prices.source == FuelPrices.SOURCE_AUTO && checked != null ->
                        stringResource(R.string.fuel_source_auto, checked)
                    else -> stringResource(R.string.fuel_source_default)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = autoUpdate, role = Role.Switch, onValueChange = onAutoUpdateChange),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.fuel_auto_update_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.fuel_auto_update_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = autoUpdate, onCheckedChange = null)
            }
            if (autoUpdate) {
                OutlinedButton(onClick = onCheckNow, enabled = !isChecking) {
                    Text(stringResource(if (isChecking) R.string.fuel_checking else R.string.action_check_now))
                }
            }
        }
    }
}

/** Edit all four fuel prices at once (a CPC revision changes several). */
@Composable
private fun FuelPricesDialog(
    prices: FuelPrices,
    validate: (Map<FuelType, String>) -> Map<FuelType, Boolean>,
    onDismiss: () -> Unit,
    onSave: (Map<FuelType, String>) -> Unit,
) {
    var petrol92 by rememberSaveable { mutableStateOf(prices.priceOf(FuelType.PETROL_92).toInputText()) }
    var petrol95 by rememberSaveable { mutableStateOf(prices.priceOf(FuelType.PETROL_95).toInputText()) }
    var autoDiesel by rememberSaveable { mutableStateOf(prices.priceOf(FuelType.AUTO_DIESEL).toInputText()) }
    var superDiesel by rememberSaveable { mutableStateOf(prices.priceOf(FuelType.SUPER_DIESEL).toInputText()) }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val input = mapOf(
        FuelType.PETROL_92 to petrol92,
        FuelType.PETROL_95 to petrol95,
        FuelType.AUTO_DIESEL to autoDiesel,
        FuelType.SUPER_DIESEL to superDiesel,
    )
    val errors = if (showErrors) validate(input) else emptyMap()
    val setters: Map<FuelType, (String) -> Unit> = mapOf(
        FuelType.PETROL_92 to { v -> petrol92 = v },
        FuelType.PETROL_95 to { v -> petrol95 = v },
        FuelType.AUTO_DIESEL to { v -> autoDiesel = v },
        FuelType.SUPER_DIESEL to { v -> superDiesel = v },
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fuel_prices_edit_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.fuel_prices_edit_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FuelType.entries.forEach { type ->
                    NumberField(
                        value = input.getValue(type),
                        onValueChange = setters.getValue(type),
                        label = stringResource(type.labelRes),
                        isError = errors[type] == true,
                        errorText = stringResource(R.string.error_fuel_price),
                        imeAction = if (type == FuelType.entries.last()) ImeAction.Done else ImeAction.Next,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                showErrors = true
                onSave(input)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun EditVehicleDialog(
    profile: VehicleProfile,
    validate: (VehicleFormInput) -> VehicleFormErrors,
    previewRunningCost: (VehicleFormInput) -> Double?,
    onDismiss: () -> Unit,
    onSave: (VehicleFormInput) -> Unit,
) {
    // Keyed on profile.id so opening a different vehicle resets the fields.
    var pickme by rememberSaveable(profile.id) { mutableStateOf(profile.pickmeCommissionRate.toPercentInputText()) }
    var uber by rememberSaveable(profile.id) { mutableStateOf(profile.uberCommissionRate.toPercentInputText()) }
    var fuelType by rememberSaveable(profile.id) { mutableStateOf(profile.fuelType) }
    var kmPerLitre by rememberSaveable(profile.id) {
        // A profile saved before fuel pricing has no km/L yet: suggest the vehicle's default.
        val value = if (profile.usesFuelPrice) profile.kmPerLitre else profile.vehicleType.defaultKmPerLitre
        mutableStateOf(value.toInputText())
    }
    var maintenance by rememberSaveable(profile.id) {
        val value = if (profile.usesFuelPrice) profile.maintenancePerKm else profile.vehicleType.defaultMaintenancePerKm
        mutableStateOf(value.toInputText())
    }
    var minRate by rememberSaveable(profile.id) { mutableStateOf(profile.minProfitableRatePerKm.toInputText()) }

    // Show errors only after the first Save attempt, then live as the user types.
    var showErrors by rememberSaveable(profile.id) { mutableStateOf(false) }
    val input = VehicleFormInput(pickme, uber, fuelType, kmPerLitre, maintenance, minRate)
    val errors = if (showErrors) validate(input) else VehicleFormErrors.NONE
    val runningCost = previewRunningCost(input)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_edit_title, profile.displayName)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NumberField(
                    value = pickme,
                    onValueChange = { pickme = it },
                    label = stringResource(R.string.field_pickme_commission),
                    supportingText = stringResource(R.string.field_commission_hint),
                    isError = errors.pickmeCommission,
                    errorText = stringResource(R.string.error_percent),
                )
                NumberField(
                    value = uber,
                    onValueChange = { uber = it },
                    label = stringResource(R.string.field_uber_commission),
                    supportingText = stringResource(R.string.field_commission_hint),
                    isError = errors.uberCommission,
                    errorText = stringResource(R.string.error_percent),
                )

                Text(stringResource(R.string.field_fuel_type), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FuelType.entries.forEach { type ->
                        FilterChip(
                            selected = fuelType == type,
                            onClick = { fuelType = type },
                            label = { Text(stringResource(type.labelRes)) },
                        )
                    }
                }
                NumberField(
                    value = kmPerLitre,
                    onValueChange = { kmPerLitre = it },
                    label = stringResource(R.string.field_km_per_litre),
                    isError = errors.kmPerLitre,
                    errorText = stringResource(R.string.error_km_per_litre),
                )
                NumberField(
                    value = maintenance,
                    onValueChange = { maintenance = it },
                    label = stringResource(R.string.field_maintenance),
                    supportingText = stringResource(R.string.field_maintenance_hint),
                    isError = errors.maintenance,
                    errorText = stringResource(R.string.error_maintenance),
                )
                // Live result of fuel price / km per litre + maintenance.
                Text(
                    text = if (runningCost != null) {
                        stringResource(R.string.running_cost_preview, runningCost.toInputText())
                    } else {
                        stringResource(R.string.running_cost_preview, "–")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                NumberField(
                    value = minRate,
                    onValueChange = { minRate = it },
                    label = stringResource(R.string.field_min_rate),
                    supportingText = stringResource(R.string.field_min_rate_hint),
                    isError = errors.minProfitableRate,
                    errorText = stringResource(R.string.error_rate),
                    imeAction = ImeAction.Done,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                showErrors = true
                onSave(input)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    errorText: String,
    supportingText: String? = null,
    imeAction: ImeAction = ImeAction.Next,
) {
    val helperText = if (isError) errorText else supportingText
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        supportingText = if (helperText != null) { { Text(helperText) } } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        modifier = Modifier.fillMaxWidth(),
    )
}

// -------------------------------------------------------------------------
// Previews: open this file and choose "Split" or "Design" (top right).
// -------------------------------------------------------------------------

@Preview(name = "Settings: vehicles + sync (dark)", device = "id:pixel_7", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsCardsPreview() {
    val profiles = VehicleType.entries.mapIndexed { index, type ->
        VehicleProfile.defaultFor(type, isActive = type == VehicleType.TUK_TUK).copy(id = index + 1)
    }
    RideProfitTheme {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp),
        ) {
            SyncCard(
                savedApiKey = "rpa_example_key_abcd",
                unsyncedCount = 3,
                isSyncing = false,
                onSaveApiKey = {},
                onSyncNow = {},
            )
            profiles.forEach { profile -> VehicleCard(profile = profile, onSelect = {}, onEdit = {}) }
        }
    }
}
