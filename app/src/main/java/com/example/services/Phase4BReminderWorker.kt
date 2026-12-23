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
import com.example.data.pooja.PoojaCatalog
import com.example.data.repository.Phase4BReminderPreferences
import com.example.data.repository.PoojaCompanionRepository
import com.example.data.repository.ReminderCenterRepository
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Opt-in self-rescheduling daily WorkManager job evaluating Phase 4B spiritual reminders:
 * - Daily prayer reminder (localized, links into Pooja Vidhanam)
 * - Upcoming festival preparation (2 days ahead, offset_2 per festival in shared ledger)
 * - Festival day reminder (on day of major festival, offset_0 per festival in shared ledger)
 * - Cultural observance reminder (Ekadashi, Purnima, Amavasya, Sankashti, offset_0 per observance)
 *
 * Uses [ReminderScheduleCoordinator] for generation-guarded APPEND_OR_REPLACE rescheduling and
 * atomic cross-worker festival deduplication.
 */
class Phase4BReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            if (ReminderScheduleCoordinator.isStaleGeneration(
                    applicationContext,
                    Phase4BReminderScheduler.UNIQUE_WORK_NAME,
                    inputData
                )
            ) {
                return@withContext ListenableWorker.Result.success()
            }

            val userPrefs = UserPreferencesRepository(applicationContext).userPreferences.value
            val rem = PoojaCompanionRepository(applicationContext).state.value.reminders
            if (!userPrefs.notificationsEnabled || !Phase4BReminderScheduler.anyEnabled(rem)) {
                Phase4BReminderScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val todayKey = today.toString()
            val schedulerPrefs = applicationContext.getSharedPreferences(
                Phase4BReminderScheduler.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val notifier = LocalNotificationScheduler(applicationContext)
            val centerRepo = ReminderCenterRepository(applicationContext)
            val isTelugu = userPrefs.language == Language.TELUGU

            if (!notifier.areNotificationsAllowed()) {
                centerRepo.recordExecution(
                    ReminderExecutionRecord(
                        type = "PHASE4B",
                        targetDate = todayKey,
                        status = NotificationDeliveryStatus.SKIPPED_PERMISSION,
                        summary = "OS notifications disabled"
                    )
                )
            } else {
                // 1. Daily Prayer Reminder
                if (rem.dailyPrayerReminderEnabled &&
                    schedulerPrefs.getString(KEY_LAST_PRAYER_DATE, null) != todayKey
                ) {
                    val suggested = PoojaCatalog.suggestedForDate(today)
                    val posted = notifier.showPhase4BSpiritualReminder(
                        notificationId = LocalNotificationScheduler.NOTIFICATION_DAILY_PRAYER_ID,
                        title = if (isTelugu) "నేటి పూజా స్మరణ: ${suggested.titleTe}" else "Daily Prayer: ${suggested.titleEn}",
                        body = if (isTelugu) "కొద్ది నిమిషాలు ప్రశాంతంగా దీపారాధన మరియు ప్రార్థన చేయండి." else "Take a quiet moment for today's simple household prayer.",
                        destination = LocalNotificationScheduler.DEST_POOJA
                    )
                    if (posted) {
                        schedulerPrefs.edit { putString(KEY_LAST_PRAYER_DATE, todayKey) }
                        centerRepo.recordExecution(
                            ReminderExecutionRecord(
                                type = "DAILY_PRAYER",
                                targetDate = todayKey,
                                status = NotificationDeliveryStatus.POSTED,
                                summary = suggested.titleEn
                            )
                        )
                    }
                }

                // 2. Festival Preparation Reminder (2 days ahead, per-festival offset_2 ledger)
                if (rem.festivalPrepReminderEnabled) {
                    val prepTarget = today.plusDays(2)
                    val prepFests = FestivalCalendar.on(
                        applicationContext,
                        prepTarget,
                        userPrefs.selectedCity.latitude,
                        userPrefs.selectedCity.longitude
                    ).filter { it.isMajor }
                    for (fest in prepFests) {
                        if (!ReminderScheduleCoordinator.tryClaimFestivalDelivery(
                                applicationContext,
                                fest.baseId,
                                prepTarget,
                                ADVANCE_OFFSET_PREP,
                                today
                            )
                        ) {
                            continue
                        }
                        val notifId = 1900 + (fest.baseId.hashCode() and 0x7FFFFFFF) % 190
                        val posted = notifier.showPhase4BSpiritualReminder(
                            notificationId = notifId,
                            title = if (isTelugu) "పండుగ సన్నాహం: ${fest.nameTe}" else "Prepare for ${fest.nameEn}",
                            body = if (isTelugu) "మరో 2 రోజుల్లో పండుగ. పూజా సామగ్రి జాబితాను చూసుకోండి." else "Coming up in 2 days. Review your Samagri preparation checklist.",
                            destination = LocalNotificationScheduler.DEST_FESTIVALS,
                            eventDate = prepTarget.toString()
                        )
                        if (posted) {
                            ReminderScheduleCoordinator.markFestivalDelivered(
                                applicationContext,
                                fest.baseId,
                                prepTarget,
                                ADVANCE_OFFSET_PREP,
                                today
                            )
                            schedulerPrefs.edit { putString(KEY_LAST_PREP_DATE, todayKey) }
                            centerRepo.recordExecution(
                                ReminderExecutionRecord(
                                    type = "FEST_PREP",
                                    targetDate = prepTarget.toString(),
                                    status = NotificationDeliveryStatus.POSTED,
                                    summary = fest.nameEn
                                )
                            )
                        } else {
                            ReminderScheduleCoordinator.releaseFestivalClaim(
                                fest.baseId,
                                prepTarget,
                                ADVANCE_OFFSET_PREP
                            )
                        }
                    }
                }

                // 3. Festival Day Reminder (per-festival offset_0 in shared cross-worker ledger)
                if (rem.festivalDayReminderEnabled) {
                    val todayFests = FestivalCalendar.on(
                        applicationContext,
                        today,
                        userPrefs.selectedCity.latitude,
                        userPrefs.selectedCity.longitude
                    ).filter { it.isMajor }
                    for (fest in todayFests) {
                        if (!ReminderScheduleCoordinator.tryClaimFestivalDelivery(
                                applicationContext,
                                fest.baseId,
                                today,
                                ADVANCE_OFFSET_DAY,
                                today
                            )
                        ) {
                            continue
                        }
                        val notifId = 2100 + (fest.baseId.hashCode() and 0x7FFFFFFF) % 190
                        val posted = notifier.showPhase4BSpiritualReminder(
                            notificationId = notifId,
                            title = if (isTelugu) "శుభాకాంక్షలు: ${fest.nameTe}" else "Today: ${fest.nameEn}",
                            body = if (isTelugu) "నేటి పండుగ పూజా విధానం మరియు సంబంధిత శ్లోకాలు చూడండి." else "Explore today's festival guide, checklist, and prayers.",
                            destination = LocalNotificationScheduler.DEST_FESTIVALS,
                            eventDate = todayKey
                        )
                        if (posted) {
                            ReminderScheduleCoordinator.markFestivalDelivered(
                                applicationContext,
                                fest.baseId,
                                today,
                                ADVANCE_OFFSET_DAY,
                                today
                            )
                            schedulerPrefs.edit { putString(KEY_LAST_FEST_DAY_DATE, todayKey) }
                            centerRepo.recordExecution(
                                ReminderExecutionRecord(
                                    type = "FESTIVAL_DAY",
                                    targetDate = todayKey,
                                    status = NotificationDeliveryStatus.POSTED,
                                    summary = fest.nameEn
                                )
                            )
                        } else {
                            ReminderScheduleCoordinator.releaseFestivalClaim(
                                fest.baseId,
                                today,
                                ADVANCE_OFFSET_DAY
                            )
                        }
                    }
                }

                // 4. Cultural Observance Reminder (per-observance offset_0 in shared ledger)
                if (rem.observanceReminderEnabled) {
                    val obsList = FestivalCalendar.on(
                        applicationContext,
                        today,
                        userPrefs.selectedCity.latitude,
                        userPrefs.selectedCity.longitude
                    ).filter { !it.isMajor && it.baseId in OBSERVANCE_BASE_IDS }
                    for (obs in obsList) {
                        if (!ReminderScheduleCoordinator.tryClaimFestivalDelivery(
                                applicationContext,
                                obs.baseId,
                                today,
                                ADVANCE_OFFSET_DAY,
                                today
                            )
                        ) {
                            continue
                        }
                        val notifId = 2300 + (obs.baseId.hashCode() and 0x7FFFFFFF) % 190
                        val posted = notifier.showPhase4BSpiritualReminder(
                            notificationId = notifId,
                            title = if (isTelugu) "నేటి ఆచరణ: ${obs.nameTe}" else "Today's Observance: ${obs.nameEn}",
                            body = if (isTelugu) "సాంస్కృతిక సమాచారం మరియు సంబంధిత శ్లోకాల కోసం తెరవండి." else "Open to read cultural background and related prayers.",
                            destination = LocalNotificationScheduler.DEST_VRATHAMS,
                            eventDate = todayKey
                        )
                        if (posted) {
                            ReminderScheduleCoordinator.markFestivalDelivered(
                                applicationContext,
                                obs.baseId,
                                today,
                                ADVANCE_OFFSET_DAY,
                                today
                            )
                            schedulerPrefs.edit { putString(KEY_LAST_OBSERVANCE_DATE, todayKey) }
                            centerRepo.recordExecution(
                                ReminderExecutionRecord(
                                    type = "OBSERVANCE",
                                    targetDate = todayKey,
                                    status = NotificationDeliveryStatus.POSTED,
                                    summary = obs.nameEn
                                )
                            )
                        } else {
                            ReminderScheduleCoordinator.releaseFestivalClaim(
                                obs.baseId,
                                today,
                                ADVANCE_OFFSET_DAY
                            )
                        }
                    }
                }
            }

            Phase4BReminderScheduler.enqueueNextOccurrence(
                context = applicationContext,
                reminders = rem,
                cityId = userPrefs.selectedCity.id,
                inputData = inputData,
                now = ZonedDateTime.now().plusMinutes(1)
            )
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Phase 4B reminder worker error", e)
            if (runAttemptCount < 2) ListenableWorker.Result.retry() else ListenableWorker.Result.failure()
        }
    }

    companion object {
        private const val TAG = "Phase4BReminderWorker"
        const val ADVANCE_OFFSET_DAY = 0
        const val ADVANCE_OFFSET_PREP = 2
        private const val KEY_LAST_PRAYER_DATE = "p4b_last_prayer_date"
        private const val KEY_LAST_PREP_DATE = "p4b_last_prep_date"
        const val KEY_LAST_FEST_DAY_DATE = "p4b_last_fest_day_date"
        private const val KEY_LAST_OBSERVANCE_DATE = "p4b_last_observance_date"
        private val OBSERVANCE_BASE_IDS = setOf("ekadashi", "purnima", "amavasya", "sankashti_chaturthi")
    }
}

