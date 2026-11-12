package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.Expense
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.domain.model.RidePlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CsvReportTest {

    private val zone = ZoneId.of("Asia/Colombo")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int) =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private fun trip(at: Long, profit: Double?, estimated: Boolean = false, taken: Boolean = false) = TripLog(
        platform = RidePlatform.PICKME,
        vehicleType = VehicleType.BIKE,
        fare = 1250.0,
        distanceKm = 8.5,
        netProfitPerKm = 61.25,
        profitabilityLevel = ProfitabilityLevel.GREEN,
        capturedAtMillis = at,
        profitLkr = profit,
        profitEstimated = estimated,
        pickupKm = 1.2,
        tripMinutes = 20,
        accepted = taken,
    )

    @Test
    fun `fields with commas, quotes and line breaks are quoted`() {
        assertEquals("plain", CsvReport.field("plain"))
        assertEquals("\"a,b\"", CsvReport.field("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvReport.field("say \"hi\""))
        assertEquals("\"x\ny\"", CsvReport.field("x\ny"))
    }

    @Test
    fun `free text that could run as a formula is neutralised but numbers are not`() {
        assertEquals("'=SUM(A1)", CsvReport.text("=SUM(A1)"))
        assertEquals("'+94771234567", CsvReport.text("+94771234567"))
        assertEquals("fuel", CsvReport.text("fuel"))
        // A negative profit must stay a number.
        val csv = CsvReport.trips(listOf(trip(millis(2026, 11, 12, 8, 30), profit = -120.5)), zone)
        assertTrue(csv.contains(",-120.5,"))
    }

    @Test
    fun `trips csv has a header, a row per ride and local date and time`() {
        val csv = CsvReport.trips(listOf(trip(millis(2026, 11, 12, 8, 30), profit = 520.0, taken = true)), zone)
        val lines = csv.removePrefix(CsvReport.BOM).trimEnd().split("\r\n")
        assertEquals(CsvReport.TRIPS_HEADER, lines[0])
        assertEquals(2, lines.size)
        assertEquals("2026-11-12,08:30,PICKME,BIKE,1250,8.5,1.2,520,,61.25,GREEN,yes,20,", lines[1])
    }

    @Test
    fun `an estimated or unknown profit is marked or left empty`() {
        val estimated = CsvReport.trips(listOf(trip(1_000_000L, profit = 300.0, estimated = true)), zone)
        assertTrue(estimated.contains(",300,yes,"))
        val unknown = CsvReport.trips(listOf(trip(1_000_000L, profit = null)), zone)
        assertTrue(unknown.contains(",1.2,,,61.25,"))
    }

    @Test
    fun `rows are oldest first`() {
        val csv = CsvReport.trips(
            listOf(trip(millis(2026, 11, 12, 9, 0), 1.0), trip(millis(2026, 11, 11, 9, 0), 1.0)),
            zone,
        )
        val rows = csv.trimEnd().split("\r\n").drop(1)
        assertTrue(rows[0].startsWith("2026-11-11"))
        assertTrue(rows[1].startsWith("2026-11-12"))
    }

    @Test
    fun `expenses csv keeps unicode notes and guards formulas`() {
        val csv = CsvReport.expenses(
            listOf(
                Expense(amountLkr = 3500.0, category = "FUEL", note = "ඉන්ධන, කන්දේ", capturedAtMillis = millis(2026, 11, 12, 7, 5)),
                Expense(amountLkr = 200.0, category = "FEES", note = "=1+1", capturedAtMillis = millis(2026, 11, 12, 9, 0)),
            ),
            zone,
        )
        val lines = csv.removePrefix(CsvReport.BOM).trimEnd().split("\r\n")
        assertEquals(CsvReport.EXPENSES_HEADER, lines[0])
        assertEquals("2026-11-12,07:05,FUEL,3500,\"ඉන්ධන, කන්දේ\"", lines[1])
        assertEquals("2026-11-12,09:00,FEES,200,'=1+1", lines[2])
    }

    @Test
    fun `an empty report is just the header`() {
        assertEquals(CsvReport.BOM + CsvReport.TRIPS_HEADER + "\r\n", CsvReport.trips(emptyList(), zone))
        assertEquals(CsvReport.BOM + CsvReport.EXPENSES_HEADER + "\r\n", CsvReport.expenses(emptyList(), zone))
    }
}
