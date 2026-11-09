package com.rideprofitanalyzer.data.remote

import com.rideprofitanalyzer.data.remote.dto.CeypetcoPricesResponse
import com.rideprofitanalyzer.data.remote.dto.FuelPricesResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/** Our backend's public fuel price endpoint (no API key needed). */
interface FuelPriceApiService {
    @GET("fuel-prices")
    suspend fun getFuelPrices(): Response<FuelPricesResponse>
}

/** Ceypetco's public price feed, base URL https://api.ceypetco.gov.lk/api/. */
interface CeypetcoApiService {
    @GET("admin/fuel-prices/active")
    suspend fun getActivePrices(@Query("limit") limit: Int = 100): Response<CeypetcoPricesResponse>
}
