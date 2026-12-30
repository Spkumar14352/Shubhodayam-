package com.example.services

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Independently configurable daily Horoscope (Rasi Phalalu) WorkManager worker.
 * Default schedule: 7:00 AM local time. Deduplicated once per calendar day via
 * [ReminderScheduleCoordinator.dailyHoroscopeEventKey].
 */
class DailyHoroscopeReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            if (ReminderScheduleCoordinator.isStaleGeneration(
                    applicationContext,
                    DailyHoroscopeReminderScheduler.UNIQUE_WORK_NAME,
                    inputData
                )
            ) {
                return@withContext ListenableWorker.Result.success()
            }

            val prefs = UserPreferencesRepository(applicationContext).userPreferences.value
            if (!prefs.notificationsEnabled || !prefs.dailyHoroscopeNotificationEnabled) {
                DailyHoroscopeReminderScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val eventKey = ReminderScheduleCoordinator.dailyHoroscopeEventKey(today)
            if (ReminderScheduleCoordinator.tryClaimEventDelivery(applicationContext, eventKey)) {
                val posted = LocalNotificationScheduler(applicationContext).showDailyHoroscopeNotification(
                    rasi = prefs.selectedRasi,
                    language = prefs.language
                )
                if (posted) {
                    ReminderScheduleCoordinator.markEventDelivered(applicationContext, eventKey, today)
                } else {
                    ReminderScheduleCoordinator.releaseEventClaim(eventKey)
                }
            }

            DailyHoroscopeReminderScheduler.enqueueNextOccurrence(
                context = applicationContext,
                timeStr = prefs.dailyHoroscopeNotificationTime,
                inputData = inputData,
                now = ZonedDateTime.now().plusMinutes(1)
            )
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post daily horoscope notification", e)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "DailyHoroscopeWorker"
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}

object DailyHoroscopeReminderScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_daily_horoscope_reminder"
    const val WORK_TAG = "daily_horoscope_reminder"
    private const val KEY_LAST_SCHEDULED_TIME = "last_scheduled_horoscope_time"
    val DEFAULT_TIME: LocalTime = LocalTime.of(7, 0)

    fun parseTime(timeStr: String): LocalTime {
        val parts = timeStr.trim().split(":")
        if (parts.size != 2) return DEFAULT_TIME
        val hour = parts[0].toIntOrNull() ?: return DEFAULT_TIME
        val minute = parts[1].toIntOrNull() ?: return DEFAULT_TIME
        return if (hour in 0..23 && minute in 0..59) LocalTime.of(hour, minute) else DEFAULT_TIME
    }

    fun formatDisplayTime(timeStr: String): String {
        val t = parseTime(timeStr)
        return DailyMorningReminderScheduler.formatDisplayTime(
            DailyMorningReminderScheduler.toStorageTime(t.hour, t.minute)
        )
    }

    fun syncSchedule(
        context: Context,
        notificationsEnabled: Boolean,
        horoscopeEnabled: Boolean,
        timeStr: String,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now()
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)

        if (!notificationsEnabled || !horoscopeEnabled) {
            cancel(appContext)
            return
        }

        val targetTime = parseTime(timeStr)
        val normalized = "${DailyMorningReminderScheduler.toStorageTime(targetTime.hour, targetTime.minute)}_${now.zone.id}"
        val shouldReplace = forceReplace || prefs.getString(KEY_LAST_SCHEDULED_TIME, null) != normalized
        val delayMillis = ReminderScheduleCoordinator.computeNextLocalDelayMillis(targetTime, now)

        val enqueued = ReminderScheduleCoordinator.syncExternal(
            context = appContext,
            uniqueWorkName = UNIQUE_WORK_NAME,
            shouldReplace = shouldReplace
        ) { generation ->
            OneTimeWorkRequestBuilder<DailyHoroscopeReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            prefs.edit { putString(KEY_LAST_SCHEDULED_TIME, normalized) }
        }
    }

    internal fun enqueueNextOccurrence(
        context: Context,
        timeStr: String,
        inputData: Data,
        now: ZonedDateTime = ZonedDateTime.now().plusMinutes(1)
    ): Boolean {
        val targetTime = parseTime(timeStr)
        val delayMillis = ReminderScheduleCoordinator.computeNextLocalDelayMillis(targetTime, now)
        val normalized = "${DailyMorningReminderScheduler.toStorageTime(targetTime.hour, targetTime.minute)}_${now.zone.id}"
        val enqueued = ReminderScheduleCoordinator.enqueueNextAfterCompletion(
            context = context,
            uniqueWorkName = UNIQUE_WORK_NAME,
            inputData = inputData
        ) { generation ->
            OneTimeWorkRequestBuilder<DailyHoroscopeReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            context.applicationContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
                .edit { putString(KEY_LAST_SCHEDULED_TIME, normalized) }
        }
        return enqueued
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit { remove(KEY_LAST_SCHEDULED_TIME) }
        ReminderScheduleCoordinator.cancelAndInvalidate(appContext, UNIQUE_WORK_NAME)
    }
}
