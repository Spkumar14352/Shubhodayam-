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
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Self-rescheduling daily evening WorkManager job that notifies the user only if tomorrow is a
 * major festival for their configured city and language. Avoids fixed 24-hour periodic drift
 * across DST and timezone changes.
 */
class FestivalReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            val prefs = UserPreferencesRepository(applicationContext).userPreferences.value
            if (!prefs.notificationsEnabled || !prefs.festivalReminderEnabled) {
                FestivalReminderScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val targetDateKey = today.plusDays(1).toString()
            val schedulerPrefs = applicationContext.getSharedPreferences(
                DailyMorningReminderScheduler.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            if (schedulerPrefs.getString(KEY_LAST_POSTED_FESTIVAL_TARGET_DATE, null) != targetDateKey) {
                val notifier = LocalNotificationScheduler(applicationContext)
                val centerRepo = com.example.data.repository.ReminderCenterRepository(applicationContext)
                if (!notifier.areNotificationsAllowed()) {
                    centerRepo.recordExecution(
                        com.example.data.phase4c.ReminderExecutionRecord(
                            type = "FESTIVAL",
                            targetDate = targetDateKey,
                            status = com.example.data.phase4c.NotificationDeliveryStatus.SKIPPED_PERMISSION,
                            summary = "OS notifications disabled"
                        )
                    )
                } else {
                    val posted = notifier.showUpcomingFestivalNotification(
                        language = prefs.language,
                        city = prefs.selectedCity,
                        onlyIfTomorrowMajor = true,
                        today = today
                    )
                    if (posted) {
                        schedulerPrefs.edit { putString(KEY_LAST_POSTED_FESTIVAL_TARGET_DATE, targetDateKey) }
                        centerRepo.recordExecution(
                            com.example.data.phase4c.ReminderExecutionRecord(
                                type = "FESTIVAL",
                                targetDate = targetDateKey,
                                status = com.example.data.phase4c.NotificationDeliveryStatus.POSTED,
                                summary = prefs.selectedCity.nameEn
                            )
                        )
                    }
                }
            }

            // Reschedule for next local evening target time to eliminate 24h periodic drift.
            FestivalReminderScheduler.syncSchedule(
                context = applicationContext,
                notificationsEnabled = true,
                festivalEnabled = true,
                forceReplace = true,
                now = ZonedDateTime.now().plusMinutes(1),
                cityId = prefs.selectedCity.id
            )
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to evaluate upcoming festival notification", e)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "FestivalReminderWorker"
        private const val MAX_RETRY_ATTEMPTS = 3
        const val KEY_LAST_POSTED_FESTIVAL_TARGET_DATE = "last_posted_festival_target_date"
    }
}

object FestivalReminderScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_festival_eve_reminder"
    const val WORK_TAG = "festival_reminder"

    private const val TAG = "FestivalScheduler"
    private const val KEY_LAST_SCHEDULED = "last_scheduled_festival_active"
    private const val KEY_LAST_SIGNATURE = "last_scheduled_festival_signature"
    private val DEFAULT_EVENING_TIME: LocalTime = LocalTime.of(18, 30)

    fun computeInitialDelayMillis(
        targetTime: LocalTime = DEFAULT_EVENING_TIME,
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
        festivalEnabled: Boolean,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now(),
        cityId: String? = null
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)

        if (!notificationsEnabled || !festivalEnabled) {
            cancel(appContext)
            return
        }

        val sig = "${cityId ?: "default"}_${now.zone.id}_$festivalEnabled"
        val lastSig = prefs.getString(KEY_LAST_SIGNATURE, null)
        val wasActive = prefs.getBoolean(KEY_LAST_SCHEDULED, false)
        val shouldReplace = forceReplace || !wasActive || lastSig != sig
        val delayMillis = computeInitialDelayMillis(DEFAULT_EVENING_TIME, now)

        val request = OneTimeWorkRequestBuilder<FestivalReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .addTag(WORK_TAG)
            .build()

        val policy = if (shouldReplace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP

        try {
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                policy,
                request
            )
            prefs.edit {
                putBoolean(KEY_LAST_SCHEDULED, true)
                putString(KEY_LAST_SIGNATURE, sig)
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager not initialized; skipping festival schedule", e)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                remove(KEY_LAST_SCHEDULED)
                remove(KEY_LAST_SIGNATURE)
            }
        try {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager not initialized; skipping festival cancel", e)
        }
    }
}
