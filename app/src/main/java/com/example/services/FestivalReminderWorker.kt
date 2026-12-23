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
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.Language
import com.example.data.phase4c.NotificationDeliveryStatus
import com.example.data.phase4c.ReminderExecutionRecord
import com.example.data.repository.ReminderCenterRepository
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Self-rescheduling daily evening WorkManager job that notifies the user for every major festival
 * occurring tomorrow (advanceOffsetDays = 1) using the shared cross-worker festival delivery
 * ledger so multiple festivals on the same day are never suppressed and duplicate alerts across
 * legacy, Phase 4B, and Phase 4C workers are prevented.
 */
class FestivalReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            if (ReminderScheduleCoordinator.isStaleGeneration(
                    applicationContext,
                    FestivalReminderScheduler.UNIQUE_WORK_NAME,
                    inputData
                )
            ) {
                return@withContext ListenableWorker.Result.success()
            }

            val prefs = UserPreferencesRepository(applicationContext).userPreferences.value
            if (!prefs.notificationsEnabled || !prefs.festivalReminderEnabled) {
                FestivalReminderScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val tomorrow = today.plusDays(1)
            val targetDateKey = tomorrow.toString()
            val notifier = LocalNotificationScheduler(applicationContext)
            val centerRepo = ReminderCenterRepository(applicationContext)

            if (!notifier.areNotificationsAllowed()) {
                centerRepo.recordExecution(
                    ReminderExecutionRecord(
                        type = "FESTIVAL",
                        targetDate = targetDateKey,
                        status = NotificationDeliveryStatus.SKIPPED_PERMISSION,
                        summary = "OS notifications disabled"
                    )
                )
            } else {
                val tomorrowMajors = FestivalCalendar.on(
                    applicationContext,
                    tomorrow,
                    prefs.selectedCity.latitude,
                    prefs.selectedCity.longitude
                ).filter { it.isMajor }

                val isTelugu = prefs.language == Language.TELUGU
                for (fest in tomorrowMajors) {
                    if (!ReminderScheduleCoordinator.tryClaimFestivalDelivery(
                            applicationContext,
                            fest.baseId,
                            tomorrow,
                            ADVANCE_OFFSET_EVE,
                            today
                        )
                    ) {
                        continue
                    }
                    val title = if (isTelugu) {
                        "రేపు విశేష పర్వదినం: ${fest.nameTe}"
                    } else {
                        "Tomorrow's Festival: ${fest.nameEn}"
                    }
                    val text = if (isTelugu) {
                        "${fest.tithiTe} • ${fest.descriptionTe.take(120)}"
                    } else {
                        "${fest.tithiEn} • ${fest.descriptionEn.take(120)}"
                    }
                    val notifId = 1300 + (fest.baseId.hashCode() and 0x7FFFFFFF) % 190
                    val posted = notifier.showPhase4BSpiritualReminder(
                        notificationId = notifId,
                        title = title,
                        body = text,
                        destination = LocalNotificationScheduler.DEST_FESTIVALS,
                        eventDate = targetDateKey
                    )
                    if (posted) {
                        ReminderScheduleCoordinator.markFestivalDelivered(
                            applicationContext,
                            fest.baseId,
                            tomorrow,
                            ADVANCE_OFFSET_EVE,
                            today
                        )
                        // Maintain legacy key for visibility/backward diagnostics.
                        applicationContext.getSharedPreferences(
                            DailyMorningReminderScheduler.PREFS_NAME,
                            Context.MODE_PRIVATE
                        ).edit { putString(KEY_LAST_POSTED_FESTIVAL_TARGET_DATE, targetDateKey) }
                        centerRepo.recordExecution(
                            ReminderExecutionRecord(
                                type = "FESTIVAL",
                                targetDate = targetDateKey,
                                status = NotificationDeliveryStatus.POSTED,
                                summary = fest.nameEn
                            )
                        )
                    } else {
                        ReminderScheduleCoordinator.releaseFestivalClaim(
                            fest.baseId,
                            tomorrow,
                            ADVANCE_OFFSET_EVE
                        )
                    }
                }
            }

            FestivalReminderScheduler.enqueueNextOccurrence(
                context = applicationContext,
                cityId = prefs.selectedCity.id,
                inputData = inputData,
                now = ZonedDateTime.now().plusMinutes(1)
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
        const val ADVANCE_OFFSET_EVE = 1
        const val KEY_LAST_POSTED_FESTIVAL_TARGET_DATE = "last_posted_festival_target_date"
    }
}

object FestivalReminderScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_festival_eve_reminder"
    const val WORK_TAG = "festival_reminder"

    private const val KEY_LAST_SCHEDULED = "last_scheduled_festival_active"
    private const val KEY_LAST_SIGNATURE = "last_scheduled_festival_signature"
    private val DEFAULT_EVENING_TIME: LocalTime = LocalTime.of(18, 30)

    fun computeInitialDelayMillis(
        targetTime: LocalTime = DEFAULT_EVENING_TIME,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long = ReminderScheduleCoordinator.computeNextLocalDelayMillis(targetTime, now)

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

        val enqueued = ReminderScheduleCoordinator.syncExternal(
            context = appContext,
            uniqueWorkName = UNIQUE_WORK_NAME,
            shouldReplace = shouldReplace
        ) { generation ->
            OneTimeWorkRequestBuilder<FestivalReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            prefs.edit {
                putBoolean(KEY_LAST_SCHEDULED, true)
                putString(KEY_LAST_SIGNATURE, sig)
            }
        }
    }

    internal fun enqueueNextOccurrence(
        context: Context,
        cityId: String?,
        inputData: Data,
        now: ZonedDateTime = ZonedDateTime.now().plusMinutes(1)
    ): Boolean {
        val delayMillis = computeInitialDelayMillis(DEFAULT_EVENING_TIME, now)
        val sig = "${cityId ?: "default"}_${now.zone.id}_true"
        val enqueued = ReminderScheduleCoordinator.enqueueNextAfterCompletion(
            context = context,
            uniqueWorkName = UNIQUE_WORK_NAME,
            inputData = inputData
        ) { generation ->
            OneTimeWorkRequestBuilder<FestivalReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            context.applicationContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
                .edit {
                    putBoolean(KEY_LAST_SCHEDULED, true)
                    putString(KEY_LAST_SIGNATURE, sig)
                }
        }
        return enqueued
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                remove(KEY_LAST_SCHEDULED)
                remove(KEY_LAST_SIGNATURE)
            }
        ReminderScheduleCoordinator.cancelAndInvalidate(appContext, UNIQUE_WORK_NAME)
    }
}
