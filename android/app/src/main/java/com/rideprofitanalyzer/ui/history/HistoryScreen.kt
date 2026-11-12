package com.rideprofitanalyzer.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.domain.DayStats
import com.rideprofitanalyzer.domain.HistoryPeriod
import com.rideprofitanalyzer.domain.HistoryStats
import com.rideprofitanalyzer.domain.ProfitabilityLevel
import com.rideprofitanalyzer.domain.model.RidePlatform
import com.rideprofitanalyzer.ui.components.labelRes
import com.rideprofitanalyzer.ui.main.RideRow
import com.rideprofitanalyzer.ui.theme.ProfitColors
import com.rideprofitanalyzer.ui.theme.color
import java.util.Locale
import kotlin.math.roundToInt

/**
 * History: what the driver was offered and what they took, for today, the last
 * 7 days or the last 30 days. Today is free; week and month are Pro.
 *
 * "Requests" are every ride the overlay rated; "taken" are the ones the driver
 * ticked. Rupee figures are about taken rides only; per-km figures describe the offers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onOpenBestTimes: () -> Unit,
    onOpenExpenses: () -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(stringResource(R.string.history_title), style = MaterialTheme.typography.titleLarge) },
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
            item {
                PeriodPicker(
                    selected = state?.period ?: HistoryPeriod.DAY,
                    isPro = isPro,
                    onSelect = viewModel::selectPeriod,
                    onLockedTapped = onOpenUpgrade,
                )
            }
            if (!isPro) {
                item { LockedHint(onOpenUpgrade) }
            }
            item { BestTimesEntry(isPro = isPro, onClick = if (isPro) onOpenBestTimes else onOpenUpgrade) }
            item { ExpensesEntry(isPro = isPro, onClick = if (isPro) onOpenExpenses else onOpenUpgrade) }
            item {
                ExportEntry(
                    isPro = isPro,
                    onUpgrade = onOpenUpgrade,
                    export = viewModel::buildExport,
                )
            }

            val current = state
            if (current == null) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (current.stats.requestCount == 0) {
                item { SectionCard { Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyMedium) } }
            } else {
                val stats = current.stats
                item { TakenCard(stats) }
                item { OffersCard(stats) }
                if (current.period != HistoryPeriod.DAY) {
                    item { DailyCard(stats.daily, current.period) }
                }
                if (stats.platforms.isNotEmpty()) {
                    item { PlatformsCard(stats) }
                }
                if (stats.bestTaken != null) {
                    item { BestWorstCard(stats) }
                }
                item {
                    Column {
                        Text(stringResource(R.string.history_list_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.home_recent_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(current.requests, key = { it.id }) { trip ->
                    RideRow(trip, onToggleTaken = { viewModel.setTaken(trip, taken = !trip.accepted) })
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// Period picker
// -------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodPicker(
    selected: HistoryPeriod,
    isPro: Boolean,
    onSelect: (HistoryPeriod) -> Unit,
    onLockedTapped: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HistoryPeriod.entries.forEach { period ->
            val locked = period != HistoryPeriod.DAY && !isPro
            FilterChip(
                selected = period == selected,
                onClick = { if (locked) onLockedTapped() else onSelect(period) },
                label = { Text(stringResource(period.labelRes())) },
                leadingIcon = if (locked) {
                    { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.height(16.dp)) }
                } else {
                    null
                },
            )
        }
    }
}

private fun HistoryPeriod.labelRes(): Int = when (this) {
    HistoryPeriod.DAY -> R.string.history_period_day
    HistoryPeriod.WEEK -> R.string.history_period_week
    HistoryPeriod.MONTH -> R.string.history_period_month
}

@Composable
private fun LockedHint(onOpenUpgrade: () -> Unit) {
    SectionCard {
        Text(stringResource(R.string.history_locked_hint), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onOpenUpgrade) { Text(stringResource(R.string.upgrade_title)) }
    }
}

/** Opens the Best times screen (Pro); a Free driver is taken to the Upgrade screen instead. */
@Composable
private fun BestTimesEntry(isPro: Boolean, onClick: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isPro) Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.height(18.dp))
            Text(stringResource(R.string.besttimes_card_title), style = MaterialTheme.typography.titleMedium)
        }
        Text(
            stringResource(R.string.besttimes_card_text),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onClick) { Text(stringResource(if (isPro) R.string.besttimes_open else R.string.upgrade_title)) }
    }
}

/** Shares the CSV report of the period on screen (Pro); a Free driver is taken to the Upgrade screen instead. */
@Composable
private fun ExportEntry(isPro: Boolean, onUpgrade: () -> Unit, export: suspend () -> List<Uri>?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isPro) Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.height(18.dp))
            Text(stringResource(R.string.export_title), style = MaterialTheme.typography.titleMedium)
        }
        Text(
            stringResource(R.string.export_text),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            enabled = !busy,
            onClick = {
                if (!isPro) {
                    onUpgrade()
                    return@Button
                }
                busy = true
                scope.launch {
                    val uris = try {
                        export()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                    busy = false
                    if (uris.isNullOrEmpty()) {
                        Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show()
                    } else {
                        shareFiles(context, uris)
                    }
                }
            },
        ) { Text(stringResource(if (isPro) R.string.export_button else R.string.upgrade_title)) }
    }
}

/** The share sheet, with read permission for the receiving app on just these files. */
private fun shareFiles(context: Context, uris: List<Uri>) {
    val intent = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
        type = "text/csv"
        if (uris.size == 1) {
            putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.export_subject))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.export_title)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show()
    }
}

