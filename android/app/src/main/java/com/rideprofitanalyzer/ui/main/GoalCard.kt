package com.rideprofitanalyzer.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.GoalProgress
import com.rideprofitanalyzer.domain.ProfitGoal
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Home card for the daily profit goal (Pro). With a goal: a progress bar, how much
 * is left, and buttons to add profit by hand or undo the last entry. Without one:
 * a prompt that opens Settings.
 */
@Composable
fun GoalCard(
    progress: GoalProgress?,
    onAddProfit: (Double) -> Unit,
    onUndoLast: () -> Unit,
    onSetGoal: () -> Unit,
) {
    var adding by rememberSaveable { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (progress == null) {
            SetGoalPrompt(onSetGoal)
        } else {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.goal_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.goal_percent, progress.percent),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth())
                Text(
                    stringResource(R.string.goal_progress, formatMoney(progress.earnedLkr), formatMoney(progress.goalLkr.toDouble())),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (progress.reached) {
                        stringResource(R.string.goal_reached)
                    } else {
                        stringResource(R.string.goal_remaining, formatMoney(progress.remainingLkr))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (progress.adjustmentCount > 0) {
                    Text(
                        stringResource(R.string.goal_by_hand, signedMoney(progress.adjustmentsLkr)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { adding = true }) { Text(stringResource(R.string.goal_add)) }
                    if (progress.adjustmentCount > 0) {
                        TextButton(onClick = onUndoLast) { Text(stringResource(R.string.goal_undo)) }
                    }
                }
            }
        }
    }

    if (adding) {
        AddProfitDialog(
            onDismiss = { adding = false },
            onConfirm = { amount ->
                onAddProfit(amount)
                adding = false
            },
        )
    }
}

@Composable
private fun SetGoalPrompt(onSetGoal: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSetGoal)
            .padding(20.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.goal_set_prompt_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.goal_set_prompt_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    }
}

/** Asks for an amount; a minus sign corrects an earlier entry. */
@Composable
private fun AddProfitDialog(onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val amount = ProfitGoal.parseAdjustment(text)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.goal_add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.goal_add_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.goal_add_label)) },
                    singleLine = true,
                    isError = text.isNotBlank() && amount == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { amount?.let(onConfirm) }, enabled = amount != null) {
                Text(stringResource(R.string.goal_add_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.goal_dialog_cancel)) } },
    )
}

/** Whole rupees with thousands separators, the same digits on every phone language. */
private fun formatMoney(value: Double): String = String.format(Locale.US, "%,d", value.roundToInt())

/** "+500" / "-200". */
private fun signedMoney(value: Double): String =
    (if (value < 0) "-" else "+") + String.format(Locale.US, "%,d", abs(value).roundToInt())
