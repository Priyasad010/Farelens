package com.rideprofitanalyzer.data.remote.dto

import com.google.gson.annotations.SerializedName

/*
 * Wire formats for the backend API (backend/src/routes). Kept in this
 * package so proguard-rules.pro keeps their field names under R8.
 *
 * Response fields are nullable: Gson fills fields by reflection and ignores
 * Kotlin nullability, so a missing field would otherwise be a hidden null.
 */

/** POST /api/auth/token request. */
data class TokenRequest(
    @SerializedName("apiKey") val apiKey: String,
)

/** POST /api/auth/token response. */
data class TokenResponse(
    @SerializedName("accessToken") val accessToken: String?,
    @SerializedName("tokenType") val tokenType: String?,
    /** Token lifetime in seconds. */
    @SerializedName("expiresIn") val expiresIn: Long?,
    /** Pro/Free verdict. Null when talking to a backend older than the Pro plan. */
    @SerializedName("status") val status: PlanStatusDto? = null,
)

/**
 * POST /api/trips request. Enum values are sent by name and must match
 * the backend's Prisma enums (VehicleType, Platform, ProfitabilityLevel).
 */
data class TripRequest(
    @SerializedName("clientTripId") val clientTripId: String,
    @SerializedName("platform") val platform: String,
    @SerializedName("vehicleType") val vehicleType: String,
    @SerializedName("fare") val fare: Double,
    @SerializedName("distanceKm") val distanceKm: Double,
    @SerializedName("netProfitPerKm") val netProfitPerKm: Double,
    @SerializedName("profitabilityLevel") val profitabilityLevel: String,
    /** ISO-8601 UTC instant, e.g. "2026-11-08T14:24:29.963Z". */
    @SerializedName("capturedAt") val capturedAt: String,
)