/** Opens the Expenses screen (Pro); a Free driver is taken to the Upgrade screen instead. */
@Composable
private fun ExpensesEntry(isPro: Boolean, onClick: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isPro) Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.height(18.dp))
            Text(stringResource(R.string.expenses_title), style = MaterialTheme.typography.titleMedium)
        }
        Text(
            stringResource(R.string.expenses_card_text),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onClick) { Text(stringResource(if (isPro) R.string.expenses_open else R.string.upgrade_title)) }
    }
}

// -------------------------------------------------------------------------
// Cards
// -------------------------------------------------------------------------

/** The rupee story: only about rides the driver ticked as taken. */
@Composable
private fun TakenCard(stats: HistoryStats) {
    SectionCard {
        Text(stringResource(R.string.history_taken_profit_title), style = MaterialTheme.typography.titleMedium)
        if (stats.takenCount == 0) {
            Text(stringResource(R.string.history_none_taken_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.history_none_taken_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        val approx = if (stats.takenProfitHasEstimates) "≈ " else ""
        Text(
            text = approx + stringResource(R.string.history_rupees, formatMoney(stats.takenProfitLkr)),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            stringResource(
                R.string.history_taken_of,
                stats.takenCount,
                stats.requestCount,
                stats.takenPercent ?: 0,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        stats.takenProfitPerHour?.let {
            Text(stringResource(R.string.history_per_hour, formatMoney(it)), style = MaterialTheme.typography.bodyMedium)
        }
        stats.avgNetPerKmTaken?.let {
            Text(stringResource(R.string.history_avg_taken, formatMoney(it)), style = MaterialTheme.typography.bodyMedium)
        }
        if (stats.takenProfitHasEstimates) {
            Note(stringResource(R.string.history_estimate_note))
        }
        if (stats.takenWithoutProfit > 0) {
            Note(stringResource(R.string.history_missing_profit_note, stats.takenWithoutProfit))
        }
    }
}

/** The quality of what the driver was offered: average per km and the rating mix. */
@Composable
private fun OffersCard(stats: HistoryStats) {
    SectionCard {
        Text(stringResource(R.string.history_requests_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.history_requests_count, stats.requestCount),
            style = MaterialTheme.typography.bodyMedium,
        )
        stats.avgNetPerKmAll?.let {
            Text(stringResource(R.string.history_avg_all, formatMoney(it)), style = MaterialTheme.typography.bodyMedium)
        }
        LevelBar(stats.levelCounts)
    }
}

@Composable
private fun LevelBar(counts: Map<ProfitabilityLevel, Int>) {
    val total = counts.values.sum()
    if (total == 0) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp)),
    ) {
        ProfitabilityLevel.entries.forEach { level ->
            val count = counts[level] ?: 0
            // A weight must be positive, so a rating with no requests gets no segment.
            if (count > 0) {
                Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(level.color))
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        ProfitabilityLevel.entries.forEach { level ->
            Text(
                text = "${stringResource(level.labelRes)} ${counts[level] ?: 0}",
                style = MaterialTheme.typography.labelMedium,
                color = level.color,
            )
        }
    }
}

/** One bar per day: grey = requests, violet = taken. */
@Composable
private fun DailyCard(days: List<DayStats>, period: HistoryPeriod) {
    SectionCard {
        Text(stringResource(R.string.history_daily_title), style = MaterialTheme.typography.titleMedium)
        val maxRequests = (days.maxOfOrNull { it.requestCount } ?: 0).coerceAtLeast(1)
        val gap = if (days.size > 10) 2.dp else 6.dp
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
        ) {
            days.forEach { day ->
                Column(
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    val requestsFraction = day.requestCount.toFloat() / maxRequests
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(requestsFraction)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                            ),
                    ) {
                        if (day.takenCount > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(day.takenCount.toFloat() / day.requestCount)
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                                    ),
                            )
                        }
                    }
                }
            }
        }
        // Day numbers under the bars: every day for a week, every 5th for a month.
        val labelEvery = if (period == HistoryPeriod.WEEK) 1 else 5
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            days.forEachIndexed { index, day ->
                Text(
                    text = if (index % labelEvery == 0 || index == days.lastIndex) day.date.dayOfMonth.toString() else "",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            stringResource(R.string.history_daily_legend),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlatformsCard(stats: HistoryStats) {
    SectionCard {
        Text(stringResource(R.string.history_platforms_title), style = MaterialTheme.typography.titleMedium)
        stats.platforms.forEach { p ->
            Column {
                Text(platformName(p.platform), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(
                        R.string.history_platform_row,
                        p.requestCount,
                        p.takenCount,
                        p.avgNetPerKm?.let { formatMoney(it) } ?: "–",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun BestWorstCard(stats: HistoryStats) {
    val best = stats.bestTaken ?: return
    val worst = stats.worstTaken?.takeIf { it.id != best.id }
    SectionCard {
        RideSummaryLine(R.string.history_best_taken, best)
        if (worst != null) RideSummaryLine(R.string.history_worst_taken, worst)
    }
}

@Composable
private fun RideSummaryLine(titleRes: Int, trip: TripLog) {
    Column {
        Text(stringResource(titleRes), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            stringResource(
                R.string.history_ride_line,
                formatMoney(trip.netProfitPerKm),
                formatMoney(trip.fare),
                String.format(Locale.US, "%.1f", trip.distanceKm),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

// -------------------------------------------------------------------------
// Helpers
// -------------------------------------------------------------------------

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun platformName(platform: RidePlatform): String = when (platform) {
    RidePlatform.PICKME -> "PickMe"
    RidePlatform.UBER -> "Uber"
}

/** Whole rupees with thousands separators, the same digits on every phone language. */
private fun formatMoney(value: Double): String = String.format(Locale.US, "%,d", value.roundToInt())
