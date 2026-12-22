package com.example.services

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that flushes encrypted locally queued AI content reports
 * when network connectivity is available, using exponential backoff and idempotency keys.
 */
class AiReportSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result {
        return try {
            val outcome = AiReportService(applicationContext).flushPendingReports()
            if (outcome.remainingPending > 0 && !outcome.skippedUnconfigured) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.success()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "AI report sync failed (${e.javaClass.simpleName})") }
            if (runAttemptCount < MAX_WORKER_RETRIES) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "AiReportSyncWorker"
        private const val MAX_WORKER_RETRIES = 5
    }
}

/**
 * Schedules constrained, exponentially backed-off background sync for queued AI content reports.
 */
object AiReportSyncScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_ai_report_sync"
    const val WORK_TAG = "ai_report_sync"
    private const val TAG = "AiReportSyncScheduler"

    fun enqueue(context: Context) {
        val appContext = context.applicationContext
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<AiReportSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(WORK_TAG)
            .build()

        try {
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (e: IllegalStateException) {
            runCatching { Log.w(TAG, "WorkManager not initialized; skipping report sync enqueue", e) }
        }
    }

    fun syncIfPending(context: Context) {
        val appContext = context.applicationContext
        if (runCatching { AiReportService(appContext).hasPendingReports() }.getOrDefault(false)) {
            enqueue(appContext)
        }
    }
}
