package com.rideprofitanalyzer.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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

/**
 * Asks the driver to check the PickMe and Uber commission once. Every profit
 * figure is worked out with it, so a wrong rate makes all of them wrong.
 * "Looks right" or a saved change ends the prompt for good.
 */
@Composable
fun CommissionCard(
    percents: CommissionPercents,
    onConfirm: () -> Unit,
    onSave: (pickme: Double, uber: Double) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.commission_prompt_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                stringResource(R.string.commission_prompt_text, percents.pickme, percents.uber),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { editing = true }) { Text(stringResource(R.string.commission_prompt_change)) }
                OutlinedButton(onClick = onConfirm) { Text(stringResource(R.string.commission_prompt_ok)) }
            }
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
