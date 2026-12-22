package com.example.services

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.Language
import com.example.data.phase4c.EventRecurrencePolicy
import com.example.data.phase4c.NotificationDeliveryStatus
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.ReminderExecutionRecord
import com.example.data.repository.FamilyAndEventsRepository
import com.example.data.repository.ReminderCenterRepository
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Opt-in daily WorkManager worker evaluating Phase 4C personal event reminders
 * (birthdays, anniversaries, family occasions, personal poojas, custom reminders)
 * and individual user-subscribed festival alerts.
 *
 * Uses zero exact-alarm permissions. Deduplicates per occurrence date and records
 * honest OS delivery outcomes in [ReminderCenterRepository].
 */
class Phase4CReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            val userPrefs = UserPreferencesRepository(applicationContext).userPreferences.value
            val centerRepo = ReminderCenterRepository(applicationContext)
            val center = centerRepo.state.value
            val familyRepo = FamilyAndEventsRepository(applicationContext)
            val events = familyRepo.state.value.events
            val profilesById = familyRepo.state.value.profiles.associateBy { it.id }

            if (!userPrefs.notificationsEnabled ||
                !Phase4CReminderScheduler.shouldRun(
                    personalEventsEnabled = center.personalEventRemindersEnabled,
                    events = events,
                    subscribedFestivalIds = center.subscribedFestivalBaseIds
                )
            ) {
                Phase4CReminderScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val todayKey = today.toString()
            val notifier = LocalNotificationScheduler(applicationContext)

            if (!notifier.areNotificationsAllowed()) {
                centerRepo.recordExecution(
                    ReminderExecutionRecord(
                        type = "PERSONAL_EVENT",
                        targetDate = todayKey,
                        status = NotificationDeliveryStatus.SKIPPED_PERMISSION,
                        summary = "OS notifications disabled"
                    )
                )
                return@withContext ListenableWorker.Result.success()
            }

            val schedulerPrefs = applicationContext.getSharedPreferences(
                Phase4CReminderScheduler.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val sentKeys = schedulerPrefs.getStringSet(KEY_SENT_KEYS, emptySet()).orEmpty().toMutableSet()
            // Keep dedup set compact by pruning keys older than today minus 7 days.
            val pruneBefore = today.minusDays(7).toString()
            sentKeys.removeAll { entry ->
                val datePart = entry.substringAfterLast('|', "")
                datePart.isNotEmpty() && datePart < pruneBefore
            }

            val isTelugu = userPrefs.language == Language.TELUGU

            // 1. Personal Events (including advanceOffsetDays)
            if (center.personalEventRemindersEnabled) {
                for (event in events) {
                    if (!event.enabled || !event.reminderEnabled) continue
                    val linkedProfile = event.linkedProfileId?.let { profilesById[it] }
                    if (linkedProfile != null && !linkedProfile.remindersEnabled) continue

                    val targetDate = today.plusDays(event.advanceOffsetDays.toLong().coerceIn(0L, 30L))
                    if (!EventRecurrencePolicy.occursOn(event, targetDate)) continue

                    val dedupKey = "evt|${event.id}|$targetDate"
                    if (dedupKey in sentKeys) continue

                    val whenLabel = when {
                        event.advanceOffsetDays == 0 -> if (isTelugu) "ఈరోజు" else "Today"
                        event.advanceOffsetDays == 1 -> if (isTelugu) "రేపు" else "Tomorrow"
                        else -> if (isTelugu) "మరో ${event.advanceOffsetDays} రోజుల్లో" else "In ${event.advanceOffsetDays} days"
                    }
                    val catLabel = event.category.label(userPrefs.language)
                    val title = "$whenLabel: ${event.title}"
                    val body = buildString {
                        append(catLabel)
                        if (linkedProfile != null) append(" • ${linkedProfile.displayName}")
                        if (!event.eventTime.isNullOrBlank()) append(" • ${event.eventTime}")
                    }
                    val posted = notifier.showPersonalEventReminder(
                        stableNotificationId = event.stableNotificationId(LocalNotificationScheduler.NOTIFICATION_PERSONAL_EVENT_BASE_ID),
                        title = title,
                        body = body,
                        eventId = event.id,
                        eventDate = targetDate.toString()
                    )
                    if (posted) {
                        sentKeys.add(dedupKey)
                        centerRepo.recordExecution(
                            ReminderExecutionRecord(
                                type = "PERSONAL_EVENT",
                                targetDate = targetDate.toString(),
                                status = NotificationDeliveryStatus.POSTED,
                                summary = event.title
                            )
                        )
                    }
                }
            }

            // 2. Individual subscribed festivals (skips ones already handled by legacy FestivalReminderWorker)
            if (center.subscribedFestivalBaseIds.isNotEmpty()) {
                val legacyPrefs = applicationContext.getSharedPreferences(
                    DailyMorningReminderScheduler.PREFS_NAME,
                    Context.MODE_PRIVATE
                )
                val legacyTomorrowTarget = legacyPrefs.getString(
                    FestivalReminderWorker.KEY_LAST_POSTED_FESTIVAL_TARGET_DATE,
                    null
                )
                val checkDates = listOf(today, today.plusDays(1))
                for (date in checkDates) {
                    val fests = FestivalCalendar.on(
                        applicationContext,
                        date,
                        userPrefs.selectedCity.latitude,
                        userPrefs.selectedCity.longitude
                    ).filter { it.baseId in center.subscribedFestivalBaseIds }

                    for (fest in fests) {
                        // Avoid duplicate if legacy festival-eve worker already posted tomorrow's major festival.
                        if (date == today.plusDays(1) && fest.isMajor && legacyTomorrowTarget == date.toString()) {
                            continue
                        }
                        val dedupKey = "fest_sub|${fest.baseId}|$date"
                        if (dedupKey in sentKeys) continue

                        val isTomorrow = date == today.plusDays(1)
                        val title = if (isTelugu) {
                            if (isTomorrow) "రేపు (మీరు ఎంచుకున్నది): ${fest.nameTe}" else "ఈరోజు: ${fest.nameTe}"
                        } else {
                            if (isTomorrow) "Tomorrow (Subscribed): ${fest.nameEn}" else "Today (Subscribed): ${fest.nameEn}"
                        }
                        val body = if (isTelugu) fest.tithiTe else fest.tithiEn
                        val notifId = 1500 + (fest.baseId.hashCode() and 0x7FFFFFFF) % 400
                        val posted = notifier.showPhase4BSpiritualReminder(
                            notificationId = notifId,
                            title = title,
                            body = body,
                            destination = LocalNotificationScheduler.DEST_CALENDAR,
                            eventDate = date.toString()
                        )
                        if (posted) {
                            sentKeys.add(dedupKey)
                            centerRepo.recordExecution(
                                ReminderExecutionRecord(
                                    type = "FESTIVAL_SUB",
                                    targetDate = date.toString(),
                                    status = NotificationDeliveryStatus.POSTED,
                                    summary = fest.nameEn
                                )
                            )
                        }
                    }
                }
            }

            schedulerPrefs.edit().putStringSet(KEY_SENT_KEYS, sentKeys).apply()
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Phase 4C reminder worker failed", e)
            if (runAttemptCount < 2) ListenableWorker.Result.retry() else ListenableWorker.Result.failure()
        }
    }

    companion object {
        private const val TAG = "Phase4CReminderWorker"
        private const val KEY_SENT_KEYS = "p4c_sent_dedup_keys"
    }
}

