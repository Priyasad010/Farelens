package com.rideprofitanalyzer.data.remote

import com.rideprofitanalyzer.data.remote.dto.AppVersionDto
import com.rideprofitanalyzer.data.remote.dto.BillingResponse
import com.rideprofitanalyzer.data.remote.dto.TokenRequest
import com.rideprofitanalyzer.data.remote.dto.TokenResponse
import com.rideprofitanalyzer.data.remote.dto.TripRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * Backend endpoints used by the app.
 *
 * Paths have NO leading slash: they resolve against BuildConfig.API_BASE_URL
 * (".../api/"). A leading "/" would resolve from the host root and drop "/api".
 *
 * Methods return [Response] instead of throwing on HTTP errors, so the caller
 * can tell "server said no" (4xx) from "server unreachable" (IOException).
 */
interface TripApiService {

    /** Exchanges the driver's API key for a short-lived JWT. 401 = bad or deactivated key. */
    @POST("auth/token")
    suspend fun getToken(@Body body: TokenRequest): Response<TokenResponse>

    /**
     * Uploads one trip. 201 = created, 200 = already uploaded (same
     * clientTripId); both are success. The body isn't needed.
     */
    @POST("trips")
    suspend fun postTrip(
        @Header("Authorization") authorization: String,
        @Body body: TripRequest,
    ): Response<Unit>

    /** Plan status, prices and how to pay (bank details, the driver's reference code). */
    @GET("billing")
    suspend fun getBilling(@Header("Authorization") authorization: String): Response<BillingResponse>

    /** Public update policy: minimum and latest version code, and where to download. */
    @GET("app-version")
    suspend fun getAppVersion(): Response<AppVersionDto>
}
