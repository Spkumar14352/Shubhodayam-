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
import com.example.data.model.Language
import com.example.data.model.RssArticle
import com.example.data.repository.NewsLoadResult
import com.example.data.repository.NewsRepository
import com.example.data.repository.NewsSourceType
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Pure filter ensuring daily news digest notifications ONLY use verified, recent headlines
 * (never sample fallback, never stale >24h cache, never blank or invalid links).
 */
object NewsDigestSelector {
    const val MAX_ARTICLE_AGE_MS = 24L * 60L * 60L * 1000L
    const val MAX_FUTURE_SKEW_MS = 15L * 60L * 1000L

    fun selectVerifiedRecentHeadlines(
        results: List<NewsLoadResult>,
        nowEpochMs: Long,
        maxCount: Int = 3
    ): List<RssArticle> {
        val verified = mutableListOf<RssArticle>()
        for (result in results) {
            // Strictly reject sample/demo fallback articles.
            if (result.sourceType == NewsSourceType.SAMPLE_FALLBACK) continue
            // Reject cached snapshots older than 24h when offline.
            if (result.lastUpdatedMillis > 0L && (nowEpochMs - result.lastUpdatedMillis) > MAX_ARTICLE_AGE_MS) {
                continue
            }
            for (article in result.articles) {
                val title = article.title.trim()
                if (title.isBlank()) continue
                if (NewsRepository.sanitizeHttpUrl(article.link) == null) continue
                val age = nowEpochMs - article.timestamp
                if (article.timestamp <= 0L || age > MAX_ARTICLE_AGE_MS || age < -MAX_FUTURE_SKEW_MS) {
                    continue
                }
                verified.add(article.copy(title = title))
            }
        }
        return verified
            .sortedByDescending { it.timestamp }
            .distinctBy { article ->
                val normLink = article.link.trim().lowercase(Locale.ROOT).substringBefore('#')
                val normTitle = article.title.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
                normLink.ifBlank { normTitle }
            }
            .take(maxCount)
    }
}

/**
 * Daily News Digest WorkManager worker.
 * Default schedule: 8:00 AM local time. Reuses [NewsRepository] and posts ONLY when verified,
 * recent headlines exist. When offline or feeds return fallback data, skips silently without
 * posting fake news and safely chains the next day's run.
 */
class DailyNewsDigestWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.IO) {
        try {
            if (ReminderScheduleCoordinator.isStaleGeneration(
                    applicationContext,
                    DailyNewsDigestScheduler.UNIQUE_WORK_NAME,
                    inputData
                )
            ) {
                return@withContext ListenableWorker.Result.success()
            }

            val prefs = UserPreferencesRepository(applicationContext).userPreferences.value
            if (!prefs.notificationsEnabled || !prefs.dailyNewsDigestEnabled) {
                DailyNewsDigestScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val eventKey = ReminderScheduleCoordinator.dailyNewsDigestEventKey(today)
            if (ReminderScheduleCoordinator.tryClaimEventDelivery(applicationContext, eventKey)) {
                val newsRepo = NewsRepository(applicationContext)
                val primaryCategory = if (prefs.language == Language.TELUGU) "Telugu" else "India"
                val secondaryCategory = if (prefs.language == Language.TELUGU) "India" else "Telugu"

                val primaryResult = newsRepo.loadNewsForCategory(primaryCategory, forceRefresh = false)
                val nowMs = System.currentTimeMillis()
                var headlines = NewsDigestSelector.selectVerifiedRecentHeadlines(
                    results = listOf(primaryResult),
                    nowEpochMs = nowMs
                )
                if (headlines.size < 2) {
                    val secondaryResult = newsRepo.loadNewsForCategory(secondaryCategory, forceRefresh = false)
                    headlines = NewsDigestSelector.selectVerifiedRecentHeadlines(
                        results = listOf(primaryResult, secondaryResult),
                        nowEpochMs = nowMs
                    )
                }

                if (headlines.isNotEmpty()) {
                    val posted = LocalNotificationScheduler(applicationContext).showDailyNewsDigestNotification(
                        articles = headlines,
                        language = prefs.language
                    )
                    if (posted) {
                        ReminderScheduleCoordinator.markEventDelivered(applicationContext, eventKey, today)
                    } else {
                        ReminderScheduleCoordinator.releaseEventClaim(eventKey)
                    }
                } else {
                    ReminderScheduleCoordinator.releaseEventClaim(eventKey)
                }
            }

            DailyNewsDigestScheduler.enqueueNextOccurrence(
                context = applicationContext,
                timeStr = prefs.dailyNewsDigestTime,
                inputData = inputData,
                now = ZonedDateTime.now().plusMinutes(1)
            )
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to run daily news digest worker", e)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "DailyNewsDigestWorker"
        private const val MAX_RETRY_ATTEMPTS = 2
    }
}

object DailyNewsDigestScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_daily_news_digest"
    const val WORK_TAG = "daily_news_digest"
    private const val KEY_LAST_SCHEDULED_TIME = "last_scheduled_news_digest_time"
    val DEFAULT_TIME: LocalTime = LocalTime.of(8, 0)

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
        newsDigestEnabled: Boolean,
        timeStr: String,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now()
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)

        if (!notificationsEnabled || !newsDigestEnabled) {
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
            OneTimeWorkRequestBuilder<DailyNewsDigestWorker>()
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
            OneTimeWorkRequestBuilder<DailyNewsDigestWorker>()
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
