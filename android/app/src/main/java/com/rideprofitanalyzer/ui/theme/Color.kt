package com.rideprofitanalyzer.ui.theme

import androidx.compose.ui.graphics.Color
import com.rideprofitanalyzer.domain.ProfitabilityLevel

/**
 * RideProfit brand palette.
 *
 * Brand: electric violet, deliberately distinct from ride-hailing apps'
 * colours, so the overlay never looks like part of PickMe or Uber.
 * Profit signal colours are reserved for GREEN / AMBER / RED only and always
 * appear with a text label, never colour alone.
 */
object BrandColors {
    val Violet = Color(0xFF7C5CFF)
    val VioletDeep = Color(0xFF4B2FD6)
    val VioletLightMode = Color(0xFF5B3DF5)
    val Cyan = Color(0xFF22D3EE)

    // Dark neutrals ("night drive")
    val Ink950 = Color(0xFF0B0D10)
    val Ink900 = Color(0xFF111418)
    val Ink850 = Color(0xFF161A20)
    val Ink800 = Color(0xFF1C2027)
    val Ink750 = Color(0xFF232832)
    val Ink700 = Color(0xFF2A2F38)
    val Ink600 = Color(0xFF3A404B)
    val Fog300 = Color(0xFF9AA3AF)
    val Fog100 = Color(0xFFF2F4F7)

    // Light neutrals
    val Paper = Color(0xFFF6F7F9)
    val Slate500 = Color(0xFF5B6472)
}

object ProfitColors {
    val Green = Color(0xFF4CAF50)
    val Amber = Color(0xFFFF9800)
    val Red = Color(0xFFF44336)
}

val ProfitabilityLevel.color: Color
    get() = when (this) {
        ProfitabilityLevel.GREEN -> ProfitColors.Green
        ProfitabilityLevel.AMBER -> ProfitColors.Amber
        ProfitabilityLevel.RED -> ProfitColors.Red
    }

/** Text colour that stays readable on top of [color] (amber needs dark text). */
val ProfitabilityLevel.onColor: Color
    get() = if (this == ProfitabilityLevel.AMBER) BrandColors.Ink950 else Color.White
