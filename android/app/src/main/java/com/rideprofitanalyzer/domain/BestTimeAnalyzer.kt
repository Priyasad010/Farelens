package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.TripLog
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/** A two-hour block of one weekday, e.g. Monday 08:00-10:00. */
data class SlotStats(
    val day: DayOfWeek,
    /** First hour of the block, 0-22 in steps of [BestTimeAnalyzer.BLOCK_HOURS]. */
    val startHour: Int,
    val endHour: Int,
    val requestCount: Int,
    /** Plain mean of net profit per km over the requests in this block. */
    val avgNetPerKm: Double,
    /** The mean pulled towards the driver's overall mean, so a lucky handful cannot win. */
    val shrunkNetPerKm: Double,
    /** How far [shrunkNetPerKm] is above (+) or below (-) the overall mean. */
    val liftNetPerKm: Double,
    /** Profit per hour over the requests here that show a trip time, or null if too few do. */
    val profitPerHour: Double?,
)

/** One hour of the day (all weekdays together) or one weekday (all hours together). */
data class BucketStats(
    /** Hour 0-23 for [BestTimes.byHour]; [DayOfWeek.getValue] (Monday = 1) for [BestTimes.byDay]. */
    val key: Int,
    val requestCount: Int,
    val avgNetPerKm: Double?,
    val shrunkNetPerKm: Double?,
    /** Enough requests to trust the figure. */
    val reliable: Boolean,
)

/**
 * When the driver tends to be offered better rides. Based on the requests they
 * were offered, not only the rides they took.
 */
data class BestTimes(
    val totalRequests: Int,
    val distinctDays: Int,
    /** Mean net profit per km over every request in the window, or null if there are none. */
    val overallAvgNetPerKm: Double?,
    /** False until there are enough rides over enough days to say anything. */
    val ready: Boolean,
    /** 0.0-1.0: how close the log is to being [ready]. */
    val progress: Double,
    /** Up to 3 blocks that are clearly better than average, best first. Empty until [ready]. */
    val topSlots: List<SlotStats>,
    /** 24 entries, hour 0 to 23. */
    val byHour: List<BucketStats>,
    /** 7 entries, Monday to Sunday. */
    val byDay: List<BucketStats>,
)

/**
 * Finds the driver's best days and hours from their own trip log.
 *
 * Small samples lie: three great rides at 3 a.m. are luck, not a pattern. So a
 * block needs [MIN_SAMPLES] requests to count, and every block's average is
 * pulled towards the overall average by [PRIOR_STRENGTH] imaginary requests
 * (the more requests a block has, the less it is pulled). Nothing is claimed
 * until there are [MIN_TOTAL_REQUESTS] requests over [MIN_DISTINCT_DAYS] days.
 *
 * Pure Kotlin (the time zone and the clock are passed in), so it is unit-tested on the JVM.
 */
object BestTimeAnalyzer {

    /** Only the last 12 weeks count: old habits and old traffic patterns fade. */
    const val WINDOW_DAYS = 84
    const val MIN_TOTAL_REQUESTS = 60
    const val MIN_DISTINCT_DAYS = 7

    /** Requests a block or bucket needs before its figure is shown as reliable. */
    const val MIN_SAMPLES = 5

    /** Requests with a trip time a block needs before its profit per hour is shown. */
    const val MIN_TIMED_SAMPLES = 3

    /** How many "average" requests every block is mixed with. */
    const val PRIOR_STRENGTH = 5.0

    const val BLOCK_HOURS = 2
    const val MAX_TOP_SLOTS = 3

    private const val HOURS_PER_DAY = 24
    private const val MINUTES_PER_HOUR = 60.0

    private data class Stamped(val trip: TripLog, val day: DayOfWeek, val hour: Int, val date: java.time.LocalDate)

    /** Local midnight [windowDays] - 1 days ago: where the analysed window begins. */
    fun windowStartMillis(nowMillis: Long, zone: ZoneId, windowDays: Int = WINDOW_DAYS): Long =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().minusDays((windowDays - 1).toLong())
            .atStartOfDay(zone).toInstant().toEpochMilli()

