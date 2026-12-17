package com.example.widget

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Refreshes active Panchangam home-screen widgets automatically across midnight and on a
 * battery-friendly periodic fallback cadence without requiring daily app opens.
 */
class WidgetRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            if (!WidgetUpdater.hasPlacedWidgets(applicationContext)) {
                WidgetRefreshScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }
            WidgetUpdater.computeAndSaveForCurrentPrefs(applicationContext)
            WidgetUpdater.refresh(applicationContext)
            WidgetRefreshScheduler.scheduleNextMidnight(applicationContext)
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Widget refresh worker failed: ${e.javaClass.simpleName}")
            ListenableWorker.Result.retry()
        }
    }

    companion object {
        private const val TAG = "WidgetRefreshWorker"
    }
}

object WidgetRefreshScheduler {
    const val MIDNIGHT_WORK_NAME = "shubhodaya_widget_midnight_refresh"
    const val PERIODIC_WORK_NAME = "shubhodaya_widget_periodic_refresh"
    private const val TAG = "WidgetRefreshScheduler"

    fun computeNextMidnightDelayMillis(now: ZonedDateTime = ZonedDateTime.now()): Long {
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusSeconds(5)
        return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
    }

    fun sync(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val appContext = context.applicationContext
        if (!WidgetUpdater.hasPlacedWidgets(appContext)) {
            cancel(appContext)
            return
        }
        scheduleNextMidnight(appContext, now)
        try {
            val periodic = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodic
            )
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager not initialized; skipping periodic widget schedule", e)
        }
    }

    fun scheduleNextMidnight(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val appContext = context.applicationContext
        val delayMs = computeNextMidnightDelayMillis(now)
        try {
            val midnightWork = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                MIDNIGHT_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                midnightWork
            )
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager not initialized; skipping midnight widget schedule", e)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        try {
            val wm = WorkManager.getInstance(appContext)
            wm.cancelUniqueWork(MIDNIGHT_WORK_NAME)
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager not initialized; skipping widget cancellation", e)
        }
    }
}
