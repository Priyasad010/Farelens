package com.rideprofitanalyzer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.BigRide
import com.rideprofitanalyzer.domain.BigRideRule

/**
 * Settings for the "big ride" alert (Pro): on/off and three limits (distance, fare, profit per km).
 * A request that reaches any limit gets a special buzz, voice and a gold banner. A Free driver sees
 * what it is and a way to upgrade.
 */
@Composable
fun BigRideSettingsCard(
    isPro: Boolean,
    rule: BigRideRule,
    onSave: (enabled: Boolean, kmText: String, fareText: String, profitText: String) -> Unit,
    onOpenUpgrade: () -> Unit,
) {
    // Re-seeded when the saved rule changes, so the fields always show what is stored.
    var enabled by rememberSaveable(rule) { mutableStateOf(rule.enabled) }
    var km by rememberSaveable(rule) { mutableStateOf(BigRide.limitText(rule.minTripKm)) }
    var fare by rememberSaveable(rule) { mutableStateOf(BigRide.limitText(rule.minFareLkr)) }
    var profit by rememberSaveable(rule) { mutableStateOf(BigRide.limitText(rule.minProfitPerKm)) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.bigride_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.bigride_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!isPro) {
                Text(stringResource(R.string.bigride_locked), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onOpenUpgrade) { Text(stringResource(R.string.upgrade_title)) }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.bigride_enable),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                LimitField(km, { km = it }, R.string.bigride_km_label)
                LimitField(fare, { fare = it }, R.string.bigride_fare_label)
                LimitField(profit, { profit = it }, R.string.bigride_profit_label)
                Text(
                    stringResource(R.string.bigride_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { onSave(enabled, km, fare, profit) }) { Text(stringResource(R.string.bigride_save)) }
            }
        }
    }
}

@Composable
private fun LimitField(value: String, onChange: (String) -> Unit, label: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}
