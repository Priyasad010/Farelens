package com.rideprofitanalyzer.data.remote

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.rideprofitanalyzer.data.prefs.AppSettingsDataStore
import com.rideprofitanalyzer.data.remote.dto.BillingResponse
import com.rideprofitanalyzer.data.remote.dto.PlanStatusDto
import com.rideprofitanalyzer.data.remote.dto.TokenRequest
import com.rideprofitanalyzer.domain.BankDetails
import com.rideprofitanalyzer.domain.BillingInfo
import com.rideprofitanalyzer.domain.BillingPlan
import com.rideprofitanalyzer.domain.CachedPlan
import com.rideprofitanalyzer.domain.PlanPrice
import com.rideprofitanalyzer.domain.PlanSource
import com.rideprofitanalyzer.domain.ProStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.Instant

/**
 * Pro / Free access. The backend decides (it counts the 14-day trial and the
 * paid period from its own clock); this class asks it, caches the answer, and
 * tells the rest of the app whether Pro features are unlocked.
 *
 * The cached answer ends at the server-given `proUntil`, so the app keeps
 * working offline until then. Nothing here throws to the caller except
 * coroutine cancellation.
 */
class ProRepository(
    private val api: TripApiService,
    private val settings: AppSettingsDataStore,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    enum class RefreshResult {
        /** The server answered and the cache is up to date. */
        UPDATED,

        /** No driver API key has been entered. */
        NO_API_KEY,

        /** The server rejected the key (wrong, or the account was deactivated). */
        INVALID_API_KEY,

        /** Server unreachable or answered something unusable. The cache is unchanged. */
        OFFLINE,
    }

    private val gson = Gson()

    /** One refresh at a time: the screen, app start and the Upgrade screen can all ask. */
    private val refreshMutex = Mutex()

    /** Whether a key is saved, plus what the server last said about it. */
    val status: Flow<ProStatus> =
        combine(settings.driverApiKey, settings.cachedPlan) { key, plan ->
            ProStatus(hasApiKey = key.isNotBlank(), cached = plan)
        }

    /**
     * True while Pro features are unlocked. Re-evaluated every minute, so a
     * trial or subscription that runs out while the overlay is on takes effect.
     */
    val isPro: Flow<Boolean> =
        combine(status, minuteTicker()) { status, now -> status.isPro(now) }.distinctUntilChanged()

    /** Pro right now, read once. For one-off checks in services (alerts, sync). */
    suspend fun isProNow(): Boolean = status.first().isPro(clock())

    /** Prices and bank details from the last successful fetch, or null if never fetched. */
    val billingInfo: Flow<BillingInfo?> = settings.billingInfoJson.map { json -> json?.let(::parseBillingInfo) }

    /** Re-checks the plan only if the last check is older than [maxAgeMillis] (or never happened). */
    suspend fun refreshStatusIfStale(maxAgeMillis: Long = STALE_AFTER_MILLIS): RefreshResult? {
        val checkedAt = settings.cachedPlan.first()?.checkedAtMillis
        if (checkedAt != null && clock() - checkedAt < maxAgeMillis) return null
        return refreshStatus()
    }

    /** Asks the server for the current plan (a sign-in carries it). */
    suspend fun refreshStatus(): RefreshResult = refreshMutex.withLock {
        val apiKey = settings.driverApiKey.first().trim()
        if (apiKey.isEmpty()) return@withLock RefreshResult.NO_API_KEY
        try {
            val response = api.getToken(TokenRequest(apiKey))
            when {
                response.isSuccessful -> {
                    val status = response.body()?.status ?: return@withLock RefreshResult.OFFLINE
                    settings.setCachedPlan(status.toCachedPlan(clock()))
                    RefreshResult.UPDATED
                }
                response.code() == HTTP_UNAUTHORIZED -> {
                    // Unknown or deactivated key: there is no plan for it.
                    settings.setCachedPlan(null)
                    RefreshResult.INVALID_API_KEY
                }
                else -> RefreshResult.OFFLINE
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            RefreshResult.OFFLINE
        } catch (e: Exception) {
            // Malformed JSON and the like: keep what we have.
            Log.w(TAG, "Plan check failed", e)
            RefreshResult.OFFLINE
        }
    }

    /**
     * Fetches prices, bank details and the reference code for the Upgrade
     * screen. Also refreshes the plan, since the same response carries it.
     */
    suspend fun refreshBilling(): RefreshResult = refreshMutex.withLock {
        val apiKey = settings.driverApiKey.first().trim()
        if (apiKey.isEmpty()) return@withLock RefreshResult.NO_API_KEY
        try {
            val tokenResponse = api.getToken(TokenRequest(apiKey))
            if (tokenResponse.code() == HTTP_UNAUTHORIZED) {
                settings.setCachedPlan(null)
                return@withLock RefreshResult.INVALID_API_KEY
            }
            val token = tokenResponse.body()?.accessToken?.takeIf { tokenResponse.isSuccessful && it.isNotBlank() }
                ?: return@withLock RefreshResult.OFFLINE
            tokenResponse.body()?.status?.let { settings.setCachedPlan(it.toCachedPlan(clock())) }

            val response = api.getBilling("Bearer $token")
            if (response.code() == HTTP_UNAUTHORIZED) {
                settings.setCachedPlan(null)
                return@withLock RefreshResult.INVALID_API_KEY
            }
            val body = response.body()?.takeIf { response.isSuccessful } ?: return@withLock RefreshResult.OFFLINE
            body.status?.let { settings.setCachedPlan(it.toCachedPlan(clock())) }
            settings.setBillingInfoJson(gson.toJson(body))
            RefreshResult.UPDATED
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            RefreshResult.OFFLINE
        } catch (e: Exception) {
            Log.w(TAG, "Billing fetch failed", e)
            RefreshResult.OFFLINE
        }
    }

    private fun parseBillingInfo(json: String): BillingInfo? {
        val dto = try {
            gson.fromJson(json, BillingResponse::class.java)
        } catch (e: JsonSyntaxException) {
            return null
        } ?: return null
        val payment = dto.payment ?: return null
        val plans = dto.plans.orEmpty().mapNotNull { option ->
            val plan = BillingPlan.fromWire(option.plan) ?: return@mapNotNull null
            val price = option.priceLkr ?: return@mapNotNull null
            val days = option.days ?: return@mapNotNull null
            PlanPrice(plan, price, days)
        }
        return BillingInfo(
            plans = plans,
            reference = payment.reference.orEmpty(),
            bank = BankDetails(
                bankName = payment.bank?.bankName.orEmpty(),
                branch = payment.bank?.branch.orEmpty(),
                accountName = payment.bank?.accountName.orEmpty(),
                accountNumber = payment.bank?.accountNumber.orEmpty(),
            ),
            whatsappNumber = payment.whatsappNumber.orEmpty(),
        )
    }

    private fun minuteTicker(): Flow<Long> = flow {
        while (true) {
            emit(clock())
            delay(TICK_MILLIS)
        }
    }

    private companion object {
        const val TAG = "ProRepository"
        const val HTTP_UNAUTHORIZED = 401
        const val TICK_MILLIS = 60_000L

        /** Re-check the plan at most this often on app start / resume. */
        const val STALE_AFTER_MILLIS = 6 * 60 * 60 * 1000L
    }
}

/**
 * The server's plan as a cache entry. Anything unclear becomes the Free plan:
 * a missing end date on a timed plan must never grant access.
 */
internal fun PlanStatusDto.toCachedPlan(nowMillis: Long): CachedPlan {
    val source = PlanSource.fromWire(source)
    val until = proUntil?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
    return when {
        plan != "PRO" -> CachedPlan(PlanSource.NONE, null, nowMillis)
        source == PlanSource.ADMIN -> CachedPlan(PlanSource.ADMIN, null, nowMillis)
        (source == PlanSource.PAID || source == PlanSource.TRIAL) && until != null ->
            CachedPlan(source, until, nowMillis)
        else -> CachedPlan(PlanSource.NONE, null, nowMillis)
    }
}
