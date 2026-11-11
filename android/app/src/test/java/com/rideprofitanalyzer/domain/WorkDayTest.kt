package com.rideprofitanalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WorkDayTest {

    private val colombo = ZoneId.of("Asia/Colombo")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, colombo).toInstant().toEpochMilli()

    @Test
    fun `after the start hour the work day began today`() {
        assertEquals(at(2026, 11, 11, 4), WorkDay.startMillis(at(2026, 11, 11, 20, 30), colombo, startHour = 4))
    }

    @Test
    fun `exactly at the start hour a new work day begins`() {
        assertEquals(at(2026, 11, 11, 4), WorkDay.startMillis(at(2026, 11, 11, 4, 0), colombo, startHour = 4))
    }

    @Test
    fun `a ride after midnight still belongs to the evening before`() {
        // 01:30 on the 12th is still the work day that started at 04:00 on the 11th.
        assertEquals(at(2026, 11, 11, 4), WorkDay.startMillis(at(2026, 11, 12, 1, 30), colombo, startHour = 4))
    }

    @Test
    fun `just before the start hour is still the previous work day`() {
        assertEquals(at(2026, 11, 10, 4), WorkDay.startMillis(at(2026, 11, 11, 3, 59), colombo, startHour = 4))
    }

    @Test
    fun `start hour 0 is plain local midnight`() {
        assertEquals(at(2026, 11, 11, 0), WorkDay.startMillis(at(2026, 11, 11, 20), colombo, startHour = 0))
        assertEquals(at(2026, 11, 11, 0), WorkDay.startMillis(at(2026, 11, 11, 0, 5), colombo, startHour = 0))
    }

    @Test
    fun `the default start hour is 4`() {
        assertEquals(at(2026, 11, 11, 4), WorkDay.startMillis(at(2026, 11, 11, 12), colombo))
    }

    @Test
    fun `an out of range hour is clamped`() {
        assertEquals(at(2026, 11, 11, 23), WorkDay.startMillis(at(2026, 11, 12, 1), colombo, startHour = 99))
        assertEquals(at(2026, 11, 11, 0), WorkDay.startMillis(at(2026, 11, 11, 9), colombo, startHour = -5))
    }

    @Test
    fun `the work day follows the phone time zone, not UTC`() {
        // 23:00 UTC on the 10th is 04:30 on the 11th in Sri Lanka: after 04:00, so a new work day.
        val utcNow = ZonedDateTime.of(2026, 11, 10, 23, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals(at(2026, 11, 11, 4), WorkDay.startMillis(utcNow, colombo, startHour = 4))
    }
}
