package com.rideprofitanalyzer.ui.expenses

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.data.model.Expense
import com.rideprofitanalyzer.domain.ExpenseCategory
import com.rideprofitanalyzer.domain.Expenses
import com.rideprofitanalyzer.domain.HistoryPeriod
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Expenses (Pro): the driver writes down fuel, service, food and fees, and sees what the day, week
 * or month cost and what is left of the taken rides' profit after it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    onBack: () -> Unit,
    onOpenUpgrade: () -> Unit,
    viewModel: ExpensesViewModel = viewModel(factory = ExpensesViewModel.Factory),
) {
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(stringResource(R.string.expenses_title), style = MaterialTheme.typography.titleLarge) },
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
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!isPro) {
                item {
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.height(18.dp))
                            Text(stringResource(R.string.expenses_locked), style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(onClick = onOpenUpgrade) { Text(stringResource(R.string.upgrade_title)) }
                    }
                }
                return@LazyColumn
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HistoryPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = period == (state?.period ?: HistoryPeriod.DAY),
                            onClick = { viewModel.selectPeriod(period) },
                            label = { Text(stringResource(period.labelRes())) },
                        )
                    }
                }
            }
            state?.let { current ->
                item { SummaryCard(current) }
            }
            item { AddForm(onAdd = viewModel::add) }
            state?.let { current ->
                if (current.items.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.expenses_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(current.items, key = { it.id }) { expense ->
                        ExpenseRow(expense, onDelete = { viewModel.delete(expense) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(state: ExpensesUiState) {
    Panel {
        Text(stringResource(R.string.expenses_total), style = MaterialTheme.typography.labelLarge)
        Text(money(state.summary.totalLkr), style = MaterialTheme.typography.headlineMedium)
        ExpenseCategory.entries.filter { (state.summary.byCategory[it] ?: 0.0) > 0.0 }.forEach { category ->
            Row {
                Text(stringResource(category.labelRes()), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(money(state.summary.byCategory[category] ?: 0.0), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row {
            Text(stringResource(R.string.expenses_taken_profit), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(money(state.takenProfitLkr), style = MaterialTheme.typography.bodyMedium)
        }
        Row {
            Text(
                stringResource(R.string.expenses_after),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(money(state.profitAfterExpensesLkr), style = MaterialTheme.typography.titleSmall)
        }
        Text(
            stringResource(R.string.expenses_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AddForm(onAdd: (Double, ExpenseCategory, String) -> Unit) {
    var amountText by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ExpenseCategory.FUEL) }
    var note by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }

    Panel {
        Text(stringResource(R.string.expenses_add_title), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = amountText,
            onValueChange = {
                amountText = it
                showError = false
            },
            label = { Text(stringResource(R.string.expenses_amount_label)) },
            isError = showError,
            supportingText = if (showError) {
                { Text(stringResource(R.string.expenses_amount_invalid)) }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            ExpenseCategory.entries.forEach { option ->
                FilterChip(
                    selected = option == category,
                    onClick = { category = option },
                    label = { Text(stringResource(option.labelRes())) },
                )
            }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(Expenses.MAX_NOTE_LENGTH) },
            label = { Text(stringResource(R.string.expenses_note_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = {
            val amount = Expenses.parseAmount(amountText)
            if (amount == null) {
                showError = true
            } else {
                onAdd(amount, category, note)
                amountText = ""
                note = ""
            }
        }) { Text(stringResource(R.string.expenses_add)) }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(ExpenseCategory.fromName(expense.category).labelRes()) +
                        (expense.note?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(expense.capturedAtMillis)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(money(expense.amountLkr), style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.expenses_delete))
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

private fun money(value: Double): String = "Rs. " + String.format(Locale.US, "%,d", value.roundToInt())

private fun ExpenseCategory.labelRes(): Int = when (this) {
    ExpenseCategory.FUEL -> R.string.expense_cat_fuel
    ExpenseCategory.SERVICE -> R.string.expense_cat_service
    ExpenseCategory.FOOD -> R.string.expense_cat_food
    ExpenseCategory.FEES -> R.string.expense_cat_fees
    ExpenseCategory.OTHER -> R.string.expense_cat_other
}

private fun HistoryPeriod.labelRes(): Int = when (this) {
    HistoryPeriod.DAY -> R.string.history_period_day
    HistoryPeriod.WEEK -> R.string.history_period_week
    HistoryPeriod.MONTH -> R.string.history_period_month
}
