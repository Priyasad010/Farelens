package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.TripLog
import com.rideprofitanalyzer.domain.model.RidePlatform
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The time windows of the History screen. Rolling: "week" is the last 7 days including today. */
enum class HistoryPeriod(val days: Int) {
    DAY(1),
    WEEK(7),
    MONTH(30),
}

/** Requests and taken rides on one platform. */
data class PlatformStats(
    val platform: RidePlatform,
    val requestCount: Int,
    val takenCount: Int,
    /** Mean net profit per km over all requests on this platform, or null. */
    val avgNetPerKm: Double?,
)

/** One calendar day (in the phone's time zone) for the per-day bars. */
data class DayStats(
    val date: LocalDate,
    val requestCount: Int,
    val takenCount: Int,
    val takenProfitLkr: Double,
)

/**
 * Everything the History screen shows for one period.
 *
 * "Requests" are all the rides the overlay rated; "taken" are the ones the
 * driver marked with the tick. Averages per km cover requests (the quality of
 * what you are offered); rupee figures cover taken rides only (what you earned).
 */
data class HistoryStats(
    val requestCount: Int,
    val takenCount: Int,
    /** Mean net profit per km over all requests, or null if there are none. */
    val avgNetPerKmAll: Double?,
    /** Mean net profit per km over taken rides, or null if none were taken. */
    val avgNetPerKmTaken: Double?,
    /** Sum of the rupee profit of taken rides. Rides with an unknown profit are left out. */
    val takenProfitLkr: Double,
    /** Taken rides whose rupee profit is unknown and therefore not in [takenProfitLkr]. */
    val takenWithoutProfit: Int,
    /** True when [takenProfitLkr] includes estimates (rides logged before the app stored real profit). */
    val takenProfitHasEstimates: Boolean,
    /** Profit per hour over taken rides that have a trip time, or null if none do. */
    val takenProfitPerHour: Double?,
    /** Requests by rating; every level is present, with 0 when there are none. */
    val levelCounts: Map<ProfitabilityLevel, Int>,
    val platforms: List<PlatformStats>,
    /** One entry per day of the period, oldest first, including days with no rides. */
    val daily: List<DayStats>,
    /** The taken ride with the highest / lowest profit per km, or null if none were taken. */
    val bestTaken: TripLog?,
    val worstTaken: TripLog?,
) {
    /** Share of requests that were taken, 0-100, or null when there are no requests. */
    val takenPercent: Int?
        get() = if (requestCount == 0) null else Math.round(takenCount * 100f / requestCount)
}

/**
 * Turns the local trip log into [HistoryStats]. Pure Kotlin (the time zone and
 * the clock are passed in), so it is unit-tested on the JVM.
 */
object HistoryAnalyzer {

    private const val MINUTES_PER_HOUR = 60.0

    /** Start of the period, in epoch millis: local midnight [HistoryPeriod.days] - 1 days ago. */
    fun periodStartMillis(period: HistoryPeriod, nowMillis: Long, zone: ZoneId): Long =
        startOfDay(nowMillis, zone, period.days - 1)

    fun analyze(trips: List<TripLog>, period: HistoryPeriod, nowMillis: Long, zone: ZoneId): HistoryStats {
        val start = periodStartMillis(period, nowMillis, zone)
        val inPeriod = trips.filter { it.capturedAtMillis in start..nowMillis }
        val taken = inPeriod.filter { it.accepted }

        val takenWithProfit = taken.filter { it.profitLkr != null }
        val timed = takenWithProfit.filter { (it.tripMinutes ?: 0) > 0 }
        val timedMinutes = timed.sumOf { (it.tripMinutes ?: 0) + (it.pickupMinutes ?: 0).coerceAtLeast(0) }

        return HistoryStats(
            requestCount = inPeriod.size,
            takenCount = taken.size,
            avgNetPerKmAll = inPeriod.averageOrNull { it.netProfitPerKm },
            avgNetPerKmTaken = taken.averageOrNull { it.netProfitPerKm },
            takenProfitLkr = takenWithProfit.sumOf { it.profitLkr ?: 0.0 },
            takenWithoutProfit = taken.size - takenWithProfit.size,
            takenProfitHasEstimates = takenWithProfit.any { it.profitEstimated },
            takenProfitPerHour = if (timedMinutes > 0) {
                timed.sumOf { it.profitLkr ?: 0.0 } / (timedMinutes / MINUTES_PER_HOUR)
            } else {
                null
            },
            levelCounts = ProfitabilityLevel.entries.associateWith { level ->
                inPeriod.count { it.profitabilityLevel == level }
            },
            platforms = RidePlatform.entries.mapNotNull { platform ->
                val rides = inPeriod.filter { it.platform == platform }
                if (rides.isEmpty()) {
                    null
                } else {
                    PlatformStats(
                        platform = platform,
                        requestCount = rides.size,
                        takenCount = rides.count { it.accepted },
                        avgNetPerKm = rides.averageOrNull { it.netProfitPerKm },
                    )
                }
            },
            daily = dailyStats(inPeriod, period, nowMillis, zone),
            bestTaken = taken.maxByOrNull { it.netProfitPerKm },
            worstTaken = taken.minByOrNull { it.netProfitPerKm },
        )
    }

    private fun dailyStats(trips: List<TripLog>, period: HistoryPeriod, nowMillis: Long, zone: ZoneId): List<DayStats> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val byDate = trips.groupBy { Instant.ofEpochMilli(it.capturedAtMillis).atZone(zone).toLocalDate() }
        return (period.days - 1 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val rides = byDate[date].orEmpty()
            val taken = rides.filter { it.accepted }
            DayStats(
                date = date,
                requestCount = rides.size,
                takenCount = taken.size,
                takenProfitLkr = taken.sumOf { it.profitLkr ?: 0.0 },
            )
        }
    }

    private fun startOfDay(nowMillis: Long, zone: ZoneId, daysBack: Int): Long =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().minusDays(daysBack.toLong())
            .atStartOfDay(zone).toInstant().toEpochMilli()

    private inline fun <T> List<T>.averageOrNull(value: (T) -> Double): Double? =
        if (isEmpty()) null else sumOf(value) / size
}
