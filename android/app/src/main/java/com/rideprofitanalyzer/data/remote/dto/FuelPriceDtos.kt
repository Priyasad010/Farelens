package com.rideprofitanalyzer.data.remote.dto

import com.google.gson.annotations.SerializedName

/*
 * Fuel price wire formats. In this package so proguard-rules.pro keeps the
 * field names. All fields nullable: Gson ignores Kotlin nullability.
 */

/** GET {API_BASE_URL}fuel-prices (our backend). */
data class FuelPricesResponse(
    @SerializedName("fuelPrices") val fuelPrices: FuelPricesDto?,
)

data class FuelPricesDto(
    /** yyyy-MM-dd */
    @SerializedName("effectiveFrom") val effectiveFrom: String?,
    /** Keys are FuelType names: PETROL_92, PETROL_95, AUTO_DIESEL, SUPER_DIESEL. */
    @SerializedName("prices") val prices: Map<String, Double>?,
    @SerializedName("source") val source: String?,
    @SerializedName("updatedAt") val updatedAt: String?,
)

/**
 * Ceypetco's public feed (the one ceypetco.gov.lk loads), used directly when
 * our backend can't be reached:
 * { success: true, data: [{ product: "Lanka Petrol 92 Octane", price: 424,
 *   status: "active", effectiveDate: "2026-11-01T00:00:00.000Z" }, ...] }
 */
data class CeypetcoPricesResponse(
    @SerializedName("success") val success: Boolean?,
    @SerializedName("data") val data: List<CeypetcoProductDto>?,
)

data class CeypetcoProductDto(
    @SerializedName("product") val product: String?,
    @SerializedName("price") val price: Double?,
    @SerializedName("status") val status: String?,
    @SerializedName("effectiveDate") val effectiveDate: String?,
)