object Phase4CReminderScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_phase4c_personal_reminders"
    const val WORK_TAG = "phase4c_personal_reminder"
    internal const val PREFS_NAME = "shubhodaya_phase4c_scheduler"
    private const val KEY_LAST_SIGNATURE = "p4c_last_schedule_signature"

    fun shouldRun(
        personalEventsEnabled: Boolean,
        events: List<PersonalEvent>,
        subscribedFestivalIds: Set<String>
    ): Boolean {
        val hasActiveEventReminder = personalEventsEnabled && events.any { it.enabled && it.reminderEnabled }
        return hasActiveEventReminder || subscribedFestivalIds.isNotEmpty()
    }

    fun computeSignature(
        timeStr: String,
        zoneId: String,
        cityId: String?,
        shouldRun: Boolean
    ): String = "${timeStr}_${zoneId}_${cityId ?: "default"}_$shouldRun"

    fun computeInitialDelayMillis(
        timeStr: String,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val targetTime = DailyMorningReminderScheduler.parseMorningTime(timeStr)
        var nextRun = now.toLocalDate().atTime(targetTime).atZone(now.zone)
        if (!nextRun.isAfter(now)) {
            nextRun = now.toLocalDate().plusDays(1).atTime(targetTime).atZone(now.zone)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(1_000L)
    }

    fun syncSchedule(
        context: Context,
        notificationsEnabled: Boolean,
        personalEventsEnabled: Boolean,
        reminderTime: String,
        events: List<PersonalEvent>,
        subscribedFestivalIds: Set<String>,
        cityId: String? = null,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now()
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val active = notificationsEnabled && shouldRun(personalEventsEnabled, events, subscribedFestivalIds)
        if (!active) {
            cancel(appContext)
            return
        }

        val sig = computeSignature(reminderTime, now.zone.id, cityId, true)
        val lastSig = prefs.getString(KEY_LAST_SIGNATURE, null)
        val shouldReplace = forceReplace || lastSig != sig
        val delayMs = computeInitialDelayMillis(reminderTime, now)

        val request = PeriodicWorkRequestBuilder<Phase4CReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .addTag(WORK_TAG)
            .build()

        val policy = if (shouldReplace) {
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }

        try {
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                policy,
                request
            )
            prefs.edit().putString(KEY_LAST_SIGNATURE, sig).apply()
        } catch (e: IllegalStateException) {
            Log.w("Phase4CScheduler", "WorkManager unavailable", e)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_SIGNATURE)
            .apply()
        try {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        } catch (e: IllegalStateException) {
            Log.w("Phase4CScheduler", "WorkManager unavailable", e)
        }
    }
}
