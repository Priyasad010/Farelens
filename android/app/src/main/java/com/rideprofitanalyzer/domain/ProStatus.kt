package com.rideprofitanalyzer.domain

import kotlin.math.ceil

/**
 * Pro access (free trial or paid), decided by the backend and only cached here.
 * Pure Kotlin (no Android types), so it is unit-tested on the JVM.
 */

/** Where the driver's Pro access comes from, as the backend reports it. */
enum class PlanSource {
    PAID,
    TRIAL,
    ADMIN,

    /** Free plan: the trial and any paid period have ended. */
    NONE,
    ;

    companion object {
        /** Unknown or missing values mean "no Pro": never grant access by guessing. */
        fun fromWire(value: String?): PlanSource = entries.firstOrNull { it.name == value } ?: NONE
    }
}

/** The last successful answer from the server, kept on the phone for offline use. */
data class CachedPlan(
    val source: PlanSource,
    /** When Pro ends (epoch millis). Null for [PlanSource.ADMIN] and [PlanSource.NONE]. */
    val proUntilMillis: Long?,
    /** When this was fetched, for "refresh if stale". */
    val checkedAtMillis: Long,
)

/** What the UI should say about the driver's plan. */
enum class ProPhase {
    /** No driver API key entered yet, so there is no account and no trial. */
    NO_ACCOUNT,

    /** A key is saved but the server has not answered yet (e.g. first launch offline). */
    NOT_CHECKED,

    /** Free Pro trial running. */
    TRIAL,

    /** Paid Pro running. */
    PAID,

    /** Admin account: always Pro. */
    ADMIN,

    /** Trial or paid period over: Free plan. */
    EXPIRED,
}

/**
 * Combines "is a key saved" with the cached server answer. Time is passed in
 * ([nowMillis]) rather than read here, so a test can pick any moment.
 *
 * Access always ends at the server-given [CachedPlan.proUntilMillis]; offline
 * use works until then, and a refresh replaces it with the latest.
 */
data class ProStatus(
    val hasApiKey: Boolean,
    val cached: CachedPlan?,
) {

    fun phase(nowMillis: Long): ProPhase {
        val plan = cached
        return when {
            !hasApiKey -> ProPhase.NO_ACCOUNT
            plan == null -> ProPhase.NOT_CHECKED
            plan.source == PlanSource.ADMIN -> ProPhase.ADMIN
            plan.proUntilMillis != null && nowMillis < plan.proUntilMillis -> when (plan.source) {
                PlanSource.PAID -> ProPhase.PAID
                PlanSource.TRIAL -> ProPhase.TRIAL
                else -> ProPhase.EXPIRED
            }
            else -> ProPhase.EXPIRED
        }
    }

    fun isPro(nowMillis: Long): Boolean = when (phase(nowMillis)) {
        ProPhase.TRIAL, ProPhase.PAID, ProPhase.ADMIN -> true
        ProPhase.NO_ACCOUNT, ProPhase.NOT_CHECKED, ProPhase.EXPIRED -> false
    }

    /** Whole days left (a partial day counts as 1), or null when not on a timed Pro period. */
    fun daysLeft(nowMillis: Long): Int? {
        val until = cached?.proUntilMillis ?: return null
        return when (phase(nowMillis)) {
            ProPhase.TRIAL, ProPhase.PAID -> ceil((until - nowMillis).toDouble() / MS_PER_DAY).toInt().coerceAtLeast(1)
            else -> null
        }
    }

    /** Which Pro feature set applies right now. Today every Pro feature needs Pro; one place to change later. */
    fun allows(feature: ProFeature, nowMillis: Long): Boolean = isPro(nowMillis)

    companion object {
        const val MS_PER_DAY = 24 * 60 * 60 * 1000L
    }
}

/**
 * Everything that is Pro-only. Features are checked through [ProStatus.allows]
 * (or the repository's isPro flow), never by comparing plan names.
 */
enum class ProFeature {
    /** Overlay shows the exact LKR/km figure; Free sees only the colour rating. */
    EXACT_PROFIT,

    /** Overlay also shows profit per hour (needs the trip time from the ride screen). */
    PROFIT_PER_HOUR,

    /** Spoken rating + a different vibration rhythm per rating. Free gets one short buzz. */
    RICH_ALERTS,

    /** Price each ride with the profile matching its vehicle category. */
    AUTO_DETECT_VEHICLE,

    /** Uploading trips to the server (cloud backup). */
    TRIP_SYNC,

    /** Ride history older than [FREE_HISTORY_DAYS] days. */
    FULL_HISTORY,

    /** History screen: last 7 days and last 30 days (today is free). */
    PERIOD_SUMMARIES,

    /** Best times: the driver's best days and hours, from their own rides. */
    BEST_TIMES,

    /** A daily profit goal with progress on Home. */
    PROFIT_GOAL,

    /** "Big ride" alert: a special buzz, voice and banner for rides over the driver's limits. */
    BIG_RIDE_ALERT,

    /** Expense tracker: fuel, service, food and fees, with profit after expenses. */
    EXPENSES,

    /** Share the rides and expenses of a period as CSV files. */
    CSV_EXPORT,
    ;

    companion object {
        const val FREE_HISTORY_DAYS = 7
    }
}
