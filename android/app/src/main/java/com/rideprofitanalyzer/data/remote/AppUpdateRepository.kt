package com.rideprofitanalyzer.data.remote

import com.rideprofitanalyzer.domain.UpdatePolicy
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** Fetches the update policy. Returns null when offline or on any error: no prompt then. */
class AppUpdateRepository(private val api: TripApiService) {

    suspend fun fetchPolicy(): UpdatePolicy? = try {
        val body = api.getAppVersion().takeIf { it.isSuccessful }?.body()
        val min = body?.minVersionCode
        val latest = body?.latestVersionCode
        if (min == null || latest == null) {
            null
        } else {
            UpdatePolicy(min, latest, body.latestVersionName.orEmpty(), body.downloadUrl.orEmpty())
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        null
    } catch (e: RuntimeException) {
        // Malformed JSON must not crash the app over an optional prompt.
        null
    }
}
