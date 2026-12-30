package com.example.services

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Shared WorkManager lifecycle coordinator resolving REL-001 (safe self-rescheduling without
 * self-cancellation, generation guards against stale workers recreating cancelled schedules,
 * DST-safe local delay computation) and REL-002 / REL-003 (synchronized cross-worker festival
 * delivery ledger keyed by festivalBaseId + occurrenceDate + advanceOffsetDays).
 */
object ReminderScheduleCoordinator {
    private const val TAG = "ReminderCoordinator"
    const val KEY_SCHEDULE_GENERATION = "schedule_generation"
    const val KEY_SLOT_TIME = "reminder_slot_time"

    internal const val GENERATION_PREFS_NAME = "shubhodaya_schedule_generations"
    internal const val FESTIVAL_LEDGER_PREFS_NAME = "shubhodaya_festival_delivery_ledger"
    private const val KEY_DELIVERED_FESTIVAL_KEYS = "delivered_festival_occurrence_keys"
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private val ledgerLock = Any()

    /**
     * Computes milliseconds from [now] until the next local occurrence of [targetTime].
     * Uses [ZonedDateTime] so daylight-saving transitions and timezone changes are respected.
     */
    fun computeNextLocalDelayMillis(
        targetTime: LocalTime,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        var nextRun = now.toLocalDate().atTime(targetTime).atZone(now.zone)
        if (!nextRun.isAfter(now)) {
            nextRun = now.toLocalDate().plusDays(1).atTime(targetTime).atZone(now.zone)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(1_000L)
    }

    fun currentGeneration(context: Context, uniqueWorkName: String): Long {
        val prefs = context.applicationContext.getSharedPreferences(GENERATION_PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(uniqueWorkName, 0L)
    }

    fun bumpGeneration(context: Context, uniqueWorkName: String): Long {
        val prefs = context.applicationContext.getSharedPreferences(GENERATION_PREFS_NAME, Context.MODE_PRIVATE)
        val next = prefs.getLong(uniqueWorkName, 0L) + 1L
        prefs.edit(commit = true) { putLong(uniqueWorkName, next) }
        return next
    }

    /**
     * Returns true when a worker carries an explicit schedule generation that no longer matches
     * the latest generation (e.g., cancelled or replaced by a newer schedule/reboot/timezone sync).
     */
    fun isStaleGeneration(context: Context, uniqueWorkName: String, inputData: Data): Boolean {
        val workerGen = inputData.getLong(KEY_SCHEDULE_GENERATION, -1L)
        if (workerGen < 0L) return false
        return workerGen != currentGeneration(context, uniqueWorkName)
    }

    /**
     * External schedule sync (app launch, preference change, boot, timezone/time change).
     * Uses REPLACE (bumping generation) when configuration changes, or KEEP when unchanged.
     */
    fun syncExternal(
        context: Context,
        uniqueWorkName: String,
        shouldReplace: Boolean,
        requestBuilder: (generation: Long) -> OneTimeWorkRequest
    ): Boolean {
        val appContext = context.applicationContext
        val generation = if (shouldReplace) {
            bumpGeneration(appContext, uniqueWorkName)
        } else {
            val cur = currentGeneration(appContext, uniqueWorkName)
            if (cur == 0L) bumpGeneration(appContext, uniqueWorkName) else cur
        }
        val policy = if (shouldReplace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        return try {
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                uniqueWorkName,
                policy,
                requestBuilder(generation)
            )
            true
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager unavailable for $uniqueWorkName", e)
            false
        }
    }

    /**
     * Safe self-rescheduling called from inside a worker just before returning Result.success().
     *
     * Uses [ExistingWorkPolicy.APPEND_OR_REPLACE] so the currently RUNNING worker is NOT
     * cancelled by its own reschedule call, and verifies the worker's generation is still active
     * before enqueueing the next occurrence (preventing stale workers from resurrecting a
     * cancelled schedule).
     */
    fun enqueueNextAfterCompletion(
        context: Context,
        uniqueWorkName: String,
        inputData: Data,
        requestBuilder: (generation: Long) -> OneTimeWorkRequest
    ): Boolean {
        val appContext = context.applicationContext
        if (isStaleGeneration(appContext, uniqueWorkName, inputData)) {
            return false
        }
        val currentGen = currentGeneration(appContext, uniqueWorkName)
        val workerGen = inputData.getLong(KEY_SCHEDULE_GENERATION, -1L)
        val generation = when {
            currentGen > 0L -> currentGen
            workerGen < 0L -> bumpGeneration(appContext, uniqueWorkName)
            else -> return false
        }
        return try {
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                uniqueWorkName,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                requestBuilder(generation)
            )
            true
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager unavailable while rescheduling $uniqueWorkName", e)
            false
        }
    }

    /**
     * Cancels unique work and increments its generation counter so any currently executing
     * stale worker will see it was superseded and refuse to recreate the schedule.
     */
    fun cancelAndInvalidate(context: Context, uniqueWorkName: String) {
        val appContext = context.applicationContext
        bumpGeneration(appContext, uniqueWorkName)
        try {
            WorkManager.getInstance(appContext).cancelUniqueWork(uniqueWorkName)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager unavailable while cancelling $uniqueWorkName", e)
        }
    }

    // ==================== REL-002 / REL-003 Festival Delivery Ledger ====================

    /**
     * Explicit occurrence + reminder offset identifier so an advance-day notification
     * (offset_1 / offset_2) never suppresses the same-day notification (offset_0),
     * and one festival never suppresses a different festival on the same date.
     */
    fun festivalDeliveryKey(
        festivalBaseId: String,
        occurrenceDate: LocalDate,
        advanceOffsetDays: Int
    ): String = "fest_occ|${festivalBaseId.trim()}|$occurrenceDate|offset_${advanceOffsetDays.coerceAtLeast(0)}"

    fun extractDateFromKey(entry: String): String? =
        entry.split('|').firstOrNull { ISO_DATE_REGEX.matches(it) }

    fun isFestivalDelivered(
        context: Context,
        festivalBaseId: String,
        occurrenceDate: LocalDate,
        advanceOffsetDays: Int
    ): Boolean = synchronized(ledgerLock) {
        val key = festivalDeliveryKey(festivalBaseId, occurrenceDate, advanceOffsetDays)
        val prefs = context.applicationContext.getSharedPreferences(FESTIVAL_LEDGER_PREFS_NAME, Context.MODE_PRIVATE)
        key in prefs.getStringSet(KEY_DELIVERED_FESTIVAL_KEYS, emptySet()).orEmpty()
    }

    /**
     * Atomically checks and reserves a festival (id, date, offset) slot inside [ledgerLock].
     * Returns true if this caller won the right to notify, false if already delivered/claimed.
     * If notification posting fails (returns false), the caller MUST call [releaseFestivalClaim].
     */
    private val inFlightClaims = mutableSetOf<String>()

    fun tryClaimFestivalDelivery(
        context: Context,
        festivalBaseId: String,
        occurrenceDate: LocalDate,
        advanceOffsetDays: Int,
        today: LocalDate = LocalDate.now()
    ): Boolean = synchronized(ledgerLock) {
        val key = festivalDeliveryKey(festivalBaseId, occurrenceDate, advanceOffsetDays)
        if (key in inFlightClaims) return false
        val prefs = context.applicationContext.getSharedPreferences(FESTIVAL_LEDGER_PREFS_NAME, Context.MODE_PRIVATE)
        val delivered = prefs.getStringSet(KEY_DELIVERED_FESTIVAL_KEYS, emptySet()).orEmpty()
        if (key in delivered) return false
        inFlightClaims.add(key)
        // Also prune old delivered entries lazily here? Wait until markDelivered to avoid unnecessary writes.
        true
    }

    fun markFestivalDelivered(
        context: Context,
        festivalBaseId: String,
        occurrenceDate: LocalDate,
        advanceOffsetDays: Int,
        today: LocalDate = LocalDate.now()
    ) = synchronized(ledgerLock) {
        val key = festivalDeliveryKey(festivalBaseId, occurrenceDate, advanceOffsetDays)
        inFlightClaims.remove(key)
        val prefs = context.applicationContext.getSharedPreferences(FESTIVAL_LEDGER_PREFS_NAME, Context.MODE_PRIVATE)
        val pruneBefore = today.minusDays(14).toString()
        val updated = prefs.getStringSet(KEY_DELIVERED_FESTIVAL_KEYS, emptySet()).orEmpty()
            .filterTo(mutableSetOf()) { entry ->
                val datePart = extractDateFromKey(entry)
                datePart == null || datePart >= pruneBefore
            }
        updated.add(key)
        prefs.edit(commit = true) { putStringSet(KEY_DELIVERED_FESTIVAL_KEYS, updated) }
    }

    fun releaseFestivalClaim(
        festivalBaseId: String,
        occurrenceDate: LocalDate,
        advanceOffsetDays: Int
    ) = synchronized(ledgerLock) {
        inFlightClaims.remove(festivalDeliveryKey(festivalBaseId, occurrenceDate, advanceOffsetDays))
    }

    internal fun clearInFlightForTest() = synchronized(ledgerLock) {
        inFlightClaims.clear()
    }

    // ==================== Event Delivery Ledger (Horoscope / News / Cricket) ====================

    internal const val EVENT_LEDGER_PREFS_NAME = "shubhodaya_event_delivery_ledger"
    private const val KEY_DELIVERED_EVENT_KEYS = "delivered_event_keys"

    fun isEventDelivered(context: Context, eventKey: String): Boolean = synchronized(ledgerLock) {
        val prefs = context.applicationContext.getSharedPreferences(EVENT_LEDGER_PREFS_NAME, Context.MODE_PRIVATE)
        eventKey in prefs.getStringSet(KEY_DELIVERED_EVENT_KEYS, emptySet()).orEmpty()
    }

    fun tryClaimEventDelivery(context: Context, eventKey: String): Boolean = synchronized(ledgerLock) {
        if (eventKey in inFlightClaims) return false
        val prefs = context.applicationContext.getSharedPreferences(EVENT_LEDGER_PREFS_NAME, Context.MODE_PRIVATE)
        val delivered = prefs.getStringSet(KEY_DELIVERED_EVENT_KEYS, emptySet()).orEmpty()
        if (eventKey in delivered) return false
        inFlightClaims.add(eventKey)
        true
    }

    fun markEventDelivered(
        context: Context,
        eventKey: String,
        today: LocalDate = LocalDate.now()
    ) = synchronized(ledgerLock) {
        inFlightClaims.remove(eventKey)
        val prefs = context.applicationContext.getSharedPreferences(EVENT_LEDGER_PREFS_NAME, Context.MODE_PRIVATE)
        val pruneBefore = today.minusDays(14).toString()
        val updated = prefs.getStringSet(KEY_DELIVERED_EVENT_KEYS, emptySet()).orEmpty()
            .filterTo(mutableSetOf()) { entry ->
                val datePart = extractDateFromKey(entry)
                datePart == null || datePart >= pruneBefore
            }
        updated.add(eventKey)
        // Bound non-dated entries (e.g. cricket match IDs) to keep prefs compact.
        val bounded = if (updated.size > 200) {
            updated.toList().takeLast(200).toMutableSet()
        } else {
            updated
        }
        prefs.edit(commit = true) { putStringSet(KEY_DELIVERED_EVENT_KEYS, bounded) }
    }

    fun releaseEventClaim(eventKey: String) = synchronized(ledgerLock) {
        inFlightClaims.remove(eventKey)
    }

    fun dailyHoroscopeEventKey(date: LocalDate): String = "horoscope_daily|$date"

    fun dailyNewsDigestEventKey(date: LocalDate): String = "news_digest_daily|$date"

    fun cricketAlertEventKey(matchId: String, eventType: String): String =
        "cricket|${matchId.trim()}|${eventType.trim().uppercase()}"
}
