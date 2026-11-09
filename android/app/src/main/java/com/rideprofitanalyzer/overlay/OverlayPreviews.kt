package com.rideprofitanalyzer.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.rideprofitanalyzer.domain.ProfitabilityLevel
import com.rideprofitanalyzer.domain.model.RidePlatform

/*
 * Android Studio previews of the floating overlay (the real RideOverlayView,
 * hosted in Compose). Open this file and choose "Split" or "Design".
 * The grey background stands in for the PickMe / Uber map underneath.
 */

@Composable
private fun Overlay(state: OverlayUiState, collapsed: Boolean = false) {
    AndroidView(factory = { context ->
        RideOverlayView(context).apply {
            render(state)
            if (collapsed) toggle()
        }
    })
}

private fun ride(level: ProfitabilityLevel, net: Double, platform: RidePlatform = RidePlatform.PICKME) =
    OverlayUiState.Ride(
        platform = platform,
        vehicleName = "Bike",
        tripKm = 5.0,
        pickupKm = 4.0,
        profitPerKmDriven = net,
        profitLkr = net * 9.0,
        level = level,
    )

@Preview(name = "Overlay states", widthDp = 520, heightDp = 560)
@Composable
private fun OverlayStatesPreview() {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .background(Color(0xFFD9DDE3))
            .padding(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Overlay(ride(ProfitabilityLevel.GREEN, 69.7))
            Overlay(ride(ProfitabilityLevel.AMBER, 47.2, RidePlatform.UBER))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            Overlay(ride(ProfitabilityLevel.RED, 17.6))
            Overlay(OverlayUiState.Waiting)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Overlay(ride(ProfitabilityLevel.GREEN, 69.7), collapsed = true)
            Overlay(ride(ProfitabilityLevel.AMBER, 47.2), collapsed = true)
            Overlay(ride(ProfitabilityLevel.RED, 17.6), collapsed = true)
            Overlay(OverlayUiState.Waiting, collapsed = true)
        }
    }
}