    fun analyze(trips: List<TripLog>, nowMillis: Long, zone: ZoneId, windowDays: Int = WINDOW_DAYS): BestTimes {
        val start = windowStartMillis(nowMillis, zone, windowDays)

        val rides = trips
            .filter { it.capturedAtMillis in start..nowMillis }
            .map {
                val local = Instant.ofEpochMilli(it.capturedAtMillis).atZone(zone)
                Stamped(it, local.dayOfWeek, local.hour, local.toLocalDate())
            }

        val total = rides.size
        val distinctDays = rides.map { it.date }.distinct().size
        val overall = if (total == 0) null else rides.sumOf { it.trip.netProfitPerKm } / total
        val ready = total >= MIN_TOTAL_REQUESTS && distinctDays >= MIN_DISTINCT_DAYS
        val progress = minOf(
            total.toDouble() / MIN_TOTAL_REQUESTS,
            distinctDays.toDouble() / MIN_DISTINCT_DAYS,
            1.0,
        )

        val topSlots = if (ready && overall != null) topSlots(rides, overall) else emptyList()

        return BestTimes(
            totalRequests = total,
            distinctDays = distinctDays,
            overallAvgNetPerKm = overall,
            ready = ready,
            progress = progress,
            topSlots = topSlots,
            byHour = (0 until HOURS_PER_DAY).map { hour ->
                bucket(hour, rides.filter { it.hour == hour }.map { it.trip }, overall)
            },
            byDay = DayOfWeek.entries.map { day ->
                bucket(day.value, rides.filter { it.day == day }.map { it.trip }, overall)
            },
        )
    }

    private fun topSlots(rides: List<Stamped>, overall: Double): List<SlotStats> =
        rides
            .groupBy { it.day to (it.hour / BLOCK_HOURS) * BLOCK_HOURS }
            .filterValues { it.size >= MIN_SAMPLES }
            .map { (key, group) ->
                val trips = group.map { it.trip }
                val mean = trips.sumOf { it.netProfitPerKm } / trips.size
                val shrunk = shrink(trips.size, mean, overall)
                SlotStats(
                    day = key.first,
                    startHour = key.second,
                    endHour = key.second + BLOCK_HOURS,
                    requestCount = trips.size,
                    avgNetPerKm = mean,
                    shrunkNetPerKm = shrunk,
                    liftNetPerKm = shrunk - overall,
                    profitPerHour = profitPerHour(trips),
                )
            }
            // Only blocks that really beat the driver's own average are "best".
            .filter { it.liftNetPerKm > 0 }
            .sortedByDescending { it.shrunkNetPerKm }
            .take(MAX_TOP_SLOTS)

    private fun bucket(key: Int, trips: List<TripLog>, overall: Double?): BucketStats {
        if (trips.isEmpty() || overall == null) {
            return BucketStats(key, requestCount = trips.size, avgNetPerKm = null, shrunkNetPerKm = null, reliable = false)
        }
        val mean = trips.sumOf { it.netProfitPerKm } / trips.size
        return BucketStats(
            key = key,
            requestCount = trips.size,
            avgNetPerKm = mean,
            shrunkNetPerKm = shrink(trips.size, mean, overall),
            reliable = trips.size >= MIN_SAMPLES,
        )
    }

    /** Pulls [mean] towards [overall]: with few requests it stays close to [overall]. */
    private fun shrink(count: Int, mean: Double, overall: Double): Double =
        (count * mean + PRIOR_STRENGTH * overall) / (count + PRIOR_STRENGTH)

    /** Rupees per hour over the requests that show a trip time; null with fewer than [MIN_TIMED_SAMPLES]. */
    private fun profitPerHour(trips: List<TripLog>): Double? {
        val timed = trips.filter { it.profitLkr != null && (it.tripMinutes ?: 0) > 0 }
        if (timed.size < MIN_TIMED_SAMPLES) return null
        val minutes = timed.sumOf { (it.tripMinutes ?: 0) + (it.pickupMinutes ?: 0).coerceAtLeast(0) }
        if (minutes <= 0) return null
        return timed.sumOf { it.profitLkr ?: 0.0 } / (minutes / MINUTES_PER_HOUR)
    }
}
