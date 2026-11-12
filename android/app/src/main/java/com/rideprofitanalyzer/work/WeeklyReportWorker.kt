package com.rideprofitanalyzer.work

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.app
import com.rideprofitanalyzer.domain.HistoryAnalyzer
import com.rideprofitanalyzer.domain.HistoryPeriod
import com.rideprofitanalyzer.domain.WeeklyReport
import com.rideprofitanalyzer.domain.WeeklySummary
import com.rideprofitanalyzer.ui.main.MainActivity
import com.rideprofitanalyzer.utils.AppLanguage
import com.rideprofitanalyzer.utils.Constants
import com.rideprofitanalyzer.utils.PermissionUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Monday-morning notification with last week's numbers (Pro, can be switched off in Settings).
 *
 * Scheduled as a one-time job for the next Monday 08:00 (WorkManager's periodic work cannot
 * promise a day and time) and each run schedules the next one, so it also survives reboots.
 * It stays quiet when the driver is not Pro, turned it off, has not allowed notifications or
 * the week had no rides at all.
 */
class WeeklyReportWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            sendIfWanted()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Weekly report failed", e)
        } finally {
            // Whatever happened, line up next Monday so the chain never breaks.
            enqueueNext(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
        return Result.success()
    }

    private suspend fun sendIfWanted() {
        val app = applicationContext.app
        if (!app.proRepository.isProNow()) return
        if (!app.appSettings.weeklyReportEnabled.first()) return
        if (!PermissionUtils.hasNotificationPermission(applicationContext)) return

        val zone = ZoneId.systemDefault()
        val end = WeeklyReport.reportEndMillis(System.currentTimeMillis(), zone)
        val since = HistoryAnalyzer.periodStartMillis(HistoryPeriod.WEEK, end, zone)
        val trips = app.tripHistoryRepository.observeSince(since).first()
        val stats = HistoryAnalyzer.analyze(trips, HistoryPeriod.WEEK, end, zone)
        val summary = WeeklyReport.summarize(stats) ?: return
        notify(summary)
    }

    private fun notify(summary: WeeklySummary) {
        val context = applicationContext
        val resources = localizedResources(context)
        val locale = resources.configuration.locales[0]

        val text = when {
            summary.takenCount == 0 -> resources.getString(R.string.weekly_text_untaken, summary.requestCount)
            summary.bestDay == null -> resources.getString(
                R.string.weekly_text_taken, summary.takenCount, money(summary.takenProfitLkr),
            )
            else -> resources.getString(
                R.string.weekly_text_best,
                summary.takenCount,
                money(summary.takenProfitLkr),
                summary.bestDay.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
                money(summary.bestDayProfitLkr),
            )
        }

        NotificationManagerCompat.from(context).createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(resources.getString(R.string.weekly_channel_name))
                .setDescription(resources.getString(R.string.weekly_channel_description))
                .build(),
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ride_profit)
            .setColor(ContextCompat.getColor(context, R.color.brand_violet))
            .setContentTitle(resources.getString(R.string.weekly_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(Constants.Notifications.WEEKLY_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // The notification permission was withdrawn between the check and now.
            Log.w(TAG, "Notification not allowed", e)
        }
    }

    /** Strings in the language chosen in the app (a background job has no activity to follow). */
    private fun localizedResources(context: Context) = AppLanguage.current().tag
        ?.let { tag ->
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            context.createConfigurationContext(config).resources
        }
        ?: context.resources

    private fun money(value: Double): String = String.format(Locale.US, "%,d", value.roundToInt())

    companion object {
        private const val TAG = "WeeklyReportWorker"
        private const val WORK_NAME = "weekly-report"
        private const val CHANNEL_ID = "weekly_report_channel"

        /** Makes sure the next Monday run is queued. An existing queued run is kept, not moved. */
        fun schedule(context: Context) = enqueueNext(context, ExistingWorkPolicy.KEEP)

        private fun enqueueNext(context: Context, policy: ExistingWorkPolicy) {
            val now = System.currentTimeMillis()
            val delay = (WeeklyReport.nextRunMillis(now, ZoneId.systemDefault()) - now).coerceAtLeast(0L)
            val request = OneTimeWorkRequestBuilder<WeeklyReportWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
        }
    }
}
