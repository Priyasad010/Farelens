package com.rideprofitanalyzer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.R

/**
 * Settings for the daily profit goal (Pro): the amount, and the hour a new work
 * day starts (so rides after midnight count for the day the driver started).
 * A Free driver sees what it is and a way to upgrade.
 */
@Composable
fun GoalSettingsCard(
    isPro: Boolean,
    goalLkr: Long,
    dayStartHour: Int,
    onSave: (goalText: String, startHour: Int) -> Unit,
    onOpenUpgrade: () -> Unit,
) {
    // Re-seeded when the saved values change, so the fields always show what is stored.
    var goalText by rememberSaveable(goalLkr) { mutableStateOf(if (goalLkr > 0) goalLkr.toString() else "") }
    var hour by rememberSaveable(dayStartHour) { mutableIntStateOf(dayStartHour) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.goal_settings_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.goal_settings_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!isPro) {
                Text(stringResource(R.string.goal_locked), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onOpenUpgrade) { Text(stringResource(R.string.upgrade_title)) }
            } else {
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    label = { Text(stringResource(R.string.goal_field_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.goal_day_start_label, hour),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { hour = if (hour <= 0) 23 else hour - 1 }) {
                        Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.goal_day_start_earlier))
                    }
                    IconButton(onClick = { hour = if (hour >= 23) 0 else hour + 1 }) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.goal_day_start_later))
                    }
                }
                Text(
                    stringResource(R.string.goal_day_start_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { onSave(goalText, hour) }) { Text(stringResource(R.string.goal_save)) }
            }
        }
    }
}
