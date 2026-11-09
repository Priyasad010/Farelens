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
import androidx.compose.material3.RadioButton
import com.rideprofitanalyzer.utils.AppLanguage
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

/** Vehicle list: tap to make active, pencil to edit rates. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenReaderTest: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    val unsyncedCount by viewModel.unsyncedCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val autoDetectVehicle by viewModel.autoDetectVehicle.collectAsStateWithLifecycle()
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
            item { LanguageCard() }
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
                    checked = autoDetectVehicle,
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
            onDismiss = { editingId = null },
            onSave = { input -> if (viewModel.save(profile, input)) editingId = null },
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

/** Switch: price each ride with the profile matching its vehicle category. */
@Composable
private fun AutoDetectVehicleCard(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_auto_detect_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_auto_detect_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            // onCheckedChange = null: the whole card is the toggle (bigger touch target).
            Switch(checked = checked, onCheckedChange = null)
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

@Composable
private fun EditVehicleDialog(
    profile: VehicleProfile,
    validate: (VehicleFormInput) -> VehicleFormErrors,
    onDismiss: () -> Unit,
    onSave: (VehicleFormInput) -> Unit,
) {
    // Keyed on profile.id so opening a different vehicle resets the fields.
    var pickme by rememberSaveable(profile.id) { mutableStateOf(profile.pickmeCommissionRate.toPercentInputText()) }
    var uber by rememberSaveable(profile.id) { mutableStateOf(profile.uberCommissionRate.toPercentInputText()) }
    var runningCost by rememberSaveable(profile.id) { mutableStateOf(profile.runningCostPerKm.toInputText()) }
    var minRate by rememberSaveable(profile.id) { mutableStateOf(profile.minProfitableRatePerKm.toInputText()) }

    // Show errors only after the first Save attempt, then live as the user types.
    var showErrors by rememberSaveable(profile.id) { mutableStateOf(false) }
    val input = VehicleFormInput(pickme, uber, runningCost, minRate)
    val errors = if (showErrors) validate(input) else VehicleFormErrors.NONE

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
                    isError = errors.pickmeCommission,
                    errorText = stringResource(R.string.error_percent),
                )
                NumberField(
                    value = uber,
                    onValueChange = { uber = it },
                    label = stringResource(R.string.field_uber_commission),
                    isError = errors.uberCommission,
                    errorText = stringResource(R.string.error_percent),
                )
                NumberField(
                    value = runningCost,
                    onValueChange = { runningCost = it },
                    label = stringResource(R.string.field_running_cost),
                    supportingText = stringResource(R.string.field_running_cost_hint),
                    isError = errors.runningCost,
                    errorText = stringResource(R.string.error_rate),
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