object Phase4BReminderScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_phase4b_spiritual_reminders"
    const val WORK_TAG = "phase4b_spiritual_reminder"
    internal const val PREFS_NAME = "shubhodaya_phase4b_scheduler"
    private const val KEY_LAST_SIGNATURE = "last_schedule_signature"

    fun anyEnabled(rem: Phase4BReminderPreferences): Boolean =
        rem.dailyPrayerReminderEnabled ||
            rem.festivalPrepReminderEnabled ||
            rem.festivalDayReminderEnabled ||
            rem.observanceReminderEnabled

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
        reminders: Phase4BReminderPreferences,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now(),
        cityId: String? = null
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!notificationsEnabled || !anyEnabled(reminders)) {
            cancel(appContext)
            return
        }

        val signature = "${reminders.dailyPrayerTime}_${now.zone.id}_${cityId ?: "default"}_${anyEnabled(reminders)}"
        val lastSig = prefs.getString(KEY_LAST_SIGNATURE, null)
        val shouldReplace = forceReplace || lastSig != signature
        val delayMs = computeInitialDelayMillis(reminders.dailyPrayerTime, now)

        val enqueued = ReminderScheduleCoordinator.syncExternal(
            context = appContext,
            uniqueWorkName = UNIQUE_WORK_NAME,
            shouldReplace = shouldReplace
        ) { generation ->
            OneTimeWorkRequestBuilder<Phase4BReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            prefs.edit { putString(KEY_LAST_SIGNATURE, signature) }
        }
    }

    internal fun enqueueNextOccurrence(
        context: Context,
        reminders: Phase4BReminderPreferences,
        cityId: String?,
        inputData: Data,
        now: ZonedDateTime = ZonedDateTime.now().plusMinutes(1)
    ): Boolean {
        val delayMs = computeInitialDelayMillis(reminders.dailyPrayerTime, now)
        val signature = "${reminders.dailyPrayerTime}_${now.zone.id}_${cityId ?: "default"}_${anyEnabled(reminders)}"
        val enqueued = ReminderScheduleCoordinator.enqueueNextAfterCompletion(
            context = context,
            uniqueWorkName = UNIQUE_WORK_NAME,
            inputData = inputData
        ) { generation ->
            OneTimeWorkRequestBuilder<Phase4BReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit { putString(KEY_LAST_SIGNATURE, signature) }
        }
        return enqueued
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { remove(KEY_LAST_SIGNATURE) }
        ReminderScheduleCoordinator.cancelAndInvalidate(appContext, UNIQUE_WORK_NAME)
    }
}
