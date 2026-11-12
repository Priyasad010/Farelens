package com.rideprofitanalyzer.ui.settings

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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.R

/** The Monday weekly summary notification (Pro): an on/off switch, or the Pro hint for a Free driver. */
@Composable
fun WeeklyReportCard(
    isPro: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    onOpenUpgrade: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.weekly_setting_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (isPro) Switch(checked = enabled, onCheckedChange = onChange)
            }
            Text(
                stringResource(R.string.weekly_setting_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!isPro) {
                Text(stringResource(R.string.weekly_setting_locked), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onOpenUpgrade) { Text(stringResource(R.string.upgrade_title)) }
            }
        }
    }
}
