package com.rideprofitanalyzer.data.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.rideprofitanalyzer.data.model.Expense
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.domain.CsvReport
import com.rideprofitanalyzer.domain.HistoryPeriod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Writes the CSV report to the app's cache and returns content:// links for the share sheet.
 * Files live only in the private cache folder, shared one by one through [FileProvider] (no storage
 * permission), and the previous report is deleted first so old data does not pile up on the phone.
 */
class ReportExporter(context: Context) {

    private val appContext = context.applicationContext
    private val authority = appContext.packageName + ".fileprovider"

    /** Trips and expenses of [period] as CSV files. Empty lists give header-only files. */
    suspend fun export(
        period: HistoryPeriod,
        trips: List<TripLog>,
        expenses: List<Expense>,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<Uri> = withContext(Dispatchers.IO) {
        val dir = File(appContext.cacheDir, EXPORT_DIR).apply {
            deleteRecursively()
            mkdirs()
        }
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd").format(Instant.ofEpochMilli(nowMillis).atZone(zone))
        val suffix = "${stamp}_${period.days}d"

        val files = buildList {
            add(File(dir, "rideprofit-rides-$suffix.csv").also { it.writeText(CsvReport.trips(trips, zone), Charsets.UTF_8) })
            if (expenses.isNotEmpty()) {
                add(File(dir, "rideprofit-expenses-$suffix.csv").also { it.writeText(CsvReport.expenses(expenses, zone), Charsets.UTF_8) })
            }
        }
        files.map { FileProvider.getUriForFile(appContext, authority, it) }
    }

    private companion object {
        /** Must match the path in res/xml/file_paths.xml. */
        const val EXPORT_DIR = "exports"
    }
}
