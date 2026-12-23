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
import com.example.data.phase4c.EventRecurrencePolicy
import com.example.data.phase4c.NotificationDeliveryStatus
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.ReminderExecutionRecord
import com.example.data.repository.FamilyAndEventsRepository
import com.example.data.repository.ReminderCenterRepository
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Opt-in self-rescheduling WorkManager worker evaluating Phase 4C personal event reminders
 * (grouped by per-event [PersonalEvent.reminderTime] slot with fallback to the global reminder
 * time) and individual user-subscribed festival alerts.
 *
 * Resolves:
 * - REL-001: generation-guarded APPEND_OR_REPLACE rescheduling (never cancels itself).
 * - REL-002: explicit festival occurrence + offset ledger keys (offset_1 never suppresses offset_0).
 * - REL-003: atomic cross-worker festival delivery coordination via [ReminderScheduleCoordinator].
 * - REL-004: distinct per-event reminder time slots without exact-alarm permissions.
 */
class Phase4CReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            val slotTime = inputData.getString(ReminderScheduleCoordinator.KEY_SLOT_TIME)
            val uniqueName = if (slotTime.isNullOrBlank()) {
                Phase4CReminderScheduler.UNIQUE_WORK_NAME
            } else {
                Phase4CReminderScheduler.slotUniqueWorkName(slotTime)
            }

            if (ReminderScheduleCoordinator.isStaleGeneration(applicationContext, uniqueName, inputData)) {
                return@withContext ListenableWorker.Result.success()
            }

            val userPrefs = UserPreferencesRepository(applicationContext).userPreferences.value
            val centerRepo = ReminderCenterRepository(applicationContext)
            val center = centerRepo.state.value
            val familyRepo = FamilyAndEventsRepository(applicationContext)
            val events = familyRepo.state.value.events
            val profilesById = familyRepo.state.value.profiles.associateBy { it.id }

            val activeSlotTime = slotTime?.takeIf { it.isNotBlank() } ?: center.personalEventReminderTime
            val normalizedSlot = Phase4CReminderScheduler.normalizeSlotTime(activeSlotTime)
            val normalizedGlobal = Phase4CReminderScheduler.normalizeSlotTime(center.personalEventReminderTime)
            val evaluateFestivals = normalizedSlot == normalizedGlobal

            val slotEvents = events.filter {
                it.enabled && it.reminderEnabled &&
                    Phase4CReminderScheduler.normalizeSlotTime(it.effectiveReminderTime(normalizedGlobal)) == normalizedSlot
            }

            val slotShouldRun = userPrefs.notificationsEnabled && (
                (center.personalEventRemindersEnabled && slotEvents.isNotEmpty()) ||
                    (evaluateFestivals && center.subscribedFestivalBaseIds.isNotEmpty())
                )

            if (!slotShouldRun) {
                Phase4CReminderScheduler.cancelSlot(applicationContext, uniqueName)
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
                val pruneBefore = today.minusDays(7).toString()
                sentKeys.removeAll { entry ->
                    val datePart = Phase4CReminderScheduler.extractDateFromDedupKey(entry)
                    datePart != null && datePart < pruneBefore
                }

                val isTelugu = userPrefs.language == Language.TELUGU

                // 1. Personal Events matching this reminder time slot
                if (center.personalEventRemindersEnabled) {
                    for (event in slotEvents) {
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
                                        summary = "${event.title} ($normalizedSlot)"
                                    )
                                )
                            }
                        }
                    }
                }

                // 2. Individual subscribed festivals (runs on the global slot; uses shared cross-worker ledger)
                if (evaluateFestivals && center.subscribedFestivalBaseIds.isNotEmpty()) {
                    val checks = listOf(today to 0, today.plusDays(1) to 1)
                    for ((date, offsetDays) in checks) {
                        val fests = FestivalCalendar.on(
                            applicationContext,
                            date,
                            userPrefs.selectedCity.latitude,
                            userPrefs.selectedCity.longitude
                        ).filter { it.baseId in center.subscribedFestivalBaseIds }

                        for (fest in fests) {
                            // REL-002 / REL-003: Atomic cross-worker key includes explicit offsetDays!
                            if (!ReminderScheduleCoordinator.tryClaimFestivalDelivery(
                                    applicationContext,
                                    fest.baseId,
                                    date,
                                    offsetDays,
                                    today
                                )
                            ) {
                                continue
                            }

                            val dedupKey = Phase4CReminderScheduler.buildFestivalSubscriptionDedupKey(
                                fest.baseId,
                                date,
                                offsetDays
                            )
                            if (dedupKey in sentKeys) {
                                ReminderScheduleCoordinator.releaseFestivalClaim(fest.baseId, date, offsetDays)
                                continue
                            }

                            val isTomorrow = offsetDays == 1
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
                                ReminderScheduleCoordinator.markFestivalDelivered(
                                    applicationContext,
                                    fest.baseId,
                                    date,
                                    offsetDays,
                                    today
                                )
                                centerRepo.recordExecution(
                                    ReminderExecutionRecord(
                                        type = "FESTIVAL_SUB",
                                        targetDate = date.toString(),
                                        status = NotificationDeliveryStatus.POSTED,
                                        summary = "${fest.nameEn} (offset_$offsetDays)"
                                    )
                                )
                            } else {
                                ReminderScheduleCoordinator.releaseFestivalClaim(fest.baseId, date, offsetDays)
                            }
                        }
                    }
                }

                schedulerPrefs.edit { putStringSet(KEY_SENT_KEYS, sentKeys) }
            }

            Phase4CReminderScheduler.enqueueNextSlotOccurrence(
                context = applicationContext,
                uniqueWorkName = uniqueName,
                slotTime = normalizedSlot,
                cityId = userPrefs.selectedCity.id,
                inputData = inputData,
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
    private const val KEY_ACTIVE_SLOTS = "p4c_active_slot_names"
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun normalizeSlotTime(timeStr: String): String {
        val parsed = DailyMorningReminderScheduler.parseMorningTime(timeStr)
        return DailyMorningReminderScheduler.toStorageTime(parsed.hour, parsed.minute)
    }

    fun slotUniqueWorkName(slotTime: String): String =
        "${UNIQUE_WORK_NAME}_${normalizeSlotTime(slotTime).replace(":", "")}"

    fun buildEventDedupKey(eventId: String, targetDate: LocalDate, advanceOffsetDays: Int): String =
        "evt|$eventId|$targetDate|offset_$advanceOffsetDays"

    fun buildFestivalSubscriptionDedupKey(
        festivalBaseId: String,
        targetDate: LocalDate,
        advanceOffsetDays: Int
    ): String = ReminderScheduleCoordinator.festivalDeliveryKey(festivalBaseId, targetDate, advanceOffsetDays)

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

    /** Returns the distinct HH:mm reminder time slots that need scheduled WorkManager jobs. */
    fun activeReminderSlots(
        personalEventsEnabled: Boolean,
        globalReminderTime: String,
        events: List<PersonalEvent>,
        subscribedFestivalIds: Set<String>
    ): Set<String> {
        val slots = mutableSetOf<String>()
        val normalizedGlobal = normalizeSlotTime(globalReminderTime)
        if (subscribedFestivalIds.isNotEmpty()) {
            slots.add(normalizedGlobal)
        }
        if (personalEventsEnabled) {
            events.filter { it.enabled && it.reminderEnabled }.forEach { ev ->
                slots.add(normalizeSlotTime(ev.effectiveReminderTime(normalizedGlobal)))
            }
        }
        return slots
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
    ): Long = ReminderScheduleCoordinator.computeNextLocalDelayMillis(
        DailyMorningReminderScheduler.parseMorningTime(timeStr),
        now
    )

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
        val activeSlots = if (notificationsEnabled) {
            activeReminderSlots(personalEventsEnabled, reminderTime, events, subscribedFestivalIds)
        } else {
            emptySet()
        }

        val previousSlots = prefs.getStringSet(KEY_ACTIVE_SLOTS, emptySet()).orEmpty()
        // Cancel legacy single-slot name when migrating to per-slot scheduling.
        if (activeSlots.isEmpty()) {
            cancel(appContext)
            return
        }

        // Cancel any previously active slot that is no longer needed.
        val desiredWorkNames = activeSlots.map { slotUniqueWorkName(it) }.toSet()
        previousSlots.filter { it !in desiredWorkNames }.forEach { obsoleteName ->
            cancelSlot(appContext, obsoleteName)
        }
        // Cancel legacy unslotted work name if present.
        ReminderScheduleCoordinator.cancelAndInvalidate(appContext, UNIQUE_WORK_NAME)

        val normalizedGlobal = normalizeSlotTime(reminderTime)
        val sig = computeSignature(
            activeSlots.sorted().joinToString(","),
            now.zone.id,
            cityId,
            true
        ) + "_g$normalizedGlobal"
        val lastSig = prefs.getString(KEY_LAST_SIGNATURE, null)
        val shouldReplace = forceReplace || lastSig != sig

        var anyEnqueued = false
        for (slot in activeSlots) {
            val workName = slotUniqueWorkName(slot)
            val delayMs = computeInitialDelayMillis(slot, now)
            val ok = ReminderScheduleCoordinator.syncExternal(
                context = appContext,
                uniqueWorkName = workName,
                shouldReplace = shouldReplace
            ) { generation ->
                OneTimeWorkRequestBuilder<Phase4CReminderWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .setInputData(
                        workDataOf(
                            ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation,
                            ReminderScheduleCoordinator.KEY_SLOT_TIME to slot
                        )
                    )
                    .addTag(WORK_TAG)
                    .build()
            }
            if (ok) anyEnqueued = true
        }
        if (anyEnqueued) {
            prefs.edit {
                putString(KEY_LAST_SIGNATURE, sig)
                putStringSet(KEY_ACTIVE_SLOTS, desiredWorkNames)
            }
        }
    }

    internal fun enqueueNextSlotOccurrence(
        context: Context,
        uniqueWorkName: String,
        slotTime: String,
        cityId: String?,
        inputData: Data,
        now: ZonedDateTime = ZonedDateTime.now().plusMinutes(1)
    ): Boolean {
        val normalized = normalizeSlotTime(slotTime)
        val delayMs = computeInitialDelayMillis(normalized, now)
        return ReminderScheduleCoordinator.enqueueNextAfterCompletion(
            context = context,
            uniqueWorkName = uniqueWorkName,
            inputData = inputData
        ) { generation ->
            OneTimeWorkRequestBuilder<Phase4CReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation,
                        ReminderScheduleCoordinator.KEY_SLOT_TIME to normalized
                    )
                )
                .addTag(WORK_TAG)
                .build()
        }
    }

    fun cancelSlot(context: Context, uniqueWorkName: String) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet(KEY_ACTIVE_SLOTS, emptySet()).orEmpty() - uniqueWorkName
        prefs.edit { putStringSet(KEY_ACTIVE_SLOTS, updated) }
        ReminderScheduleCoordinator.cancelAndInvalidate(appContext, uniqueWorkName)
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val activeNames = prefs.getStringSet(KEY_ACTIVE_SLOTS, emptySet()).orEmpty()
        prefs.edit {
            remove(KEY_LAST_SIGNATURE)
            remove(KEY_ACTIVE_SLOTS)
        }
        activeNames.forEach { ReminderScheduleCoordinator.cancelAndInvalidate(appContext, it) }
        ReminderScheduleCoordinator.cancelAndInvalidate(appContext, UNIQUE_WORK_NAME)
    }
}
