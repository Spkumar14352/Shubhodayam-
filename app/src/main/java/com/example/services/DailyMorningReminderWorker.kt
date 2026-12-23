package com.example.services

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.model.PanchangProvider
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Self-rescheduling WorkManager worker that runs each morning at the user's configured local time
 * to compute today's Panchangam (for the user's city) and Daily Horoscope (for the user's Rasi)
 * and post a localized notification. Recalculates next local occurrence after every run to avoid
 * fixed 24-hour periodic drift across DST transitions or execution jitter.
 */
class DailyMorningReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            val prefs = UserPreferencesRepository(applicationContext).userPreferences.value
            if (!prefs.notificationsEnabled || !prefs.morningNotificationEnabled) {
                DailyMorningReminderScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val schedulerPrefs = applicationContext.getSharedPreferences(
                DailyMorningReminderScheduler.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val todayKey = today.toString()
            if (schedulerPrefs.getString(KEY_LAST_POSTED_MORNING_DATE, null) != todayKey) {
                val panchang = PanchangProvider.getPanchangForDate(today, prefs.selectedCity)
                val scheduler = LocalNotificationScheduler(applicationContext)
                val posted = scheduler.showMorningPanchangNotification(
                    panchang = panchang,
                    language = prefs.language,
                    rasi = prefs.selectedRasi
                )
                if (posted) {
                    schedulerPrefs.edit { putString(KEY_LAST_POSTED_MORNING_DATE, todayKey) }
                }
            }

            // Reschedule for next local morning target time to eliminate 24h periodic drift.
            DailyMorningReminderScheduler.syncSchedule(
                context = applicationContext,
                notificationsEnabled = true,
                morningEnabled = true,
                timeStr = prefs.morningNotificationTime,
                forceReplace = true,
                now = ZonedDateTime.now().plusMinutes(1)
            )
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post daily morning Panchangam & Horoscope notification", e)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "DailyMorningWorker"
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val KEY_LAST_POSTED_MORNING_DATE = "last_posted_morning_date"
    }
}

/**
 * Manages scheduling and cancellation of the daily morning Panchangam & Horoscope
 * self-rescheduling WorkManager job.
 */
object DailyMorningReminderScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_daily_morning_panchang_horoscope"
    const val WORK_TAG = "daily_morning_reminder"

    private const val TAG = "DailyMorningScheduler"
    internal const val PREFS_NAME = "shubhodaya_work_scheduler"
    private const val KEY_LAST_SCHEDULED_TIME = "last_scheduled_morning_time"
    private val DEFAULT_TIME: LocalTime = LocalTime.of(6, 30)
    private val DISPLAY_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    /**
     * Parses a persisted "HH:mm" (or "H:mm") string into [LocalTime], falling back to 06:30.
     */
    fun parseMorningTime(timeStr: String): LocalTime {
        val parts = timeStr.trim().split(":")
        if (parts.size != 2) return DEFAULT_TIME
        val hour = parts[0].toIntOrNull() ?: return DEFAULT_TIME
        val minute = parts[1].toIntOrNull() ?: return DEFAULT_TIME
        return if (hour in 0..23 && minute in 0..59) {
            LocalTime.of(hour, minute)
        } else {
            DEFAULT_TIME
        }
    }

    /** Formats a 24-hour "HH:mm" string for UI display (e.g. "06:30" -> "6:30 AM"). */
    fun formatDisplayTime(timeStr: String): String =
        parseMorningTime(timeStr).format(DISPLAY_FORMAT)

    /** Formats an hour and minute into canonical "HH:mm" preference storage format. */
    fun toStorageTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    /**
     * Computes milliseconds from [now] until the next occurrence of [targetTime].
     * Uses [ZonedDateTime] so daylight saving transitions are handled accurately.
     */
    fun computeInitialDelayMillis(
        targetTime: LocalTime,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        var nextRun = now.toLocalDate().atTime(targetTime).atZone(now.zone)
        if (!nextRun.isAfter(now)) {
            nextRun = now.toLocalDate().plusDays(1).atTime(targetTime).atZone(now.zone)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(1_000L)
    }

    fun syncSchedule(
        context: Context,
        notificationsEnabled: Boolean,
        morningEnabled: Boolean,
        timeStr: String,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now()
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        if (!notificationsEnabled || !morningEnabled) {
            cancel(appContext)
            return
        }

        val targetTime = parseMorningTime(timeStr)
        val normalizedTime = "${toStorageTime(targetTime.hour, targetTime.minute)}_${now.zone.id}"
        val lastScheduledTime = prefs.getString(KEY_LAST_SCHEDULED_TIME, null)
        val shouldReplace = forceReplace || lastScheduledTime != normalizedTime
        val initialDelayMillis = computeInitialDelayMillis(targetTime, now)

        val request = OneTimeWorkRequestBuilder<DailyMorningReminderWorker>()
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .addTag(WORK_TAG)
            .build()

        val policy = if (shouldReplace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP

        try {
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                policy,
                request
            )
            prefs.edit { putString(KEY_LAST_SCHEDULED_TIME, normalizedTime) }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager is not initialized; skipping schedule sync", e)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { remove(KEY_LAST_SCHEDULED_TIME) }
        try {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager is not initialized; skipping cancellation", e)
        }
    }
}
