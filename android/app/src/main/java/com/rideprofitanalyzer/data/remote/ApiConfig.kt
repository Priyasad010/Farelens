package com.rideprofitanalyzer.data.remote

import com.rideprofitanalyzer.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Process-wide HTTP setup. One OkHttpClient is shared so connections and
 * threads are pooled.
 *
 * Base URL comes from BuildConfig.API_BASE_URL (app/build.gradle.kts):
 * https://rideprofit-api.vercel.app/api/ for debug and release. For a local
 * backend from the emulator use http://10.0.2.2:3000/api/ (debug builds allow
 * cleartext to that host only, see src/debug/res/xml/network_security_config.xml).
 */
object ApiConfig {

    private const val CONNECT_TIMEOUT_SECONDS = 10L
    private const val READ_WRITE_TIMEOUT_SECONDS = 15L
    /** Hard cap on a whole call, including retries and redirects. */
    private const val CALL_TIMEOUT_SECONDS = 30L

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(READ_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    // BASIC = method, URL, status, timing. Never HEADERS/BODY:
                    // those would log the API key and bearer token.
                    addInterceptor(
                        HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
                    )
                }
            }
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val tripApiService: TripApiService by lazy { retrofit.create(TripApiService::class.java) }

    val fuelPriceApiService: FuelPriceApiService by lazy { retrofit.create(FuelPriceApiService::class.java) }

    /** Ceypetco's own API (HTTPS), the fallback when our backend is unreachable. */
    val ceypetcoApiService: CeypetcoApiService by lazy {
        Retrofit.Builder()
            .baseUrl(CEYPETCO_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CeypetcoApiService::class.java)
    }

    private const val CEYPETCO_BASE_URL = "https://api.ceypetco.gov.lk/api/"
}
