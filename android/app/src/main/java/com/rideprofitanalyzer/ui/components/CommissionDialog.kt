package com.rideprofitanalyzer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.CommissionPercents
import com.rideprofitanalyzer.domain.CommissionRates

/**
 * Asks for the PickMe and Uber commission in percent. [onSave] gets both as
 * fractions (0.15 = 15%) and the change applies to every vehicle profile.
 * Used on Home (first-time check) and in Settings.
 */
@Composable
fun CommissionDialog(
    initial: CommissionPercents,
    onDismiss: () -> Unit,
    onSave: (pickme: Double, uber: Double) -> Unit,
) {
    var pickme by rememberSaveable { mutableStateOf(initial.pickme) }
    var uber by rememberSaveable { mutableStateOf(initial.uber) }
    val pickmeRate = CommissionRates.parsePercent(pickme)
    val uberRate = CommissionRates.parsePercent(uber)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.commission_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.commission_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pickme,
                    onValueChange = { pickme = it },
                    label = { Text(stringResource(R.string.commission_pickme_label)) },
                    singleLine = true,
                    isError = pickmeRate == null,
                    supportingText = { if (pickmeRate == null) Text(stringResource(R.string.message_commission_invalid)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = uber,
                    onValueChange = { uber = it },
                    label = { Text(stringResource(R.string.commission_uber_label)) },
                    singleLine = true,
                    isError = uberRate == null,
                    supportingText = { if (uberRate == null) Text(stringResource(R.string.message_commission_invalid)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (pickmeRate != null && uberRate != null) onSave(pickmeRate, uberRate) },
                enabled = pickmeRate != null && uberRate != null,
            ) { Text(stringResource(R.string.commission_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.goal_dialog_cancel)) } },
    )
}
