package com.example.services

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.model.PanchangProvider
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Self-rescheduling WorkManager worker that runs each morning at the user's configured local time
 * to compute today's Panchangam (for the user's city) and Daily Horoscope (for the user's Rasi)
 * and post a localized notification. Uses [ReminderScheduleCoordinator] (generation guard +
 * APPEND_OR_REPLACE) so rescheduling never cancels the currently executing worker and stale
 * workers cannot resurrect cancelled schedules.
 */
class DailyMorningReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            if (ReminderScheduleCoordinator.isStaleGeneration(
                    applicationContext,
                    DailyMorningReminderScheduler.UNIQUE_WORK_NAME,
                    inputData
                )
            ) {
                return@withContext ListenableWorker.Result.success()
            }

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
                // Horoscope alerts are scheduled independently via DailyHoroscopeReminderWorker
                // to prevent duplicate horoscope notifications and respect the horoscope toggle.
                val posted = scheduler.showMorningPanchangNotification(
                    panchang = panchang,
                    language = prefs.language,
                    rasi = prefs.selectedRasi,
                    includeHoroscopeSummary = false
                )
                if (posted) {
                    schedulerPrefs.edit { putString(KEY_LAST_POSTED_MORNING_DATE, todayKey) }
                }
            }

            DailyMorningReminderScheduler.enqueueNextOccurrence(
                context = applicationContext,
                timeStr = prefs.morningNotificationTime,
                inputData = inputData,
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

    internal const val PREFS_NAME = "shubhodaya_work_scheduler"
    private const val KEY_LAST_SCHEDULED_TIME = "last_scheduled_morning_time"
    private val DEFAULT_TIME: LocalTime = LocalTime.of(6, 30)
    private val DISPLAY_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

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

    fun formatDisplayTime(timeStr: String): String =
        parseMorningTime(timeStr).format(DISPLAY_FORMAT)

    fun toStorageTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun computeInitialDelayMillis(
        targetTime: LocalTime,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long = ReminderScheduleCoordinator.computeNextLocalDelayMillis(targetTime, now)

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

        val enqueued = ReminderScheduleCoordinator.syncExternal(
            context = appContext,
            uniqueWorkName = UNIQUE_WORK_NAME,
            shouldReplace = shouldReplace
        ) { generation ->
            OneTimeWorkRequestBuilder<DailyMorningReminderWorker>()
                .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            prefs.edit { putString(KEY_LAST_SCHEDULED_TIME, normalizedTime) }
        }
    }

    internal fun enqueueNextOccurrence(
        context: Context,
        timeStr: String,
        inputData: androidx.work.Data,
        now: ZonedDateTime = ZonedDateTime.now().plusMinutes(1)
    ): Boolean {
        val targetTime = parseMorningTime(timeStr)
        val delayMillis = computeInitialDelayMillis(targetTime, now)
        val normalizedTime = "${toStorageTime(targetTime.hour, targetTime.minute)}_${now.zone.id}"
        val enqueued = ReminderScheduleCoordinator.enqueueNextAfterCompletion(
            context = context,
            uniqueWorkName = UNIQUE_WORK_NAME,
            inputData = inputData
        ) { generation ->
            OneTimeWorkRequestBuilder<DailyMorningReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit { putString(KEY_LAST_SCHEDULED_TIME, normalizedTime) }
        }
        return enqueued
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { remove(KEY_LAST_SCHEDULED_TIME) }
        ReminderScheduleCoordinator.cancelAndInvalidate(appContext, UNIQUE_WORK_NAME)
    }
}
