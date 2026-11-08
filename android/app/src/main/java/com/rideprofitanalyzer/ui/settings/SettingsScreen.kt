package com.rideprofitanalyzer.ui.settings

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.material3.RadioButton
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
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    val unsyncedCount by viewModel.unsyncedCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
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
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                Text(
                    text = stringResource(R.string.settings_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp),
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

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.sync_title), style = MaterialTheme.typography.titleMedium)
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

@OptIn(ExperimentalMaterial3Api::class) // Card(onClick) was experimental in older Material 3.
@Composable
private fun VehicleCard(
    profile: VehicleProfile,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
) {
    Card(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        colors = if (profile.isActive) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = profile.isActive, onClick = onSelect)
            Column(modifier = Modifier.weight(1f)) {
                Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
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
                    Icons.Default.Edit,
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
