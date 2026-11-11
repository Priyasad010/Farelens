package com.rideprofitanalyzer.ui.main

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.data.model.TripSummary
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.domain.ProfitabilityLevel
import com.rideprofitanalyzer.domain.model.RidePlatform
import com.rideprofitanalyzer.ui.theme.RideProfitTheme

/*
 * Android Studio previews of the Home screen with sample data.
 * Open this file and choose "Split" or "Design" (top right of the editor)
 * to see the screens without running an emulator.
 */

private val sampleProfile = VehicleProfile(
    id = 2,
    vehicleType = VehicleType.TUK_TUK,
    displayName = "Tuk",
    runningCostPerKm = 16.0,
    isActive = true,
)

private val now = System.currentTimeMillis()
private const val MINUTE = 60_000L

private val sampleTrips = listOf(
    TripLog(
        id = 1, platform = RidePlatform.PICKME, vehicleType = VehicleType.TUK_TUK,
        fare = 1_250.0, distanceKm = 12.4, netProfitPerKm = 69.7,
        profitabilityLevel = ProfitabilityLevel.GREEN, capturedAtMillis = now - 12 * MINUTE,
    ),
    TripLog(
        id = 2, platform = RidePlatform.UBER, vehicleType = VehicleType.TUK_TUK,
        fare = 640.0, distanceKm = 8.1, netProfitPerKm = 47.2,
        profitabilityLevel = ProfitabilityLevel.AMBER, capturedAtMillis = now - 47 * MINUTE,
    ),
    TripLog(
        id = 3, platform = RidePlatform.PICKME, vehicleType = VehicleType.TUK_TUK,
        fare = 380.0, distanceKm = 9.6, netProfitPerKm = 17.6,
        profitabilityLevel = ProfitabilityLevel.RED, capturedAtMillis = now - 95 * MINUTE,
    ),
)

private val sampleToday = TripSummary(
    tripCount = 12,
    avgNetProfitPerKm = 58.4,
    bestNetProfitPerKm = 82.0,
    greenCount = 8,
    acceptedCount = 7,
    acceptedProfitLkr = 6_400.0,
)

@Composable
private fun SampleHome(
    isLive: Boolean,
    canDrawOverlays: Boolean = true,
    readerEnabled: Boolean = true,
    profile: VehicleProfile? = sampleProfile,
    today: TripSummary = sampleToday,
    trips: List<TripLog> = sampleTrips,
) {
    RideProfitTheme {
        HomeContent(
            isLive = isLive,
            canDrawOverlays = canDrawOverlays,
            readerEnabled = readerEnabled,
            activeProfile = profile,
            today = today,
            recentTrips = trips,
            pendingUploads = 3,
            onToggleLive = {},
            onGrantOverlay = {},
            onEnableReader = {},
            onOpenSettings = {},
        )
    }
}

@Preview(name = "1. Live (dark)", device = "id:pixel_7", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeLiveDarkPreview() = SampleHome(isLive = true)

@Preview(name = "2. Offline, first run setup (dark)", device = "id:pixel_7", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeSetupDarkPreview() = SampleHome(
    isLive = false,
    readerEnabled = false,
    profile = null,
    today = TripSummary.EMPTY,
    trips = emptyList(),
)

@Preview(name = "3. Offline (light)", device = "id:pixel_7", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun HomeOfflineLightPreview() = SampleHome(isLive = false)
