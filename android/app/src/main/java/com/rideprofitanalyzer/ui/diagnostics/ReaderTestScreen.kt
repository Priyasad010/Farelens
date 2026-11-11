package com.rideprofitanalyzer.ui.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.accessibility.ReaderDiagnostics
import com.rideprofitanalyzer.accessibility.ReaderSnapshotLog
import com.rideprofitanalyzer.ui.theme.ProfitColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * "Ride reader test": shows exactly what the reader captured from PickMe /
 * Uber screens and whether a fare and distance were found, with a button to
 * copy everything for sharing. Used to calibrate parsing on a real phone,
 * where USB debugging is off because PickMe Driver requires it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTestScreen(onBack: () -> Unit) {
    val withPrices by ReaderDiagnostics.withPrices.collectAsStateWithLifecycle()
    val recent by ReaderDiagnostics.recent.collectAsStateWithLifecycle()
    val eventCounts by ReaderDiagnostics.eventCounts.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(stringResource(R.string.reader_test_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        ReaderDiagnostics.clear()
                        copied = false
                    }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = stringResource(R.string.reader_test_clear))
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
            if (!ReaderDiagnostics.enabled) {
                item { InfoCard(stringResource(R.string.reader_test_release_only)) }
                return@LazyColumn
            }

            item { InfoCard(stringResource(R.string.reader_test_instructions)) }

            item { AppsSeenCard(eventCounts) }

            item {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(buildReport(withPrices, recent, eventCounts)))
                        copied = true
                    },
                    enabled = recent.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                    Text(
                        text = stringResource(if (copied) R.string.reader_test_copied else R.string.reader_test_copy),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.reader_test_with_prices, withPrices.size)) }
            if (withPrices.isEmpty()) {
                item { InfoCard(stringResource(R.string.reader_test_no_prices)) }
            } else {
                items(withPrices) { SnapshotCard(it) }
            }

            item { SectionTitle(stringResource(R.string.reader_test_recent, recent.size)) }
            items(recent) { SnapshotCard(it) }
        }
    }
}

@Composable
private fun InfoCard(text: String) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun AppsSeenCard(eventCounts: Map<String, Int>) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.reader_test_apps_seen), style = MaterialTheme.typography.titleSmall)
            if (eventCounts.isEmpty()) {
                Text(
                    stringResource(R.string.reader_test_apps_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                eventCounts.forEach { (pkg, count) ->
                    Text("✓ $pkg  ($count)", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
private fun SnapshotCard(entry: ReaderSnapshotLog) {
    val found = entry.fare != null && entry.distanceKm != null
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${formatTime(entry.capturedAtMillis)} · ${entry.packageName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (found) "✓ FOUND" else "✕ NOT FOUND",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (found) ProfitColors.Green else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Text(
                text = "Fare: ${entry.fare?.let { "LKR %,.2f".format(Locale.US, it) } ?: "–"}   " +
                    "Trip: ${entry.distanceKm?.let { "$it km" } ?: "–"}   " +
                    "Pickup: ${entry.pickupKm?.let { "$it km" } ?: "–"}   " +
                    "Vehicle: ${entry.vehicleLabel ?: "–"}   " +
                    "Trip time: ${entry.tripMinutes?.let { "$it min" } ?: "–"}   " +
                    "Pickup time: ${entry.pickupMinutes?.let { "$it min" } ?: "–"}",
                style = MaterialTheme.typography.titleSmall,
            )
            SelectionContainer {
                Text(
                    text = entry.texts.joinToString("  |  "),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFormatter)

/** Plain-text report for sharing (screens with prices first). */
private fun buildReport(
    withPrices: List<ReaderSnapshotLog>,
    recent: List<ReaderSnapshotLog>,
    eventCounts: Map<String, Int>,
): String = buildString {
    appendLine("RideProfit reader report")
    appendLine("Apps seen: " + eventCounts.entries.joinToString { "${it.key} (${it.value})" })
    fun section(title: String, entries: List<ReaderSnapshotLog>) {
        appendLine()
        appendLine("== $title ==")
        entries.forEach { e ->
            appendLine(
                "[${formatTime(e.capturedAtMillis)}] ${e.packageName}  fare=${e.fare ?: "-"}  km=${e.distanceKm ?: "-"}" +
                    "  pickup=${e.pickupKm ?: "-"}  vehicle=${e.vehicleLabel ?: "-"}" +
                    "  tripMin=${e.tripMinutes ?: "-"}  pickupMin=${e.pickupMinutes ?: "-"}",
            )
            appendLine(e.texts.joinToString(" | "))
        }
    }
    section("Screens with prices", withPrices)
    section("Recent screens", recent)
}
