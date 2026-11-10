package com.rideprofitanalyzer.ui.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.ProPhase
import com.rideprofitanalyzer.domain.ProStatus
import java.text.DateFormat
import java.util.Date

/** One sentence about the plan, translated: "Free Pro trial · days left: 9", "Pro active until …". */
@Composable
fun planSummaryText(status: ProStatus?, nowMillis: Long): String {
    if (status == null) return ""
    val days = status.daysLeft(nowMillis)
    return when (status.phase(nowMillis)) {
        ProPhase.NO_ACCOUNT -> stringResource(R.string.upgrade_status_no_account)
        ProPhase.NOT_CHECKED -> stringResource(R.string.upgrade_status_not_checked)
        ProPhase.TRIAL -> stringResource(R.string.upgrade_status_trial, days ?: 0)
        ProPhase.PAID -> stringResource(
            R.string.upgrade_status_paid,
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(status.cached?.proUntilMillis ?: nowMillis)),
        )
        ProPhase.ADMIN -> stringResource(R.string.upgrade_status_admin)
        ProPhase.EXPIRED -> stringResource(R.string.upgrade_status_expired)
    }
}

/** The "Your plan" card at the top of Settings, with a button to the Upgrade screen. */
@Composable
fun PlanSummaryCard(status: ProStatus?, onOpenUpgrade: () -> Unit) {
    val now = remember(status) { System.currentTimeMillis() }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.upgrade_status_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(planSummaryText(status, now), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Button(onClick = onOpenUpgrade) { Text(stringResource(R.string.settings_plan_manage)) }
        }
    }
}
