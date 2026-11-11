package com.rideprofitanalyzer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.CommissionPercents
import com.rideprofitanalyzer.ui.components.CommissionDialog

/** Shows the PickMe/Uber commission and lets the driver change it for all vehicles (Free and Pro). */
@Composable
fun CommissionSettingsCard(
    percents: CommissionPercents?,
    onSave: (pickme: Double, uber: Double) -> Unit,
) {
    // Without an active vehicle there is no rate to show yet.
    if (percents == null) return
    var editing by rememberSaveable { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.commission_settings_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.commission_settings_text, percents.pickme, percents.uber),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                stringResource(R.string.commission_dialog_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { editing = true }) { Text(stringResource(R.string.commission_prompt_change)) }
        }
    }

    if (editing) {
        CommissionDialog(
            initial = percents,
            onDismiss = { editing = false },
            onSave = { pickme, uber ->
                onSave(pickme, uber)
                editing = false
            },
        )
    }
}
