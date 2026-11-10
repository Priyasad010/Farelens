package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.domain.model.RideData
import com.rideprofitanalyzer.domain.model.RidePlatform
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RideAlertPolicyTest {

    @Test
    fun `free drivers get vibration only, pro keeps every setting`() {
        val all = RideAlertSettings(vibrate = true, voice = true, voiceSaysAmount = true)
        assertEquals(all, RideAlertPolicy.effectiveSettings(all, isPro = true))
        val free = RideAlertPolicy.effectiveSettings(all, isPro = false)
        assertEquals(RideAlertSettings(vibrate = true, voice = false, voiceSaysAmount = false), free)
    }

    @Test
    fun `free drivers with vibration off get no alert at all`() {
        val off = RideAlertSettings(vibrate = false, voice = true, voiceSaysAmount = true)
        assertEquals(false, RideAlertPolicy.effectiveSettings(off, isPro = false).anyEnabled)
    }

    @Test
    fun `simple vibration is one short buzz whatever the rating`() {
        ProfitabilityLevel.entries.forEach { level ->
            assertArrayEquals(
                RideAlertPolicy.vibrationPattern(ProfitabilityLevel.GREEN),
                RideAlertPolicy.vibrationPattern(level, simple = true),
            )
        }
        // Pro keeps the distinct rhythms.
        assertArrayEquals(
            RideAlertPolicy.vibrationPattern(ProfitabilityLevel.RED),
            RideAlertPolicy.vibrationPattern(ProfitabilityLevel.RED, simple = false),
        )
    }


    private fun ride(fare: Double = 600.0, km: Double = 5.0, pickup: Double? = 1.0, at: Long = 1_000_000L) =
        RideData(
            platform = RidePlatform.PICKME,
            sourcePackage = "com.pickme.driver.byod",
            fare = fare,
            distanceKm = km,
            pickupDistanceKm = pickup,
            capturedAtMillis = at,
        )

    private val withAmount = RideAlertSettings(voiceSaysAmount = true)
    private val ratingOnly = RideAlertSettings(voiceSaysAmount = false)

    @Test
    fun `first ride is never a repeat`() {
        assertFalse(RideAlertPolicy.isRepeat(null, ride()))
    }

    @Test
    fun `same request with updated pickup distance is a repeat`() {
        assertTrue(RideAlertPolicy.isRepeat(ride(pickup = 1.2), ride(pickup = 0.9, at = 1_005_000L)))
    }

    @Test
    fun `different fare or distance is a new ride`() {
        assertFalse(RideAlertPolicy.isRepeat(ride(), ride(fare = 650.0, at = 1_001_000L)))
        assertFalse(RideAlertPolicy.isRepeat(ride(), ride(km = 6.0, at = 1_001_000L)))
    }

    @Test
    fun `identical ride after the window is a new ride`() {
        val later = 1_000_000L + RideAlertPolicy.REPEAT_WINDOW_MS + 1
        assertFalse(RideAlertPolicy.isRepeat(ride(), ride(at = later)))
    }

    @Test
    fun `spoken amount rounds to whole rupees`() {
        assertEquals(70, RideAlertPolicy.spokenAmount(69.6, withAmount))
        assertEquals(48, RideAlertPolicy.spokenAmount(48.4, withAmount))
    }

    @Test
    fun `losses and zero are never spoken as a number`() {
        assertNull(RideAlertPolicy.spokenAmount(-12.0, withAmount))
        assertNull(RideAlertPolicy.spokenAmount(0.3, withAmount))
    }

    @Test
    fun `rating-only mode speaks no number`() {
        assertNull(RideAlertPolicy.spokenAmount(70.0, ratingOnly))
    }

    @Test
    fun `each level has a different vibration rhythm`() {
        val green = RideAlertPolicy.vibrationPattern(ProfitabilityLevel.GREEN)
        val amber = RideAlertPolicy.vibrationPattern(ProfitabilityLevel.AMBER)
        val red = RideAlertPolicy.vibrationPattern(ProfitabilityLevel.RED)
        assertArrayEquals(longArrayOf(0, 150), green)
        assertNotEquals(green.size, amber.size)
        assertTrue("red buzz is long", red.last() > green.last() * 3)
    }
}
