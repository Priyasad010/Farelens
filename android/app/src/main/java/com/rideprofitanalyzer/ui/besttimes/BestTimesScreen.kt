package com.rideprofitanalyzer.ui.besttimes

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.BestTimeAnalyzer
import com.rideprofitanalyzer.domain.BestTimes
import com.rideprofitanalyzer.domain.BucketStats
import com.rideprofitanalyzer.domain.SlotStats
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Best times (Pro): when this driver tends to be offered better rides, worked
 * out from their own requests over the last 12 weeks. Nothing is claimed until
 * there are enough rides over enough days.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BestTimesScreen(
    onBack: () -> Unit,
    onOpenUpgrade: () -> Unit,
    viewModel: BestTimesViewModel = viewModel(factory = BestTimesViewModel.Factory),
) {
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(stringResource(R.string.besttimes_title), style = MaterialTheme.typography.titleLarge) },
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
            val current = result
            when {
                !isPro -> item {
                    SectionCard {
                        Text(stringResource(R.string.besttimes_locked), style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onOpenUpgrade) { Text(stringResource(R.string.upgrade_title)) }
                    }
                }
                current == null -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                !current.ready -> item { NotEnoughDataCard(current) }
                else -> {
                    item { TopSlotsCard(current) }
                    item { HourBarsCard(current) }
                    item { DayBarsCard(current) }
                    item {
                        Text(
                            text = stringResource(R.string.besttimes_note, BestTimeAnalyzer.WINDOW_DAYS / DAYS_PER_WEEK),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private const val DAYS_PER_WEEK = 7

// -------------------------------------------------------------------------
// Cards
// -------------------------------------------------------------------------

@Composable
private fun NotEnoughDataCard(best: BestTimes) {
    SectionCard {
        Text(stringResource(R.string.besttimes_need_more_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(
                R.string.besttimes_need_more_text,
                BestTimeAnalyzer.MIN_TOTAL_REQUESTS,
                BestTimeAnalyzer.MIN_DISTINCT_DAYS,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        LinearProgressIndicator(progress = { best.progress.toFloat() }, modifier = Modifier.fillMaxWidth())
        Text(
            stringResource(
                R.string.besttimes_progress,
                best.totalRequests,
                BestTimeAnalyzer.MIN_TOTAL_REQUESTS,
                best.distinctDays,
                BestTimeAnalyzer.MIN_DISTINCT_DAYS,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TopSlotsCard(best: BestTimes) {
    SectionCard {
        Text(stringResource(R.string.besttimes_top_title), style = MaterialTheme.typography.titleMedium)
        best.overallAvgNetPerKm?.let {
            Text(
                stringResource(R.string.besttimes_overall, formatMoney(it)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (best.topSlots.isEmpty()) {
            Text(stringResource(R.string.besttimes_none_better), style = MaterialTheme.typography.bodyMedium)
        }
        best.topSlots.forEach { slot -> SlotRow(slot) }
    }
}

@Composable
private fun SlotRow(slot: SlotStats) {
    Column {
        Text(
            text = stringResource(R.string.besttimes_slot_title, dayName(slot.day), hourRange(slot)),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            stringResource(R.string.besttimes_slot_stats, formatMoney(slot.avgNetPerKm), slot.requestCount),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(R.string.besttimes_slot_lift, formatMoney(slot.liftNetPerKm)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        slot.profitPerHour?.let {
            Text(stringResource(R.string.besttimes_slot_per_hour, formatMoney(it)), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun HourBarsCard(best: BestTimes) {
    SectionCard {
        Text(stringResource(R.string.besttimes_hours_title), style = MaterialTheme.typography.titleMedium)
        Bars(
            buckets = best.byHour,
            overall = best.overallAvgNetPerKm,
            // Hour numbers under every third bar: 0, 3, 6 ... 21.
            label = { bucket -> if (bucket.key % 3 == 0) bucket.key.toString() else "" },
        )
        Text(
            stringResource(R.string.besttimes_legend),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DayBarsCard(best: BestTimes) {
    SectionCard {
        Text(stringResource(R.string.besttimes_days_title), style = MaterialTheme.typography.titleMedium)
        Bars(
            buckets = best.byDay,
            overall = best.overallAvgNetPerKm,
            label = { bucket -> dayName(DayOfWeek.of(bucket.key)) },
        )
    }
}

/**
 * One bar per bucket, as tall as its (smoothed) profit per km. Violet = better
 * than the driver's average, grey = not, faint = too few requests to trust.
 */
@Composable
private fun Bars(buckets: List<BucketStats>, overall: Double?, label: (BucketStats) -> String) {
    val tallest = buckets.mapNotNull { it.shrunkNetPerKm }.maxOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val gap = if (buckets.size > 10) 2.dp else 6.dp
    val primary = MaterialTheme.colorScheme.primary
    val reliableGrey = MaterialTheme.colorScheme.outline
    val faint = MaterialTheme.colorScheme.outlineVariant

    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
    ) {
        buckets.forEach { bucket ->
            val value = bucket.shrunkNetPerKm
            val fraction = if (value == null || tallest <= 0.0) 0f else (value.coerceAtLeast(0.0) / tallest).toFloat()
            val color: Color = when {
                !bucket.reliable -> faint
                value != null && overall != null && value > overall -> primary
                else -> reliableGrey
            }
            Column(
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction)
                        .background(color, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        buckets.forEach { bucket ->
            Text(
                text = label(bucket),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
        }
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

private fun dayName(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, Locale.getDefault())

@Composable
private fun hourRange(slot: SlotStats): String =
    stringResource(R.string.besttimes_slot_range, slot.startHour, slot.endHour)

/** Whole rupees with thousands separators, the same digits on every phone language. */
private fun formatMoney(value: Double): String = String.format(Locale.US, "%,d", value.roundToInt())
