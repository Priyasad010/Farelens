package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.Expense
import com.rideprofitanalyzer.data.model.TripLog
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * CSV text for the report the driver shares (Pro). Pure Kotlin, so it is unit-tested on the JVM.
 *
 * Numbers use a dot and no thousands separator, and dates are ISO (2026-11-12 08:30), so the file
 * opens the same in Excel, Google Sheets and LibreOffice whatever the phone's language is.
 * The column names stay English on purpose: they are headers for a spreadsheet, not UI text.
 */
object CsvReport {

    /** Makes Excel read the file as UTF-8 (notes may hold Sinhala or Tamil). */
    const val BOM = "﻿"

    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    const val TRIPS_HEADER =
        "date,time,platform,vehicle,fare_lkr,trip_km,pickup_km,profit_lkr,profit_estimated,profit_per_km,rating,taken,trip_minutes,pickup_minutes"
    const val EXPENSES_HEADER = "date,time,category,amount_lkr,note"

    /** One CSV field: wrapped in quotes when it holds a comma, quote or line break (quotes doubled). */
    fun field(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }

    /**
     * Free text typed by the driver. A text that starts with = + - @ is prefixed with ' so a
     * spreadsheet never runs it as a formula. Numbers are not passed through here: a negative
     * profit must stay a number.
     */
    fun text(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in FORMULA_STARTS) "'$value" else value
        return field(safe)
    }

    /** The requests of the period, oldest first. */
    fun trips(trips: List<TripLog>, zone: ZoneId): String = buildString {
        append(BOM).append(TRIPS_HEADER).append("\r\n")
        for (trip in trips.sortedBy { it.capturedAtMillis }) {
            val at = Instant.ofEpochMilli(trip.capturedAtMillis).atZone(zone)
            append(
                listOf(
                    dateFormat.format(at),
                    timeFormat.format(at),
                    trip.platform.name,
                    trip.vehicleType.name,
                    number(trip.fare),
                    number(trip.distanceKm),
                    trip.pickupKm?.let(::number).orEmpty(),
                    trip.profitLkr?.let(::number).orEmpty(),
                    if (trip.profitLkr != null && trip.profitEstimated) "yes" else "",
                    number(trip.netProfitPerKm),
                    trip.profitabilityLevel.name,
                    if (trip.accepted) "yes" else "no",
                    trip.tripMinutes?.toString().orEmpty(),
                    trip.pickupMinutes?.toString().orEmpty(),
                ).joinToString(",") { field(it) },
            ).append("\r\n")
        }
    }

    /** The expenses of the period, oldest first. */
    fun expenses(expenses: List<Expense>, zone: ZoneId): String = buildString {
        append(BOM).append(EXPENSES_HEADER).append("\r\n")
        for (expense in expenses.sortedBy { it.capturedAtMillis }) {
            val at = Instant.ofEpochMilli(expense.capturedAtMillis).atZone(zone)
            append(
                listOf(
                    dateFormat.format(at),
                    timeFormat.format(at),
                    ExpenseCategory.fromName(expense.category).name,
                    number(expense.amountLkr),
                ).joinToString(",") { field(it) } + "," + text(expense.note.orEmpty()),
            ).append("\r\n")
        }
    }

    /** 2 decimals at most, never a comma, never scientific notation. */
    private fun number(value: Double): String {
        val text = String.format(Locale.US, "%.2f", value)
        return text.trimEnd('0').trimEnd('.').ifEmpty { "0" }
    }

    private val FORMULA_STARTS = charArrayOf('=', '+', '-', '@')
}
