package com.rideprofitanalyzer.accessibility

import com.rideprofitanalyzer.data.model.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Screen texts below are copied from the in-app "Ride reader test" report
 * on a real PickMe Driver app (com.pickme.driver.byod, Nov 2026).
 * Run with: right-click this file > Run, or ./gradlew test.
 */
class RideScreenParserTest {

    private fun screen(report: String) = report.split(" | ")

    /** Real ride request: fare is two views ("26,762.45" + "LKR"). */
    private val pickMeRequest = screen(
        "Google Map | Trip Declining Button | 26,762.45 | LKR | BIKE | Cash icon | Tap to accept | " +
            "Circle Image | 2 min away (0.3 km) | Lower Street, Badulla | Circle Image | " +
            "7 hr 53 min  (394.19 km) | Jaffna, Sri Lanka | bts_drag_handler",
    )

    /** Real map screen while online: earnings pill is "LKR" + "0.00" + "Today's earnings". */
    private val pickMeSearching = screen(
        "Google Map | User profile image url | LKR | 0.00 | Today's earnings | Today | " +
            "Directional hire disabled icon | QR Pay | New | Searching for trips… | bts_drag_handler | " +
            "Shortcuts | lbl_home_shortcuts | icn_My performance | My performance | lbl_My performance | Upload File",
    )

    @Test
    fun `PickMe request - pickup distance`() {
        assertEquals(0.3, RideScreenParser.findPickupDistanceKm(pickMeRequest)!!, 0.001)
    }

    @Test
    fun `PickMe request - vehicle category BIKE`() {
        val match = RideScreenParser.findVehicleType(pickMeRequest)!!
        assertEquals("BIKE", match.label)
        assertEquals(VehicleType.BIKE, match.vehicleType)
    }

    @Test
    fun `no vehicle label gives null`() {
        assertNull(RideScreenParser.findVehicleType(pickMeSearching))
    }

    @Test
    fun `pickup split from its away label is still the pickup`() {
        val screen = listOf("850.00 LKR", "TUK", "3 min away", "(1.2 km)", "Badulla", "15 min (6.4 km)", "Hali Ela")
        assertEquals(1.2, RideScreenParser.findPickupDistanceKm(screen)!!, 0.001)
        assertEquals(VehicleType.TUK_TUK, RideScreenParser.findVehicleType(screen)!!.vehicleType)
    }

    @Test
    fun `PickMe map screen while searching is not a ride`() {
        assertNull(RideScreenParser.findFare(pickMeSearching))
        assertNull(RideScreenParser.findTripDistanceKm(pickMeSearching))
    }

    @Test
    fun `PickMe earnings above the minimum fare are still not a ride`() {
        val screen = pickMeSearching.map { if (it == "0.00") "1,500.00" else it }
        assertNull(RideScreenParser.findFare(screen))
    }

    @Test
    fun `PickMe request - fare with currency after, in separate views`() {
        assertEquals(26_762.45, RideScreenParser.findFare(pickMeRequest)!!, 0.001)
    }

    @Test
    fun `PickMe request - trip distance, not pickup distance`() {
        assertEquals(394.19, RideScreenParser.findTripDistanceKm(pickMeRequest)!!, 0.001)
    }

    @Test
    fun `earnings pill above a ride card is not taken as the fare`() {
        val screen = listOf("LKR 1,500.00", "Today") + pickMeRequest
        assertEquals(26_762.45, RideScreenParser.findFare(screen)!!, 0.001)
    }

    @Test
    fun `whole card merged into one view`() {
        val screen = listOf(pickMeRequest.joinToString("\n"))
        assertEquals(26_762.45, RideScreenParser.findFare(screen)!!, 0.001)
        assertEquals(394.19, RideScreenParser.findTripDistanceKm(screen)!!, 0.001)
    }

    @Test
    fun `pickup distance split from its away label`() {
        val screen = listOf("850.00 LKR", "TUK", "3 min away", "(1.2 km)", "Badulla", "15 min (6.4 km)", "Hali Ela")
        assertEquals(850.0, RideScreenParser.findFare(screen)!!, 0.001)
        assertEquals(6.4, RideScreenParser.findTripDistanceKm(screen)!!, 0.001)
    }

    @Test
    fun `map screen with only earnings has no ride`() {
        val screen = listOf("LKR 1,500.00", "Today", "Searching for trips...")
        assertNull(RideScreenParser.findFare(screen))
        assertNull(RideScreenParser.findTripDistanceKm(screen))
    }

    @Test
    fun `currency before amount`() {
        val screen = listOf("LKR 1,250", "12.4 km trip", "4 min away (1.1 km)")
        assertEquals(1_250.0, RideScreenParser.findFare(screen)!!, 0.001)
        assertEquals(12.4, RideScreenParser.findTripDistanceKm(screen)!!, 0.001)
    }
}
