package com.example.services

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AstronomyEngine
import com.example.data.model.City
import com.example.data.model.PanchangProvider
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that notifies the user 15 minutes before Rahu Kalam begins
 * for their configured city and language, then schedules tomorrow's Rahu Kalam window.
 */
class RahuKalamReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            val prefs = UserPreferencesRepository(applicationContext).userPreferences.value
            if (!prefs.notificationsEnabled || !prefs.rahuKalamReminderEnabled) {
                RahuKalamReminderScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val schedulerPrefs = applicationContext.getSharedPreferences(
                DailyMorningReminderScheduler.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val todayKey = today.toString()
            if (schedulerPrefs.getString(KEY_LAST_POSTED_RAHU_DATE, null) != todayKey) {
                val panchang = PanchangProvider.getPanchangForDate(today, prefs.selectedCity)
                val posted = LocalNotificationScheduler(applicationContext).showRahuKalamReminder(
                    panchang = panchang,
                    language = prefs.language
                )
                if (posted) {
                    schedulerPrefs.edit().putString(KEY_LAST_POSTED_RAHU_DATE, todayKey).apply()
                }
            }

            // Schedule tomorrow's weekday/sunrise-specific Rahu Kalam alert.
            RahuKalamReminderScheduler.syncSchedule(
                context = applicationContext,
                notificationsEnabled = true,
                rahuEnabled = true,
                city = prefs.selectedCity,
                forceReplace = true,
                now = ZonedDateTime.now().plusMinutes(20)
            )
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post Rahu Kalam notification", e)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "RahuKalamWorker"
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val KEY_LAST_POSTED_RAHU_DATE = "last_posted_rahu_date"
    }
}

object RahuKalamReminderScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_rahu_kalam_reminder"
    const val WORK_TAG = "rahu_kalam_reminder"

    private const val TAG = "RahuKalamScheduler"
    private const val KEY_LAST_CITY_ID = "last_scheduled_rahu_city"
    private const val KEY_LAST_DATE = "last_scheduled_rahu_date"
    private const val LEAD_MINUTES = 15L

    /**
     * Computes milliseconds until 15 minutes before the next upcoming Rahu Kalam window
     * for [city] (today if not yet passed, otherwise tomorrow).
     */
    fun computeNextDelayMillis(
        city: City,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val today = now.toLocalDate()
        val todayPanchang = AstronomyEngine.calculatePanchang(today, city.latitude, city.longitude)
        val todayAlert = today.atTime(todayPanchang.rahuKalam.startTime)
            .minusMinutes(LEAD_MINUTES)
            .atZone(now.zone)

        val nextTarget = if (todayAlert.isAfter(now)) {
            todayAlert
        } else {
            val tomorrow = today.plusDays(1)
            val tomorrowPanchang = AstronomyEngine.calculatePanchang(tomorrow, city.latitude, city.longitude)
            tomorrow.atTime(tomorrowPanchang.rahuKalam.startTime)
                .minusMinutes(LEAD_MINUTES)
                .atZone(now.zone)
        }
        return Duration.between(now, nextTarget).toMillis().coerceAtLeast(1_000L)
    }

    fun syncSchedule(
        context: Context,
        notificationsEnabled: Boolean,
        rahuEnabled: Boolean,
        city: City,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now()
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)

        if (!notificationsEnabled || !rahuEnabled) {
            cancel(appContext)
            return
        }

        val todayStr = now.toLocalDate().toString()
        val lastCity = prefs.getString(KEY_LAST_CITY_ID, null)
        val lastDate = prefs.getString(KEY_LAST_DATE, null)
        val shouldReplace = forceReplace || lastCity != city.id || lastDate != todayStr

        val delayMillis = computeNextDelayMillis(city, now)
        val request = OneTimeWorkRequestBuilder<RahuKalamReminderWorker>()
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
            prefs.edit()
                .putString(KEY_LAST_CITY_ID, city.id)
                .putString(KEY_LAST_DATE, todayStr)
                .apply()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager not initialized; skipping Rahu Kalam schedule", e)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_CITY_ID)
            .remove(KEY_LAST_DATE)
            .apply()
        try {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager not initialized; skipping Rahu Kalam cancel", e)
        }
    }
}
