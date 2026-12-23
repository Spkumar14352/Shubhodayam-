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
 * Opt-in self-rescheduling daily WorkManager worker evaluating Phase 4C personal event reminders
 * (birthdays, anniversaries, family occasions, personal poojas, custom reminders)
 * and individual user-subscribed festival alerts.
 *
 * Uses zero exact-alarm permissions. Deduplicates per occurrence date AND advance offset so an
 * advance-day reminder never suppresses the same-day reminder. Avoids duplicate festival alerts
 * across legacy FestivalReminderWorker and Phase4BReminderWorker. Recalculates next local run
 * after every execution to prevent fixed 24-hour periodic drift across DST transitions.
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
            } else {
                val schedulerPrefs = applicationContext.getSharedPreferences(
                    Phase4CReminderScheduler.PREFS_NAME,
                    Context.MODE_PRIVATE
                )
                val sentKeys = schedulerPrefs.getStringSet(KEY_SENT_KEYS, emptySet()).orEmpty().toMutableSet()
                // Keep dedup set compact by pruning keys whose occurrence date is older than today minus 7 days.
                val pruneBefore = today.minusDays(7).toString()
                sentKeys.removeAll { entry ->
                    val datePart = Phase4CReminderScheduler.extractDateFromDedupKey(entry)
                    datePart != null && datePart < pruneBefore
                }

                val isTelugu = userPrefs.language == Language.TELUGU

                // 1. Personal Events (distinct dedup key per event, occurrence date, and advance offset)
                if (center.personalEventRemindersEnabled) {
                    for (event in events) {
                        if (!event.enabled || !event.reminderEnabled) continue
                        val linkedProfile = event.linkedProfileId?.let { profilesById[it] }
                        if (linkedProfile != null && !linkedProfile.remindersEnabled) continue

                        val safeOffset = event.advanceOffsetDays.coerceIn(0, 30)
                        val offsetsToEvaluate = if (safeOffset > 0) listOf(safeOffset, 0) else listOf(0)
                        for (offset in offsetsToEvaluate) {
                            val targetDate = today.plusDays(offset.toLong())
                            if (!EventRecurrencePolicy.occursOn(event, targetDate)) continue

                            val dedupKey = Phase4CReminderScheduler.buildEventDedupKey(event.id, targetDate, offset)
                            if (dedupKey in sentKeys) continue

                            val whenLabel = when (offset) {
                                0 -> if (isTelugu) "ఈరోజు" else "Today"
                                1 -> if (isTelugu) "రేపు" else "Tomorrow"
                                else -> if (isTelugu) "మరో $offset రోజుల్లో" else "In $offset days"
                            }
                            val catLabel = event.category.label(userPrefs.language)
                            val title = "$whenLabel: ${event.title}"
                            val body = buildString {
                                append(catLabel)
                                if (linkedProfile != null) append(" • ${linkedProfile.displayName}")
                                if (!event.eventTime.isNullOrBlank()) append(" • ${event.eventTime}")
                            }
                            val posted = notifier.showPersonalEventReminder(
                                stableNotificationId = event.stableNotificationId(
                                    LocalNotificationScheduler.NOTIFICATION_PERSONAL_EVENT_BASE_ID + offset
                                ),
                                title = title,
                                body = body,
                                eventId = event.id,
                                eventDate = targetDate.toString(),
                                language = userPrefs.language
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
                }

                // 2. Individual subscribed festivals (skips duplicates already handled by legacy or Phase 4B workers)
                if (center.subscribedFestivalBaseIds.isNotEmpty()) {
                    val legacyPrefs = applicationContext.getSharedPreferences(
                        DailyMorningReminderScheduler.PREFS_NAME,
                        Context.MODE_PRIVATE
                    )
                    val p4bPrefs = applicationContext.getSharedPreferences(
                        Phase4BReminderScheduler.PREFS_NAME,
                        Context.MODE_PRIVATE
                    )
                    val legacyTomorrowTarget = legacyPrefs.getString(
                        FestivalReminderWorker.KEY_LAST_POSTED_FESTIVAL_TARGET_DATE,
                        null
                    )
                    val p4bFestDayDate = p4bPrefs.getString(
                        Phase4BReminderWorker.KEY_LAST_FEST_DAY_DATE,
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
                            if (date == today.plusDays(1) && fest.isMajor && legacyTomorrowTarget == date.toString()) {
                                continue
                            }
                            if (date == today && fest.isMajor && p4bFestDayDate == date.toString()) {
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

                schedulerPrefs.edit { putStringSet(KEY_SENT_KEYS, sentKeys) }
            }

            // Reschedule for next local target time to eliminate 24h periodic drift.
            Phase4CReminderScheduler.syncSchedule(
                context = applicationContext,
                notificationsEnabled = true,
                personalEventsEnabled = center.personalEventRemindersEnabled,
                reminderTime = center.personalEventReminderTime,
                events = events,
                subscribedFestivalIds = center.subscribedFestivalBaseIds,
                cityId = userPrefs.selectedCity.id,
                forceReplace = true,
                now = ZonedDateTime.now().plusMinutes(1)
            )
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
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun buildEventDedupKey(eventId: String, targetDate: LocalDate, advanceOffsetDays: Int): String =
        "evt|$eventId|$targetDate|offset_$advanceOffsetDays"

    fun extractDateFromDedupKey(entry: String): String? =
        entry.split('|').firstOrNull { ISO_DATE_REGEX.matches(it) }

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

        val request = OneTimeWorkRequestBuilder<Phase4CReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .addTag(WORK_TAG)
            .build()

        val policy = if (shouldReplace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP

        try {
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                policy,
                request
            )
            prefs.edit { putString(KEY_LAST_SIGNATURE, sig) }
        } catch (e: IllegalStateException) {
            Log.w("Phase4CScheduler", "WorkManager unavailable", e)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { remove(KEY_LAST_SIGNATURE) }
        try {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        } catch (e: IllegalStateException) {
            Log.w("Phase4CScheduler", "WorkManager unavailable", e)
        }
    }
}
